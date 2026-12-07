# Epic 1 Context: Fundament: Peter kann die App bauen, ausliefern und sich in der Vorschau einloggen

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Epic 1 legt das technische Fundament der Hochzeits-App (greenfield, kein Starter-Template). Peter baut mit `build-release` ein getestetes Docker-Image als tar, startet es lokal per Compose oder auf der Synology-NAS und loggt sich hinter einem gemeinsamen Vorschau-Login unter `/produktion` mit dem Admin-Konto aus der Konfiguration ein, während `/` weiterhin die bestehende Platzhalterseite zeigt. Admin- und Gäste-Layout (vorläufiges Design), vier Sprachen, Fehlerseiten, Datenschutz/Impressum und Security-Header stehen. Hier werden die meisten Querschnittsregeln (Architekturtests, DB-Portabilität, Coverage, Security, Theming, i18n) verankert, auf denen alle späteren Epics aufbauen.

## Stories

- Story 1.1: Projektgerüst mit Build- und Testkette
- Story 1.2: Image, Compose und Release-Skript
- Story 1.3: Layouts, Sprachen und Fehlerseiten
- Story 1.4: Admin-Konto aus der Konfiguration und Login/Logout
- Story 1.5: Vorschau-Gate, Kontextpfad und Security-Header für den Betrieb auf der NAS

## Requirements & Constraints

- **Login/Logout** mit E-Mail und Passwort; falsche Daten ergeben eine neutrale Meldung, die nicht verrät, was falsch war.
- **Erstes Admin-Konto** wird beim Start idempotent aus Env/Docker-Secret angelegt (kein Magic Link, kein zweites Konto bei Neustart), ohne Haushalt.
- **Sprachen:** gesamte Oberfläche in DE, FR, IT, EN; Standard ist die Browsersprache, Fallback DE; Umschalter auf jeder Seite, Wahl per Cookie gemerkt. Umschalter ändert nur die Anzeige, nicht die Profilsprache für Mails (offen).
- **Vorschau-Betrieb:** Bis zum Go-live zeigt `/` den unveränderten Platzhalter; die App läuft unter `/produktion` hinter einem gemeinsamen Vorschau-Passwort (Cookie 30 Tage) und funktioniert dahinter vollständig inkl. persönlicher Logins und Rollen. Gate per Env abschaltbar.
- **Datenschutz und Impressum** von jeder Seite unauffällig im Footer erreichbar, in vier Sprachen; Inhalte vorerst Platzhalter (offen, liefert Peter).
- **Sicherheit:** Passwörter nur als Hash; Secrets nie im Code/Image/Repo; Rollenprüfung serverseitig für jede Route; mindestens `X-Content-Type-Options`, `Referrer-Policy`, keine Server-Version, strikte CSP; Container non-root und read-only; TLS/HSTS im DSM-Reverse-Proxy.
- **Keine Drittanbieter zur Laufzeit:** Schriften, Skripte, Styles selbst ausgeliefert.
- **Betrieb:** MariaDB ≥ 10.11 und PostgreSQL ≥ 14 ohne Code-Änderung; Docker-Image pro Release; Logs ohne Passwörter, Tokens oder E-Mail-Adressen.
- **Qualität:** Testabdeckung > 80 %, durch Gate erzwungen.
- **Design-Flexibilität:** Funktion und Verhalten sind verbindlich, das Aussehen ist vorläufig (Gäste gemäss Prototyp V1, Admin gemäss Tabler-Standard). Offene UX-Punkte werden mit vernünftiger Annahme umgesetzt, als `(offen)` notiert und blockieren nie.

## Technical Decisions

