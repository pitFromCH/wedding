---
title: 'Story 1.5: Vorschau-Gate, Kontextpfad und Security-Header für den Betrieb auf der NAS'
type: 'feature'
created: '2026-12-13'
status: 'done'
baseline_commit: '39177dc16654c20dcf7d6c0c221e361d928a7727'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-1-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Auf der NAS soll die App unter `/produktion` testbar sein, ohne dass zufällige Besucher sie sehen; der Platzhalter auf Port 8085 bleibt wie er ist. Heute fehlen Vorschau-Gate, CSP, HTTPS in der App, ein NAS-Compose und eine Betriebsanleitung.

**Approach:** Servlet-Filter in `common` vor Spring Security mit eigener Vorschau-Seite und HMAC-Cookie, per Env schaltbar; strikte Security-Header für jede Antwort; HTTPS direkt in Spring Boot aus PEM-Dateien (per Env schaltbar, Neuladen bei Änderung); Kontextpfad-Tests mit `/produktion` und `/`; `deploy/nas/compose.yaml` und `docs/betrieb.md`.

**Entscheide Peter (2026-12-13), weichen von AD-15 ab:**
- Kein DSM-Reverse-Proxy und kein nginx vor der App: Die App ist auf der NAS direkt per HTTPS auf eigenem Port erreichbar (`https://janaundclaudio.andreses.ch:8086/produktion`), mit Kontextpfad `/produktion` und Vorschau-Gate. Der Platzhalter (`platzhalter/**`, Port 8085) bleibt unverändert; am DSM ändert sich nichts.
- TLS terminiert in Spring Boot. Das Let's-Encrypt-Zertifikat holt und erneuert die App künftig selbst (ACME) — das ist Story 1.6, nicht diese. 1.5 liest nur PEM-Dateien, egal woher.
- NAS-Betrieb per `deploy/nas/compose.yaml` mit App und `mariadb:10.11`-Container.
- Voller Umfang in einer Story (~3500 Tokens) akzeptiert.

## Boundaries & Constraints

