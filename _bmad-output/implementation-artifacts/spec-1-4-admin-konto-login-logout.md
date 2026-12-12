---
title: 'Story 1.4: Admin-Konto aus der Konfiguration und Login/Logout'
type: 'feature'
created: '2026-12-12'
status: 'done'
baseline_commit: 'b044f678fd6c1d3c7fee4f372dae808e710edf24'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-1-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Die App hat keinen Zugangsschutz und kein Konto. Peter kann sich nicht einloggen, und `/admin` existiert nicht. Story 1.5 (Vorschau-Gate) und alle Fachstories brauchen Login, Rollen und die Security-Kette.

**Approach:** Bereich `zugang` besitzt die Kontotabelle (Flyway V2) und legt beim Start das Admin-Konto idempotent aus `ADMIN_EMAIL`/`ADMIN_PASSWORT` an. Spring-Security-Form-Login mit Login-Karte im Gästelook, `/admin` mit Sidebar im Admin-Layout aus 1.3, Logout, URL-Regeln mit `RoleHierarchy` und ein Rollenmatrix-Test über alle Routen.

## Boundaries & Constraints

**Always:**
- Konto gehört `zugang` (Entity, Repository, Service); kein Haushalt, keine Fremdreferenz. Rollen als `@Enumerated(STRING)` in Join-Tabelle `konto_rolle`. E-Mail vor Speichern und Login getrimmt und klein geschrieben, eindeutig.
- Migration portabel nach den Regeln in `V1__basis.sql` (IDs über `CREATE SEQUENCE`, keine Identity/Auto-Increment), läuft auf MariaDB und PostgreSQL.
- Passwort nur als Hash über `PasswordEncoderFactories.createDelegatingPasswordEncoder()` (`{bcrypt}…`).
- Login-Seite `GET /login` im Gästelayout (Sprachumschalter, Footer, viersprachig) als Papierkarte im Platzhalter-Look; Felder E-Mail und Passwort mit Labels, Fehler mit `aria-describedby`, Felder ≥ 16 px. Falsche Daten oder unbekannte E-Mail → dieselbe Meldung „E-Mail oder Passwort stimmt nicht.“; nach Logout „Ihr seid abgemeldet.“.
- Nach Login: ADMINISTRATOR → `/admin`, sonst gespeicherte Zielseite bzw. `/`.
- Logout nur per `POST /logout` mit CSRF-Token; Sidebar-Eintrag „Abmelden“ ist ein Formular-Knopf; Gäste-Footer zeigt eingeloggt zusätzlich „Abmelden“.
- `/admin` (Übersicht) und `/admin/gaeste|rueckmeldungen|wunschliste|fotos|rundmail|einstellungen` zeigen Admin-Layout mit aktivem Eintrag und Empty State; Sidebar-Einträge sind echte Links.
- URL-Regeln: `/admin/**` hasRole ADMINISTRATOR; `/gast/**` und `/api/**` authenticated (bis Bereiche eigene Regeln bringen); öffentlich `/`, `/login`, `/datenschutz`, `/impressum`, statische Assets, `/error` sowie ERROR-/FORWARD-Dispatch; übrige Pfade permitAll, damit unbekannte Pfade 404 bleiben. `RoleHierarchy` ADMINISTRATOR > APERO, HOCHZEIT, FERIEN, WUNSCHLISTE, aus dem Enum erzeugt. CSRF überall.
- Session nur per Cookie (`tracking-modes: cookie`, HttpOnly, SameSite Lax), Session-Fixation-Schutz (Boot-Default), Sessions im Speicher.
- Logs ohne Passwort und E-Mail (Anlage-Log nur „Admin-Konto angelegt“).
- Bestehende 1.3-Tests (`SeitenIT`, Asset-Cache-Header, 404 für unbekannte Pfade) bleiben grün.