- **Stack:** Java 25 (Temurin), Spring Boot 4.2.x via Maven Wrapper; Security, Hibernate, Flyway 12.x, Thymeleaf (+ extras-springsecurity6), JUnit 6, Testcontainers 2.x gemäss BOM; ArchUnit 1.5.x; springdoc-openapi (Swagger UI nur für ADMINISTRATOR bzw. Profil `local`); Bootstrap 5.3.x (Gäste), Tabler 1.8.x (Admin); Mailpit 1.34.x.
- **Struktur:** Modularer Monolith, Package-by-Feature. Bereiche `zugang`, `gaeste`, `rueckmeldung`, `wunschliste`, `versand`, `fotos`, `inhalte`, `dashboard`, je mit `web` → `service` → `repository`; Querschnitt in `common` (i18n, Fehlerseiten, Layouts/Theme, Security, Vorschau-Gate, Enums `Rolle` und `Anlass`). Deutsche Namen ohne Umlaute.
- **ArchUnit bricht den Build** bei: `web` → `repository`, Zugriff auf fremde Repositories/Entities, `common` → Fachbereich, Zyklen zwischen Bereichen. Fremde Daten nur per ID, über Bereichsgrenzen nur DTOs, Rückmeldungen per `ApplicationEvent`.
- **Datenbank:** Schema nur über Flyway in einem portablen Satz `db/migration`; Zugriff nur über JPA, kein DB-spezifisches SQL. Integrationstests mit Testcontainers gegen `mariadb:10.11` **und** PostgreSQL in jedem Build. Zeit in UTC speichern, in `Europe/Zurich` anzeigen. Kontotabelle gehört `zugang`.
- **Zugang:** Spring-Security-Form-Login, `DelegatingPasswordEncoder` (Argon2/BCrypt), CSRF überall. URLs: `/admin/**` nur ADMINISTRATOR, `/gast/**` eingeloggt (Sektionen später über zentralen Berechtigungs-Service), `/api/**` je Bereich. `RoleHierarchy` stellt ADMINISTRATOR über alle Rollen; ausserhalb davon keine fest verdrahtete Annahme „Admin sieht alles“ (`Rolle` erweiterbar für späteren SUPERADMIN). **Rollenmatrix-Test** prüft jede Route (anonym, Gast ohne Rolle, ADMINISTRATOR) und wird von jeder späteren Story erweitert.
- **Vorschau-Gate:** Servlet-Filter vor Spring Security; Passwort aus Env/Secret; HMAC-signiertes Cookie mit eigenem Schlüssel (`HttpOnly`, `Secure`, `SameSite`, `Path` = Kontextpfad, 30 Tage); CSRF-Token im Formular; Fehlversuche gedrosselt; manipuliertes Cookie abgelehnt; `/actuator/health` und statische Assets ausgenommen; Rücksprung auf die ursprüngliche Seite.
- **Kontextpfad:** `server.servlet.context-path` aus Env (`/produktion` vor, `/` nach Go-live); alle Links über `@{...}`, Redirects und Cookies kontextrelativ, kein absoluter Pfad oder Host in Code/Templates; `forward-headers-strategy=framework` (nur `https`-URLs hinter Proxy). Test startet die App mit beiden Kontextpfaden.
- **Instanz/Sessions:** genau eine Instanz, Sessions im Arbeitsspeicher.
- **Konfiguration:** Profile `local` und `nas` plus Env; Secrets (DB, SMTP, DeepL, Vorschau-Passwort, HMAC-Schlüssel, Admin-Konto) nur Env/Docker-Secret; im Repo nur `.env.example` mit Variablennamen.
- **Image:** Mehrstufiges Dockerfile ohne Tests; Build-Stage `eclipse-temurin:25-jdk-alpine-3.24` erzeugt jlink-Runtime (Module per `jdeps`), Runtime-Stage `alpine:3.24`; nie `latest`; non-root, read-only Root-FS, `/tmp` als tmpfs, `/data` als Volume; plattformneutral.
- **Release:** Skript `build-release` führt zuerst `./mvnw verify` (Tests, beide DBs, ArchUnit, Coverage 80 %) aus, nur bei Erfolg `docker buildx` → `wedding-<version>-amd64.tar`, Image-Tag = Version; `arm64` per Parameter. Ziel DS925+, Memory-Limit 768 MB, `-XX:MaxRAMPercentage=75`.
- **Lokal:** `docker compose up --build` startet App (gleiches Dockerfile), MariaDB 10.11 und Mailpit; App auf `127.0.0.1:8086` (intern `8080`).
- **Betrieb/Header:** Logs nur nach stdout, Docker-Log-Rotation; `/actuator/health` auf separatem, nicht publiziertem Management-Port als Healthcheck; `restart: unless-stopped`. CSP strikt `'self'` (kein Inline-Script, keine Inline-Handler, Daten an Skripte über `data-*`). Dynamische Seiten `Cache-Control: no-store`, statische Assets mit Hash im Dateinamen und langem Cache.
- **NAS-Routing:** DSM-Reverse-Proxy (TLS, Let's Encrypt, HSTS) → Platzhalter-nginx `127.0.0.1:8085`; dieser liefert `/` unverändert und leitet `/produktion/` per `proxy_pass` an `127.0.0.1:8086` mit `X-Forwarded-Proto/For` und `client_max_body_size 20m`. Ports nur auf `127.0.0.1`. Betriebsanleitung `docs/betrieb.md` (Proxy, Ports, `docker load`, Secrets, DB-Dump vor jedem Release; Rollback = vorheriges Image + Restore, Flyway nur vorwärts).
- **i18n:** Alle Texte nur über `messages_de/fr/it/en.properties`, kein Text in Template oder Code; Test prüft gleiche Schlüssel in allen vier Bundles. Admin-Texte laufen ebenfalls über Message-Keys, gepflegt wird vorerst nur DE. Schweizer Schreibweise (ss), Gäste werden mit „ihr“ angesprochen, Brautpaar spricht als „wir“.
- **Theming:** Zwei Thymeleaf-Layouts in `common` (Admin = Tabler, Gast = Bootstrap). Gästedesign nur über CSS Custom Properties in einer Theme-Datei (`guest-*`-Tokens aus DESIGN.md als Vorgabewerte), Admin mit `admin-*`-Tokens. Test schlägt fehl, wenn ein Template Hex-Farbwerte oder `style`-Attribute enthält.

## UX & Interaction Patterns

- **Login-Karte** (`guest-login-card`): Papierkarte auf abgedunkeltem Foto, Sprachumschalter oben, Felder, Primär-Button; dient für Login und Vorschau-Login (Vorschau: ein Passwortfeld, nur DE). Fehler am Feld mit Fokus.
- **Fehlerseiten** (`guest-error-page`) für 403, 404, 500: ein Satz, eine Aktion („Zur Homepage“), Sprachumschalter, keine technischen Details; echte HTTP-404.
- **Sprachumschalter** (`guest-lang-switch`): Pillen DE · FR · IT · EN mit `aria-pressed`, auf allen Seiten inkl. Login und Fehlerseiten. `lang`-Attribut `de-CH`, `fr-CH`, `it-CH`, `en`.
- **Admin-Layout:** vertikale Sidebar 232 px (Übersicht · Gäste · Rückmeldungen · Wunschliste · Fotos · Rundmail · Einstellungen · Gästeansicht · Abmelden); unter `lg` Top-Navigation mit Hamburger; Inhalt max. 1200 px. Admin landet nach Login auf `/admin` (Übersicht); noch nicht gebaute Seiten zeigen einen Empty State (ein Satz + eine Aktion).
- **Footer** (`guest-footer`) mit Abmelden, Datenschutz, Impressum.
- **Interaktion:** Links und Formular-Posts mit Post/Redirect/Get + Flash-Meldung; JavaScript nur wo nötig, kein Inline-Script.
- **Barrierefreiheit** (Messlatte WCAG 2.2 AA, offen): sichtbarer Fokusring, Kontrast, Labels, Tippziele ≥ 44 px, Gästetext mindestens 16 px; Schriften (Alice, Zilla Slab, Pinyon Script) selbst gehostet als woff2.

## Cross-Story Dependencies

- 1.1 ist Voraussetzung für alles (Gerüst, ArchUnit, Testcontainers, Coverage-Gate, Profile). 1.2 paketiert das Gerüst und braucht 1.1.
- 1.3 liefert Layouts, i18n und Fehlerseiten, die 1.4 (Login-Seite, Admin-Sidebar) und 1.5 (Vorschau-Login) nutzen.
- 1.4 legt die erste Fachtabelle (Konto in `zugang`), Security-Konfiguration und den Rollenmatrix-Test an; 1.5 baut darauf auf (Gate vor Spring Security, Login/Redirects unter Kontextpfad).
- Später: Epic 2 und 3 erweitern Konten/Rollen und den Rollenmatrix-Test; Epic 3 baut `versand` (Outbox) und die Gäste-Seite; Epic 8 schaltet per Umkonfiguration live (Kontextpfad `/`, Gate aus, 301 von `/produktion/**`), das in Epic 1 bereits ohne Code-Änderung möglich sein muss.