**Always:**
- Gate-Konfiguration `vorschau.aktiv|passwort|hmac-schluessel` aus Env/Secret (`VORSCHAU_*`). Profil `nas`: Vorgabe an; sonst aus. Aktiv mit leerem Passwort oder Schlüssel < 32 Bytes → Start bricht ab, Meldung ohne Wert.
- Cookie `vorschau`: Wert = Ablaufzeit + HMAC-SHA256 (Schlüssel = HMAC-Secret, Daten = Ablaufzeit + Hash des Passworts, damit ein Passwortwechsel alte Cookies ungültig macht); Vergleich in konstanter Zeit; `HttpOnly`, `Secure`, `SameSite=Lax`, `Path` = Kontextpfad, Max-Age 30 Tage.
- Ausgenommen vom Gate: `/vorschau`, `/css/**`, `/js/**`, `/img/**`, `/vendor/**`, `/error`; Health liegt auf dem Management-Port.
- Rücksprung nur auf einen kontextrelativen Pfad (beginnt mit `/`, kein `//`, kein `\`, kein Schema), sonst Startseite.
- Drosselung im Speicher: pro Client-Adresse nach 5 Fehlversuchen 15 Minuten gesperrt; zusätzlich global höchstens 50 Fehlversuche pro 15 Minuten. Gesperrt: neutrale Meldung, Passwort wird nicht geprüft.
- Vorschau-Seite: Login-Karte im Gästelook, ein Passwortfeld, CSRF-Token, nur DE (Locale fest `de-CH`, kein Sprachumschalter, keine Footer-Links); Texte über Message-Keys in allen vier Bundles.
- Header auf jeder Antwort, auch Gate-, Fehler- und Asset-Antworten: CSP `default-src 'self'; img-src 'self' data:; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, kein `Server`-Header. Dynamische Seiten `Cache-Control` mit `no-store`; Assets behalten Hash-Namen und 365 Tage.
- **Kein HSTS**, solange der Platzhalter auf demselben Host per HTTP läuft (HSTS gilt für alle Ports des Hosts und würde `:8085` brechen); Spring-Security-HSTS abschalten, in `docs/betrieb.md` begründen.
- TLS: `APP_TLS_AKTIV` (Vorgabe aus), PEM `fullchain.pem` + `privkey.pem` unter `/data/tls/` (Pfad per Env), Spring-SSL-Bundle mit `reload-on-update`. Aus → reines HTTP wie heute (lokal). An ohne lesbare Dateien → Start bricht ab mit klarer Meldung.
- Profil `nas`: `forward-headers-strategy: none` (kein Proxy davor, `X-Forwarded-*` von Clients nicht vertrauen); Basis bleibt `framework`.
- Logs ohne Passwort, Cookie-Wert, Schlüssel.

**Never:** keine Änderung unter `platzhalter/`; kein ACME/Let's-Encrypt-Code (Story 1.6); kein absoluter Pfad oder Host in Code/Templates; kein Inline-Script/-Style; keine 301-Umleitung `/produktion/**` (Epic 8); kein Zertifikat oder Schlüssel im Repo ausser einem Test-Zertifikat unter `src/test/resources`; keine neue Datenbanktabelle; MariaDB-Port auf der NAS nie publiziert.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Ohne Cookie | Gate an, `GET /produktion/admin?x=1` | 302 auf `/produktion/vorschau`, Ziel `/admin?x=1` gemerkt | — |
| Richtiges Passwort | POST `/vorschau` mit CSRF | Cookie gesetzt, 302 auf gemerktes Ziel | — |
| Falsches Passwort | POST falsch | Seite mit neutraler Meldung, Zähler +1 | ab 6. Versuch Sperr-Meldung |
| Manipuliertes Cookie | Signatur/Ablauf falsch | wie ohne Cookie | Cookie wird gelöscht |
| Fremdes Ziel | `ziel=//evil.ch` oder `https://…` | Rücksprung auf `/` | — |
| Asset | `GET /css/guest-<hash>.css` ohne Cookie | 200 | — |
| Gate aus | `VORSCHAU_AKTIV=false` | kein Gate, `/vorschau` 404 | — |
| Basis hinter Proxy | `X-Forwarded-Proto: https` | Redirect-URLs `https://…` | — |
| TLS an | gültige PEM-Dateien | HTTPS auf dem App-Port, HTTP dort nicht | fehlende Datei → Startabbruch |

</frozen-after-approval>

## Code Map

- `common/SicherheitsKonfiguration.java` -- Filterkette; `headers(...)`: CSP, Referrer-Policy, HSTS aus (`nosniff`, `no-store` sind Defaults; Asset-`Cache-Control` vom Resource-Handler muss bleiben, prüfen). `/vorschau` in die `permitAll`-Liste.
- `common/` neu: `VorschauEigenschaften` (`@ConfigurationProperties("vorschau")`, Validierung beim Start), `VorschauCookie` (signieren/prüfen, reine Logik), `VorschauSperre` (Zähler, `Clock` injizierbar), `VorschauFilter` (`OncePerRequestFilter` per `FilterRegistrationBean`, Order nach `ForwardedHeaderFilter`, vor `springSecurityFilterChain`), `VorschauController` (`GET/POST /vorschau`; POST läuft durch Spring Security → CSRF). Antworten, die vor Spring Security enden (Gate-Redirect), brauchen die Header ebenfalls: kleiner Header-Filter vor dem Gate oder im Gate setzen.
- `templates/vorschau.html` -- eigenständig nach Muster `login.html` (Karte, `gast-formular`), ohne `layout-gast`; Keys `vorschau.*` in `messages*.properties`.
- `application.yaml` -- `vorschau.*`, TLS-Schalter/Bundle (Bundle nur bei TLS an laden, sonst scheitert der Start ohne Dateien); `application-nas.yaml` -- Gate an, `forward-headers-strategy: none`, TLS-Vorgabe an.
- `KonfigurationTest` -- Muster für Profil-/Property-Prüfungen; `SeitenIT`/`LoginIT` -- Muster für RANDOM_PORT-ITs mit MariaDB, CSRF, Cookies. Bestehende ITs laufen mit Gate und TLS aus.
- `RollenmatrixIT` -- `/vorschau` aufnehmen (Route nur bei aktivem Gate oder Controller liefert bei Gate aus 404 — eine Variante wählen und testen).
- `TemplateRegelnTest` -- neue Regel: kein `href|src|action="/…"`, kein `http(s)://` in Templates; Java-Quellen ohne Host.
- `.env.example` -- `APP_TLS_AKTIV`, `APP_TLS_ORDNER` ergänzen; `compose.yaml` (lokal) -- `VORSCHAU_*` optional durchreichen, TLS aus.
- `deploy/nas/compose.yaml` (neu) -- nach Muster `compose.yaml`: Image `wedding:<version>` (Variable, nie `latest`), Profil `nas`, Port `8086:8080` (öffentlich, HTTPS), MariaDB 10.11 ohne Ports, Secrets als Dateien (`/run/secrets/…`), Volumes, `read_only`, `mem_limit 768m`, Log-Rotation, `restart: unless-stopped`; kein Mailpit.
- `docs/betrieb.md` (neu) -- Aufbau (Platzhalter 8085 unverändert, App 8086 HTTPS), Router-Portfreigabe 8086, Zertifikat nach `/data/tls/` (bis 1.6 von Hand), warum kein HSTS, `docker load`, Secrets-Liste, Gate an/aus, DB-Dump vor jedem Release, Rollback, Go-live-Schalter.

## Tasks & Acceptance

**Execution:**
- [x] `common/VorschauEigenschaften.java`, `VorschauCookie.java`, `VorschauSperre.java` -- Konfiguration, Signatur, Drosselung.
- [x] `common/VorschauFilter.java`, `VorschauController.java`, `templates/vorschau.html`, `static/css/guest.css`, `messages*.properties` -- Gate und Seite.
- [x] `common/SicherheitsKonfiguration.java` -- Header, HSTS aus, `/vorschau` offen.
- [x] `application.yaml`, `application-nas.yaml`, `.env.example`, `compose.yaml` -- Gate- und TLS-Properties.
- [x] `deploy/nas/compose.yaml`, `docs/betrieb.md` -- NAS-Betrieb.
- [x] Tests: `VorschauCookieTest` (gültig, abgelaufen, manipuliert, anderes Passwort, anderer Schlüssel), `VorschauSperreTest` (pro Adresse, global, Ablauf), `VorschauIT` (I/O-Matrix über HTTP mit Gate an, Cookie-Attribute, Admin-Login danach), Kontextpfad-ITs als zwei Klassen (`/produktion` und `/`): Login, Logout, Redirects, Cookie-Pfade, `X-Forwarded-Proto: https` → nur `https`-Locations; `HeaderIT` (Seite, Fehlerseite, Asset, Gate-Redirect: Header vorhanden, kein `Server`, kein HSTS); `TlsIT` mit Test-PEM (HTTPS antwortet); Startabbruch bei Gate ohne Passwort/kurzem Schlüssel und bei TLS ohne Dateien; `RollenmatrixIT`, `TemplateRegelnTest` erweitern; `KonfigurationTest` für Profil `nas`: ohne `APP_CONTEXT_PATH` gilt `/produktion`, Gate und TLS an, `forward-headers-strategy: none` (löst den Deferred-Eintrag aus 1.1).

**Acceptance Criteria:**
- Given Gate an, when ich nach dem Vorschau-Login als Admin einlogge, then funktionieren `/admin`, Sidebar und Abmelden wie ohne Gate.
- Given `./mvnw clean verify`, then BUILD SUCCESS mit Coverage ≥ 80 %, ArchUnit grün (Gate nur in `common`).
- Given `deploy/nas/compose.yaml` mit Secrets und PEM-Dateien, when `docker compose config` läuft, then ist die Datei gültig und publiziert nur Port 8086.

## Implementation Notes

- TLS-Schalter als `EnvironmentPostProcessor` (`common/TlsKonfiguration`, registriert in `META-INF/spring.factories`): Spring Boot lädt jedes konfigurierte `spring.ssl.bundle.*` beim Start, YAML-Bundle würde ohne Dateien scheitern. Bundle + `server.ssl.*` nur bei `app.tls.aktiv=true`, fehlende Datei → Startabbruch.
- `management.server.ssl.enabled: false`: sonst erbt der Management-Port TLS und der Docker-Healthcheck (`http://127.0.0.1:8081`) scheitert; `TlsIT` deckt es ab.
- Neue Klasse `VorschauKonfiguration` (Filter-Reihenfolge Header → Gate → Spring Security; Gate-Beans nur bei `vorschau.aktiv=true`), `SicherheitsHeaderFilter` setzt CSP/nosniff/Referrer auch auf Gate-Redirects und Error-Dispatches.
- Rücksprungziel als Query-Parameter `?ziel=` (nicht Session); nur GET/HEAD merken das Ziel.
- Hinter `X-Forwarded-Proto: https` kommen Redirects teils als 303 mit absoluter https-URL, Spring-Security-Login-Redirect bleibt relativ; Tests akzeptieren relativ oder https.
- `VorschauSperre.zuruecksetzen()` nur für Tests mit gemeinsamem Kontext. `SprachKonfiguration`: `/vorschau` immer DE, `?lang=` setzt dort kein Cookie.
- Selbstsigniertes Test-Zertifikat unter `src/test/resources/tls/`. Deferred-Eintrag aus 1.1 (Profil `nas` ohne `APP_CONTEXT_PATH`) erledigt und entfernt.
- Nicht verifiziert: Browser-Prüfung, `Secure`-Cookie über `http://127.0.0.1`, TLS-Neuladen bei Dateiwechsel, Dateirechte auf der NAS.

## Spec Change Log

## Review Triage Log

| # | Quelle | Fund | Verdict | Route | Evidenz |
|---|--------|------|---------|-------|---------|
| 1 | edge-case | Parallele POSTs passieren `gesperrt()` vor jedem `fehlversuch()` → weit mehr als 5 Versuche pro Adresse | medium | patch | Prüfen und Zählen sind getrennte synchronisierte Aufrufe in `VorschauController.anmelden`. |
| 2 | edge-case | Festes Fenster ab `beginn`: ~8 Fehlversuche über die Fenstergrenze ohne Sperre | low | reject | Begrenzt durch globale Grenze; Fix (gleitendes Fenster) fügt Struktur hinzu. |
| 3 | edge-case | Docker-NAT auf der NAS könnte allen Clients dieselbe Adresse geben | maybe-false | defer | Lokal nicht prüfbar; auf der NAS `getRemoteAddr()` prüfen. |
| 4 | edge-case, blind | `Secure`-Cookie über HTTP ausserhalb localhost (bzw. Safari) → Gate-Schleife; Doku behauptet „aktuelle Browser“ | low | patch | Nur Doku: Anspruch auf Chrome/Firefox + localhost einschränken, sonst HTTPS nötig. |
| 5 | edge-case | `deploy/nas/compose.yaml` setzt `APP_TLS_AKTIV: "true"` fest, Doku nennt den Schalter | low | patch | Direkte Korrektur `${APP_TLS_AKTIV:-true}`. |
| 6 | edge-case | Veraltetes `vorschau`-Cookie unter anderem Pfad blockiert | low | reject | Cookie mit Path `/produktion` wird nur dort gesendet; beim Go-live ist das Gate aus. |
| 7 | edge-case | `/vorschau/` (Schrägstrich) → Ziel `/vorschau/` → 404 nach Login | low | reject | Selten, nur bei Tippfehler; Fix fügt Normalisierung hinzu. |
| 8 | edge-case | HMAC-Schlüssel aus 32 Leerzeichen besteht die Startprüfung | low | patch | Direkte Korrektur mit `hasText`. |
| 9 | blind, verification-gap | Deferred-Eintrag „configtree“ aus 1.1 veraltet | low | patch | `application.yaml` importiert configtree seit 1.2, `SecretsIT` prüft es inkl. Zeilenumbruch; Eintrag entfernt. |
| 10 | blind | Story 1.6 nicht in Epics/Sprint-Status, Architektur nicht nachgeführt, Status-Widerspruch | low | reject | Planungsarbeit, an Peter gemeldet (`bmad-correct-course`); Sprint-Status wird in Schritt 5 synchronisiert. |
| 11 | blind | Globale Sperre als DoS ohne Log und ohne Doku der Abhilfe | medium | patch | Globale Grenze ist gewollt (Spec); fehlend sind WARN-Log beim Sperrbeginn und Doku (Neustart leert). |
| 12 | blind | IPv6 pro /128 geschlüsselt | low | reject | Globale Grenze deckelt; Präfix-Logik fügt Komplexität hinzu. |
| 13 | blind, verification-gap | TLS-Neuladen ungetestet, Doku sagt „kein Neustart nötig“; keine Ablaufwarnung | medium | defer + patch | Doku-Formulierung abschwächen (patch); Reload-Test und Ablaufwarnung nach Story 1.6 (deferred). |
| 14 | blind | HTTP auf dem TLS-Port gibt rohe 400 von Tomcat | low | reject | Tomcat-Verhalten, keine Daten betroffen; Weiterleitung wäre zusätzlicher Connector. |
| 15 | blind | Header-Test ohne 429/403/400; kein `X-Frame-Options` auf Gate-Antworten | false | — | Header-Filter läuft vor Spring Security auf jedem REQUEST-Dispatch, also auch für 429/403/Firewall-Antworten; `frame-ancestors 'none'` ersetzt `X-Frame-Options`. |
| 16 | blind | Ungültiges Cookie auf `/vorschau` direkt nicht gelöscht | low | reject | Harmlos: korrektes Passwort überschreibt es (gleicher Name/Pfad); Matrix-Zeile betrifft Gate-Anfragen. |
| 17 | blind | Template-Regel deckt `srcset`, CSS-`url(/…)`, JS-Pfade nicht ab | low | reject | Heute keine solchen Stellen; Regel bei Bedarf erweitern. |
| 18 | blind | `TlsKonfiguration` mit `addFirst`; kaputte PEM ergibt Spring-Stacktrace | low | reject | Betreiberfehler fällt beim Start laut auf; Übersteuern nicht benötigt. |
| 19 | blind | Dump-Befehl mit Passwort auf der Kommandozeile, ohne `--single-transaction` | low | patch | Direkte Doku-Korrektur (`MYSQL_PWD`, `--single-transaction`). |
| 20 | blind | Kein Test/`.env.example` für `deploy/nas/compose.yaml` | low | reject | `docker compose config` lief bei der Umsetzung; Pflichtwerte in Kommentaren und `docs/betrieb.md`. |

## Design Notes

- **Gate als Redirect auf eine echte Route:** Die Seite rendert der normale Thymeleaf-Weg, CSRF liefert Spring Security; der Filter kennt nur Cookie, Ausnahmen und Redirect. POST prüft erst Sperre, dann Passwort (konstante Zeit), setzt Cookie, leitet weiter.
- **Client-Adresse:** `request.getRemoteAddr()`; auf der NAS ohne Forwarded-Header nicht fälschbar. Die globale Grenze deckelt Durchprobieren trotzdem.
- **Architektur-Abweichung:** AD-15/AD-19 (TLS/HSTS im DSM, Pfad-Routing im nginx) gelten nicht mehr; Nachführen der Architektur ist nicht Teil dieser Story.

## Verification

**Commands:**
- `./mvnw clean verify` -- expected: BUILD SUCCESS, alle Tests grün.
- `docker compose -f deploy/nas/compose.yaml config` (mit Beispiel-Env) -- expected: gültig.

**Manual checks (if no CLI):**
- `.env` mit `VORSCHAU_AKTIV=true`, Passwort, Schlüssel, `APP_CONTEXT_PATH=/produktion`; `docker compose up --build -d`; `http://127.0.0.1:8086/produktion/admin` → Vorschau-Login → falsch/richtig → Login → `/admin` → Abmelden. DevTools: Header und Cookie-Attribute.