**Entscheide (Peter, 2026-12-12):**
- Existiert das Konto zu `ADMIN_EMAIL` schon, ändert der Start nichts daran (auch nicht bei geändertem `ADMIN_PASSWORT`); ein in der App gesetztes Passwort wird nie überschrieben.
- Sind `ADMIN_EMAIL` und `ADMIN_PASSWORT` beide leer, startet die App ohne Admin-Konto mit einer Warnung im Log. Ist nur einer der beiden gesetzt, bricht der Start mit klarer Meldung (ohne Werte) ab.
- Spec-Umfang bleibt ganz (~2'700 Tokens akzeptiert).

**Never:**
- Kein Vorschau-Gate, keine CSP/zusätzlichen Security-Header über die Spring-Security-Defaults hinaus, keine Kontextpfad-Arbeit über das Bestehende hinaus (Story 1.5).
- Keine Fehlversuchs-Sperre, kein Magic Link, kein Passwort-vergessen, keine Gast-Konten-Verwaltung (Epics 2/3); keine Profilsprache.
- Keine Argon2-/BouncyCastle-Abhängigkeit; kein `sec:authorize` für fachliche Sektionen (nur für den Abmelden-Link).

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Erster Start | `ADMIN_EMAIL`, `ADMIN_PASSWORT` gesetzt, Tabelle leer | Konto mit Rolle ADMINISTRATOR, Hash `{bcrypt}…` | N/A |
| Zweiter Start | gleiche Werte, Konto existiert | kein zweites Konto | N/A |
| Passwort geändert | Konto existiert, anderes `ADMIN_PASSWORT` | Konto und Hash unverändert | N/A |
| Env leer | beide Werte leer | App startet, Warnung, kein Konto | N/A |
| Env halb | nur einer der Werte gesetzt | Start bricht ab | Meldung ohne Werte |
| E-Mail mit Grossbuchstaben/Leerzeichen | `" Peter@Example.CH "` | gespeichert/gefunden als `peter@example.ch` | N/A |
| Login gültig | richtige Daten, CSRF-Token | 302 → `/admin`, neue Session-ID | N/A |
| Login falsch | falsches Passwort oder unbekannte E-Mail | 302 → `/login?fehler`, neutrale Meldung | keine Details, kein Log der E-Mail |
| Ohne CSRF | `POST /login` ohne Token | 403 | Fehlerseite 403 |
| Anonym auf Admin | `GET /admin/gaeste` | 302 → `/login`, nach Login zurück auf `/admin/gaeste` | N/A |
| Gast ohne Rolle auf Admin | eingeloggt, keine Rolle | 403 Gästefehlerseite | N/A |
| Logout | `POST /logout` mit Token | Session ungültig, 302 → `/login?abgemeldet`; `/admin` danach → Login | N/A |
| Unbekannter Pfad | `GET /gibtsnicht` anonym | 404 wie in 1.3 | N/A |

</frozen-after-approval>

## Code Map

- `pom.xml` -- `spring-boot-starter-security`, `thymeleaf-extras-springsecurity6` (Boot-verwaltet 3.1.7), Test: `spring-boot-starter-security-test` ergänzen.
- `src/main/resources/db/migration/V1__basis.sql` -- Portabilitätsregeln lesen; nie ändern. Neu: `V2__konto.sql`.
- `src/main/resources/application.yaml` -- ergänzen: `zugang.admin.email: ${ADMIN_EMAIL:}`, `zugang.admin.passwort: ${ADMIN_PASSWORT:}` (configtree `/run/secrets/` greift schon), `server.servlet.session.*`.
- `compose.yaml` -- App-Env `ADMIN_EMAIL`/`ADMIN_PASSWORT` aus `.env` durchreichen; `.env.example` hat die Namen schon.
- `common/Rolle.java` -- Enum, unverändert; Quelle für `RoleHierarchy`.
- `common/SeitenModell.java`, `SprachKonfiguration.java` -- Sprache/Locale für Login-Seite; nicht ändern.
- `templates/common/layout-admin.html` + `fragmente.html` (`admin-eintrag` ist heute `disabled` ohne Ziel, `leerzustand(text, aktion, ziel)`) -- Eintrag auf Link mit `@{/admin/...}` umbauen, Abmelden als POST-Formular.
- `templates/common/layout-gast.html` -- Footer um Abmelden-Formular (`sec:authorize="isAuthenticated()"`) ergänzen.
- `templates/error/*.html`, `fragmente :: fehlerkarte` -- Muster für Gästekarte; `static/css/guest.css`/`theme-guest.css` -- Login-Karte nur mit `var(--guest-*)`.
- `src/test/.../common/SeitenIT.java` -- Muster für RANDOM_PORT-IT mit MariaDB, `/produktion`, Testcontroller; `/test/admin` + `templates/test/admin-layout.html` durch echtes `/admin` ersetzen oder belassen.
- `MariaDbIT`/`PostgresIT` -- prüfen nur V1; um V2 erweitern (`pending` leer, Tabelle `konto` vorhanden).
- `ArchitekturTest` -- Konto-Entity nur in `zugang`; `common` darf `zugang` nicht importieren → Security-Konfig in `common` hängt nur an `UserDetailsService`/`PasswordEncoder`-Beans.
- `TemplateRegelnTest`, `BundleTest` -- neue Templates und Keys müssen bestehen (4 Gäste-Bundles, `admin.properties` nur DE).

## Tasks & Acceptance

**Execution:**
- [x] `pom.xml` -- Security-, Thymeleaf-Extras-, Security-Test-Abhängigkeiten.
- [x] `src/main/resources/db/migration/V2__konto.sql` -- `konto_seq`; `konto` (id BIGINT PK, email VARCHAR(254) NOT NULL UNIQUE, passwort_hash VARCHAR(255) NULL, erstellt_am TIMESTAMP NOT NULL); `konto_rolle` (konto_id FK, rolle VARCHAR(30), PK beides); benannte Constraints.
- [x] `zugang/repository/Konto.java`, `KontoRepository.java` -- Entity mit Sequenz-ID, Rollen als `@ElementCollection` `Set<Rolle>`; `findByEmail`.
- [x] `zugang/service/KontoDetailsService.java` -- `UserDetailsService`: normalisierte E-Mail, Rollen → `ROLE_<NAME>`; Konto ohne Hash wie unbekannt.
- [x] `zugang/service/AdminKontoAnlage.java` -- `ApplicationRunner` + `@ConfigurationProperties("zugang.admin")`; Verhalten gemäss Entscheiden; transaktional; Log ohne E-Mail.
- [x] `common/SicherheitsKonfiguration.java` -- `SecurityFilterChain` (Regeln oben, Form-Login `/login`, Fehler-/Logout-URLs, Erfolgs-Handler nach Rolle), `RoleHierarchy`, `PasswordEncoder`-Bean.
- [x] `common/LoginController.java` + `templates/login.html` -- Login-Karte; Keys `login.*` in allen vier Gäste-Bundles.
- [x] `dashboard/web/AdminSeitenController.java` + `templates/admin/platzhalter.html` -- Übersicht und sechs Platzhalterseiten (Titel, aktiver Eintrag, Empty State); Folgestories ersetzen ihren Eintrag.
- [x] `templates/common/layout-admin.html`, `fragmente.html`, `layout-gast.html`, `static/css/guest.css`, `admin.css`, `admin.properties` -- Sidebar-Links, Abmelden-Formulare, Login-Karte.
- [x] `application.yaml`, `compose.yaml` -- Admin-Properties, Session-Cookie.
- [x] Tests: `zugang/AdminKontoAnlageIT` (anlegen, idempotent, Normalisierung, Hash-Präfix, Logs ohne E-Mail/Passwort per Output-Capture, Env leer/halb gesetzt, bestehendes Konto bei geändertem Passwort unverändert), `common/RollenmatrixIT` (MockMvc + `spring-security-test`: jede Route × anonym/Gast ohne Rolle/ADMINISTRATOR; zusätzlich Prüfung, dass jede in `RequestMappingHandlerMapping` registrierte Produktiv-Route in der Matrix vorkommt), `common/LoginIT` (echter Form-Login über HTTP inkl. CSRF, Weiterleitungen, Session-Wechsel, Logout, Meldungen), `MariaDbIT`/`PostgresIT` auf V2 erweitern; `SeitenIT` grün halten.

**Acceptance Criteria:**
- Given eine frische DB und gesetzte Admin-Env, when die App zweimal startet, then gibt es genau ein Konto mit Rolle ADMINISTRATOR und gehashtem Passwort, auf MariaDB und PostgreSQL.
- Given eine neue Route ohne Eintrag im Rollenmatrix-Test, when `./mvnw verify` läuft, then schlägt der Test fehl.
- Given eingeloggter Admin, when er die Sidebar nutzt, then öffnet jeder Eintrag seine Seite mit aktivem Eintrag; „Abmelden“ meldet ab.
- Given `docker compose up --build` mit Admin-Werten in `.env`, when Peter sich unter `http://127.0.0.1:8086/login` einloggt, then landet er auf `/admin` und kann sich abmelden.

## Implementation Notes

- `RequestRejectedHandler` mit 404: Die Spring-Security-Firewall lehnt `//` im Pfad ab (sonst 400); 404 hält `SeitenIT.umschalterBleibtBeiDoppeltemSchraegstrichAufEigenerOrigin` grün, die Firewall bleibt streng.
- `SeitenIT.andererFehlerstatusNutztFallback` prüfte den Fallback über `DELETE /datenschutz` (405); CSRF liefert dafür jetzt korrekt 403. Fallback wird neu über Testroute `/test/konflikt` (409) geprüft, neuer Test `schreibendeMethodeOhneCsrfGibt403`.
- `/test/admin` + `templates/test/admin-layout.html` belassen (der Template-Ordner muss für `TemplateRegelnTest` existieren); echtes `/admin` prüfen `LoginIT` und `RollenmatrixIT`.
- Abmelden als zwei feste Fragmente (`abmelden-gast`, `abmelden-admin`): `__` in Fragment-Argumenten löst Thymeleaf-Vorverarbeitung aus.
- `hibernate.type.preferred_instant_jdbc_type: TIMESTAMP` global, Rollen mit `@JdbcTypeCode(VARCHAR)` (kein natives MariaDB-ENUM).
- Nach Login hat die gespeicherte Zielseite Vorrang; ohne Zielseite ADMINISTRATOR → `/admin`, sonst `/`. Der Redirect trägt Springs `?continue`.

## Spec Change Log

## Review Triage Log

| # | Quelle | Fund | Verdict | Route | Evidenz |
|---|--------|------|---------|-------|---------|
| 1 | verification-gap | Kein Test, dass fehlgeschlagene Logins keine E-Mail/Passwort loggen | medium | patch | Vorverifiziert; `LoginIT` prüft nur Status/Body, Output-Capture nur in `AdminKontoAnlageIT`. |
| 2 | verification-gap | Durchreichen von `ADMIN_*` in `compose.yaml` ungetestet | low | reject | Compose wird im Repo nie automatisch geprüft (auch `DB_PASSWORD` nicht); manuelle Prüfung in Verification. |
| 3 | blind | Session-Cookie ohne `Secure` hinter dem TLS-Proxy | medium | patch | Bei `forward-headers-strategy: framework` sieht Tomcat beim Erzeugen von `JSESSIONID` die unverpackte HTTP-Anfrage; kein `cookie.secure` gesetzt. |
| 4 | blind | Leere `ADMIN_*`-Env überdeckt Docker-Secret-Dateien; `docs/betrieb.md` fehlt | false | — | Lokales Compose hat keine `ADMIN_*`-Secret-Dateien; `docs/betrieb.md` und NAS-Betrieb entstehen erst in 1.5. |
| 5 | blind, edge-case | Rollenmatrix schickt immer GET, Pfadvariablen werden wörtlich angefragt | low | reject | Heute nur GET-Routen ohne Variablen; eine künftige POST-Route fällt laut (405 ≠ 200) und wird von ihrer Story erweitert. |
| 6 | blind | Explizite `permitAll`-Liste vor `anyRequest().permitAll()` wirkungslos | false | — | Kein falsches Verhalten; die Liste dokumentiert die öffentlichen Routen laut Spec. |
| 7 | blind | `/api/**` anonym → 302 auf Login statt 401 | low | reject | Es gibt noch keinen API-Endpunkt; Entry-Point-Regel gehört zur ersten API-Story. |
| 8 | blind | Hinweis „Sitzung abgelaufen“ fehlt | low | reject | Redirect auf Login und Rücksprung funktionieren (RequestCache); nur der Hinweis fehlt, im Epic-Kontext als offen markiert. |
| 9 | blind | Epic-Kontext/Status/Taskliste widersprüchlich | low | reject | Epic-Kontext ist abgeleitet; Sprint-Status wird in Schritt 5 synchronisiert; `admin.properties` brauchte keine Änderung (Key `admin.nav.abmelden` existiert). |
| 10 | blind, edge-case | `GET /login` zeigt eingeloggt erneut das Formular | low | reject | Selten, harmlos; Fix bräuchte zusätzlichen Zweig. |
| 11 | blind | Logout löscht `JSESSIONID` nicht | false | — | Session wird invalidiert; das alte Cookie verweist auf keine Session mehr. |
| 12 | blind | E-Mail nach Fehlversuch leer, Autofokus auf E-Mail | low | reject | Rein komfortbezogen; E-Mail zurückgeben erhöht Fläche (Echo von Eingaben). |
| 13 | blind | Kein sichtbarer Fokus auf neuen Feldern/Knöpfen | false | — | `guest.css:44` `.gast :focus-visible` und `admin.css:28` `.admin :focus-visible` gelten global; `border: 0` entfernt keine Outline. |
| 14 | blind, edge-case | `ADMIN_EMAIL` ungeprüft (Format, > 254 Zeichen); 72-Byte-Grenze mit Mehrbyte-Zeichen ungetestet | low | reject | Konfigurationsfehler des Betreibers fällt beim ersten Login auf; Fix fügt Validierung hinzu. |
| 15 | blind | DB-ITs prüfen `konto_rolle` nur mit `isNotNull` | low | reject | `ddl-auto: validate` prüft Tabellen/Spalten beim Start; Testlücke ohne Nutzerschaden. |
| 16 | blind | Firewall-Ablehnungen still als 404 | low | reject | Nur Debug-Log; Betriebsüberwachung von Angriffsproben ist kein Ziel dieser Story. |
| 17 | edge-case | Konto zu `ADMIN_EMAIL` existiert ohne Rolle ADMINISTRATOR | low | reject | Erst möglich, wenn Gastkonten existieren (Epic 2); Entscheid Peter: bestehendes Konto nie ändern. |
| 18 | edge-case | Geänderte `ADMIN_EMAIL` legt still ein zweites Admin-Konto an | low | reject | Folgt aus Idempotenz pro E-Mail (Entscheid); Peter informiert. |
| 19 | edge-case | Paralleler Insert zwischen `findByEmail` und `save` | false | — | AD-10: genau eine App-Instanz; der Runner läuft einmal pro Start. |
| 20 | edge-case | `rollen == null` im Konto-Konstruktor | false | — | Laute NPE bei einem internen Aufrufer, der immer ein Set übergibt. |
| 21 | edge-case | Login-/Abmelden-Formular nach abgelaufener Session → 403 „nicht freigeschaltet“ | medium | patch | Token liegt in der Session; nach Timeout `MissingCsrfTokenException` → Gäste-403. |

## Design Notes

- **Security in `common`, Konto in `zugang`:** Die Filterkette kennt nur die Beans `UserDetailsService` und `PasswordEncoder`; so bleibt `common → Fachbereich` verboten (ArchUnit).
- **permitAll statt denyAll für Rest:** `denyAll`/`authenticated` als Default würde aus 404 einen Login-Redirect machen. Die Lücke schliesst der Rollenmatrix-Test: jede Controller-Route muss klassifiziert sein.
- **RoleHierarchy:** `RoleHierarchyImpl.withDefaultRolePrefix().role("ADMINISTRATOR").implies(<alle anderen Rollen>)` aus `Rolle.values()` — kein „Admin sieht alles“ ausserhalb davon.
- **BCrypt-Grenze:** Passwörter > 72 Bytes lehnt BCrypt ab; Admin-Anlage bricht dann mit klarer Meldung (ohne Wert) ab.

## Verification

**Commands:**
- `./mvnw clean verify` -- expected: BUILD SUCCESS, alle Tests grün inkl. ArchUnit, Coverage ≥ 80 %.

**Manual checks (if no CLI):**
- `.env` um `ADMIN_EMAIL`/`ADMIN_PASSWORT` ergänzen, `docker compose up --build -d`, `http://127.0.0.1:8086/login`: falsches Passwort → Meldung; richtig → `/admin` mit Sidebar; Sidebar-Seiten zeigen Empty State; Abmelden → Login mit Hinweis; `/admin` danach → Login.
