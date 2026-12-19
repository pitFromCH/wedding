---
name: 'Hochzeits-App Jana & Claudio'
type: architecture-spine
purpose: build-substrate
altitude: initiative
paradigm: 'Modularer Monolith, Package-by-Feature, innen geschichtet (web -> service -> repository)'
scope: 'Ganzes System: Spring-Boot-App, Build, Auslieferung und Betrieb auf der Synology'
status: final
created: '2026-12-06'
updated: '2026-12-13' # Sprint Change Proposal 2026-12-13: AD-9, AD-15, AD-19, Topologie
binds: [F1, F2, F3, F4, F5, F6, F7, F8, F9, F10, NFR-1, NFR-2, NFR-3, NFR-4, NFR-5, NFR-7, NFR-8, NFR-9, NFR-10, NFR-11, NFR-12, NFR-13, NFR-14, NFR-16, NFR-17, NFR-18]
sources:
  - ../../prds/prd-wedding-2026-11-29/prd.md
  - ../../prds/prd-wedding-2026-11-29/addendum.md
  - ../../ux-designs/ux-wedding-2026-11-29/EXPERIENCE.md
  - ../../ux-designs/ux-wedding-2026-11-29/DESIGN.md
  - ./.memlog.md
  - ./reviews/review-rubric.md
  - ./reviews/review-adversarial.md
  - ./reviews/reconcile-inputs.md
  - ./reviews/review-versions.md
companions: []
---

# Architecture Spine – Hochzeits-App Jana & Claudio

## Design Paradigm

**Modularer Monolith, Package-by-Feature, innen geschichtet.** Eine Spring-Boot-Anwendung, ein Deployment-Artefakt, eine laufende Instanz. Oberste Gliederung sind Fachbereiche (Pakete), nicht technische Schichten. Jeder Fachbereich hat intern die Schichten `web` -> `service` -> `repository`. `common` enthält nur Querschnitt und hängt von keinem Fachbereich ab.

| Ebene | Paket (unter dem Basispaket der App) | Inhalt |
| --- | --- | --- |
| Fachbereich | `zugang`, `gaeste`, `rueckmeldung`, `wunschliste`, `versand`, `fotos`, `inhalte`, `dashboard` (Admin-Dashboard) | je ein Bereich mit eigenen Tabellen |
| Schicht im Bereich | `<bereich>.web` | Thymeleaf-Controller und JSON-Endpunkte unter `/api/**` (AD-20); rufen nur Services |
| Schicht im Bereich | `<bereich>.service` | Fachlogik, Transaktionen, öffentliche API des Bereichs (DTOs, Events) |
| Schicht im Bereich | `<bereich>.repository` | JPA-Entities und Spring-Data-Repositories des Bereichs |
| Querschnitt | `common` | i18n, Fehlerseiten, Layouts und Theme (AD-21), Security-Konfiguration, Vorschau-Gate, `Uebersetzer`, gemeinsame Enums `Rolle` und `Anlass` |

## Invariants & Rules

```mermaid
flowchart LR
  subgraph G["gaeste"]
    GW["web"] --> GS["service"] --> GR["repository"]
  end
  subgraph Z["zugang"]
    ZW["web"] --> ZS["service"] --> ZR["repository"]
  end
  subgraph V["versand"]
    VS["service"] --> VR["repository (Outbox)"]
    VS --> SMTP["SMTP Infomaniak"]
  end
  GS -->|"nur Service, IDs + DTOs"| ZS
  GS -->|"Mail-Auftrag"| VS
  VS -. "ApplicationEvent, z.B. MailVersendet" .-> GS
  GW --> C["common"]
  GS --> C
  ZW --> C
  ZS --> C
  VS --> C
```

Das Diagramm zeigt das Muster an drei Bereichen; es gilt für alle. Erlaubt: `web` -> eigener oder fremder `service`; `service` -> eigenes `repository`, fremder `service` (azyklisch), `common`; Rückmeldung gegen die Abhängigkeitsrichtung nur per Spring `ApplicationEvent`. Verboten: `web` -> `repository`, Zugriff auf fremde Repositories oder Entities, Zyklen zwischen Bereichen, `common` -> Fachbereich, `zugang` -> `gaeste`, SMTP ausserhalb von `versand`.

### AD-1 — Modularer Monolith mit Package-by-Feature [ADOPTED]

- **Binds:** all
- **Prevents:** dass Stories nach technischen Schichten (`controller/`, `service/`) oder nach eigenem Schnitt gliedern und Bereiche ineinander wachsen.
- **Rule:** Code liegt im Paket seines Fachbereichs mit den Unterpaketen `web`, `service`, `repository`. Querschnitt liegt in `common`; `common` importiert keinen Fachbereich. Ein neuer Fachbereich wird als neues Top-Level-Paket angelegt, nicht als Unterpaket eines bestehenden.

### AD-2 — Datenbesitz und Schnittstellen zwischen Bereichen, per ArchUnit erzwungen [ADOPTED]

- **Binds:** all; NFR-13
- **Prevents:** dass zwei Bereiche dieselbe Tabelle schreiben, Service-Zyklen entstehen, Entities über Bereichsgrenzen wandern oder Fachlogik in Controller und Templates verstreut wird.
- **Rule:** Jede Tabelle/Entity gehört genau einem Bereich; andere Bereiche lesen und schreiben sie nur über den Service dieses Bereichs. Abhängigkeiten zwischen Bereichen sind azyklisch. Referenzen auf fremde Daten nur per ID; Austausch nur über DTOs, nie über Entities. Rückmeldungen gegen die Abhängigkeitsrichtung nur per Spring `ApplicationEvent` (z.B. `MailVersendet`, `KontoWirdGeloescht`). Die gemeinsamen Enums `Rolle` und `Anlass` liegen in `common`. Controller rufen nur Services; keine Fachlogik in Controller oder Thymeleaf-Template. Ein ArchUnit-Test prüft Schichtregeln, Fremdzugriffe und `slices().should().beFreeOfCycles()` und bricht bei Verstoss den Build.

| Daten | Besitzer | Festgelegt |
| --- | --- | --- |
| Konto: E-Mail, Rollen, Sprache, Passwort-Hash, Tokens, Sperre | `zugang` | Admin-Konto hat keinen Haushalt |
| Haushalt: Namen, Einladungsstatus, `konto_id` | `gaeste` | `gaeste` hängt von `zugang` ab, nie umgekehrt |
| Versandauftrag (Outbox) | `versand` | AD-5 |
| Geschenk inkl. Zähler `verfuegbar` | `wunschliste` | AD-4 |
| Foto-Metadaten (Dateien in `/data`) | `fotos` | AD-6 |

### AD-3 — Portables Schema: Flyway + JPA, getestet gegen MariaDB und PostgreSQL [ADOPTED]

- **Binds:** NFR-9; alle Bereiche mit Tabellen
- **Prevents:** dass eine Story datenbankspezifisches SQL oder Schema-Änderungen ausserhalb der Migrationen einführt, PostgreSQL bricht oder gegen eine zu alte Datenbank entwickelt wird.
- **Rule:** Schema-Änderungen nur als Flyway-Migration in einem einzigen Satz portabler SQL-Skripte (keine Varianten pro Datenbank); Flyway über `spring-boot-starter-flyway` mit `flyway-mysql` und `flyway-database-postgresql`. Datenzugriff der App nur über JPA/Hibernate, kein datenbankspezifisches SQL. Unterstützt werden MariaDB ab 10.11 und PostgreSQL ab 14. Jeder Build führt Integrationstests mit Testcontainers gegen MariaDB (`mariadb:10.11`) **und** PostgreSQL aus.

### AD-4 — Optimistisches Locking und ein einziger Geschenk-Zähler [ADOPTED]

- **Binds:** F5, F7 (FR-23, FR-41, S3); alle veränderbaren Entities
- **Prevents:** Überbuchung von Geschenken, verlorene Updates und auseinanderlaufende Bestandsberechnungen.
- **Rule:** Veränderbare Entities tragen `@Version`. `Geschenk.verfuegbar` ist der einzige Zähler für den Bestand und wird bei jeder Reservation und jeder Aufhebung angepasst; die Datenbank erzwingt `CHECK (verfuegbar >= 0)`. Ein Versionskonflikt führt zu einer fachlichen Meldung; die betroffene Aktion wird alles-oder-nichts zurückgerollt. Ein Paralleltest gegen beide Datenbanken belegt, dass der Zähler nie unter null fällt.

### AD-5 — Mailversand nur über die Outbox im Bereich versand [ADOPTED]

- **Binds:** F2, F4, F5, F6 (FR-6, FR-8, FR-20, FR-24, FR-30–33), NFR-4, NFR-18
- **Prevents:** dass Bereiche selbst SMTP ansprechen, Massenmails ungedrosselt senden, Einzelmails hinter Massenläufen warten, Aufträge verloren gehen, Mails doppelt versendet werden oder Mailinhalte und Tokens dauerhaft gespeichert bleiben.
- **Rule:**
  - Jede Mail ist ein Auftrag in der Outbox-Tabelle von `versand`; andere Bereiche erzeugen Aufträge nur über den `versand`-Service. Nur `versand` spricht SMTP.
  - Ein Auftrag hat `typ`, `lauf_id` und `prioritaet` (`EINZEL` oder `MASSE`); `EINZEL` wird vor `MASSE` versendet. Höchstens ein Massenlauf gleichzeitig.
  - Versand über SMTP von Infomaniak, eine Mail pro Empfänger. Ein Scheduler versendet in Etappen von 50 Mails mit Pause und setzt nach einem Neustart fort. Er zählt die versendeten Mails pro Kalendertag (Europe/Zurich) und pausiert bei Erreichen des Tageskontingents (500) bis zum nächsten Tag. Etappengrösse, Pause und Tageskontingent sind konfigurierbar (ersetzt die 10er-Etappen aus NFR-18).
  - Magic-Link-Aufträge speichern nur Typ und `konto_id`; das Token erzeugt `zugang` erst beim Versand über den Port `LinkErzeuger`. Der Port liegt in `versand`, die Implementierung in `zugang`; Abhängigkeit nur `zugang → versand`.
  - Bei der Rundmail hält die Outbox nur die fertige Mail pro Empfänger bis zum Versand; der Rundmail-Text selbst wird nicht gespeichert. Nach dem Versand wird der Mailinhalt geleert.
  - Ein Auftrag in `in_versand` wird beim Neustart auf `fehlgeschlagen` gesetzt (kein Doppelversand). Kein automatischer Retry: Der Admin sendet einzeln oder gesammelt erneut, nur an offene oder fehlgeschlagene Empfänger.
  - Abbrechen wirkt nur pro Lauf und setzt dessen offene Aufträge auf `abgebrochen`. Fortschritt und Fehlerliste werden aus der Outbox gelesen.
  - „Passwort vergessen“ ist gedrosselt: höchstens eine Link-Mail pro Konto pro Zeitfenster.

```mermaid
stateDiagram-v2
  [*] --> offen : Auftrag erzeugt
  offen --> in_versand : Etappe startet
  in_versand --> gesendet : SMTP ok, Inhalt geleert
  in_versand --> fehlgeschlagen : SMTP-Fehler oder Neustart
  offen --> abgebrochen : Lauf abgebrochen
  fehlgeschlagen --> offen : Admin sendet erneut
  gesendet --> [*]
  abgebrochen --> [*]
```

### AD-6 — Fotos in /data, nur rollengeprüft ausgeliefert [ADOPTED]

- **Binds:** F3, F8 (FR-15, FR-42), S4
- **Prevents:** Fotos als BLOB in der DB, statisch erreichbare Fotos ohne Rolle, ratbare Dateinamen und uneinheitliche Upload-Limits entlang der Kette.
- **Rule:** Fotos und Uploads liegen im Docker-Volume `/data`; die DB hält nur Metadaten (Bereich `fotos`). Dateinamen sind UUIDs. Ausgeliefert wird nur über den `fotos`-Controller mit Rollenprüfung und `Cache-Control: private`; kein Resource-Handler auf `/data`. Upload: ein Request pro Datei; Limit 20 MB durchgängig in Spring Multipart und im Tomcat-Connector (kein Proxy davor, AD-15); temporäre Upload-Dateien in `/data/tmp`. Das Root-Dateisystem ist read-only; ausser `/data` ist nur `/tmp` (tmpfs) beschreibbar.

### AD-7 — Zugang: Form-Login, URL-Schema, Rollen auf zwei Ebenen [ADOPTED]

- **Binds:** F1, F2, F3, F6 (FR-2–13, FR-29), NFR-2, NFR-3, S4
- **Prevents:** uneinheitliche Login-, Token- und Rollenprüfungen je Story und weiterlaufende Sessions gesperrter Konten.
- **Rule:**
  - Spring Security Form-Login; Passwörter über `DelegatingPasswordEncoder` (Argon2/BCrypt). CSRF überall aktiv.
  - Magic-Link-Tokens nur als Hash gespeichert; ein neuer Link invalidiert alle älteren desselben Kontos; gesperrte Konten können keinen Link einlösen. Fehlversuche und Sperre pro Konto in der DB.
  - URL-Schema: `/admin/**` nur `ADMINISTRATOR`; `/gast/**` für Gäste, Sektionen über einen zentralen Berechtigungs-Service; `/api/**` je Bereich (AD-20).
  - `RoleHierarchy`: `ADMINISTRATOR` steht über allen Rollen. Service-Methoden sind zusätzlich mit `@PreAuthorize` geschützt. Ein Rollenmatrix-Test prüft jede Route.
  - Sperre oder Rollenänderung invalidiert bestehende Sessions des Kontos.

### AD-8 — Vorschau-Gate als Servlet-Filter vor Spring Security [ADOPTED]

- **Binds:** F10 (FR-46–48)
- **Prevents:** dass der Vorschauschutz mit dem persönlichen Login vermischt, im Code statt per Konfiguration abgeschaltet oder per Durchprobieren umgangen wird.
- **Rule:** Ein Servlet-Filter vor der Spring-Security-Kette prüft das Vorschau-Passwort (aus Env/Docker-Secret) und setzt ein per HMAC signiertes Cookie (`HttpOnly`, `Secure`, `SameSite`, `Path` = Kontextpfad, Gültigkeit gemäss FR-46); der HMAC-Schlüssel ist ein eigenes Secret. Das Formular trägt ein CSRF-Token; Fehlversuche werden gedrosselt. Ausgenommen sind `/actuator/health` und statische Assets. Der Filter ist per Env abschaltbar; der Go-live schaltet ihn ab. Innerhalb des Gates gilt zusätzlich das persönliche Login (AD-7).

### AD-9 — Kontextpfad per Konfiguration, keine hartkodierten Pfade [ADOPTED]

- **Binds:** all (Templates, Controller, Mails), F10
- **Prevents:** dass die App nach dem Umstellen von `/produktion` auf `/` kaputte Links, Redirects oder Cookies hat oder alte Links aus Mails ins Leere führen.
- **Rule:** `server.servlet.context-path` kommt aus Env (`/produktion` vor, `/` nach Go-live). Alle Links via Thymeleaf `@{...}`; Redirects und Cookies kontextrelativ; Links in Mails aus der konfigurierten Basis-URL. `server.forward-headers-strategy=framework` (Profil `nas`: `none`, siehe AD-15). Kein absoluter Pfad und kein Host im Code oder Template. Nach Go-live leitet die App `/produktion/**` per 301 auf denselben Pfad ohne Präfix um. Solange der Kontextpfad nicht `/` ist, gehört `/` ausserhalb davon dem Platzhalter (AD-15).

### AD-10 — Genau eine App-Instanz, Sessions im Arbeitsspeicher [ADOPTED]

- **Binds:** all; AD-5 (Scheduler)
- **Prevents:** dass jemand die App skaliert oder parallel startet und damit doppelte Mails oder verlorene Logins erzeugt.
- **Rule:** Die App ist bewusst nicht stateless: HTTP-Sessions liegen im Arbeitsspeicher, ein Neustart meldet alle ab. Es läuft immer genau **eine** App-Instanz. Kein Code darf eine zweite Instanz voraussetzen oder Session-Daten extern ablegen.

### AD-11 — i18n über Message-Bundles, Mails in Profilsprache [ADOPTED]

- **Binds:** NFR-7, FR-3, alle Templates und Mails
- **Prevents:** hartkodierte Texte und uneinheitliche Sprachwahl zwischen Seite und Mail.
- **Rule:** UI- und Anlasstexte stehen in `messages_de.properties`, `messages_fr.properties`, `messages_it.properties`, `messages_en.properties`. Die Anzeigesprache kommt aus Cookie bzw. Profil. Mails werden immer in der Profilsprache des Empfängers erzeugt.

### AD-12 — Übersetzung hinter einer Schnittstelle, vom Admin korrigierbar [ADOPTED]

- **Binds:** FR-33, FR-36, NFR-5, NFR-17
- **Prevents:** direkte DeepL-Aufrufe aus Fachbereichen, Übersetzung zur Anzeigezeit, unkorrigierbare Maschinenübersetzungen und unvollständige Sprachfassungen.
- **Rule:** Schnittstelle `Uebersetzer` in `common`; DeepL ist ein austauschbarer Adapter, im Test ein Dummy. Vor dem Speichern bzw. Versand sieht der Admin alle vier Fassungen und kann jede bearbeiten; gespeichert bzw. versendet wird, was der Admin bestätigt. Gespeicherte Inhalte (z.B. Geschenke) halten alle vier Fassungen in der DB; der Rundmail-Text wird nicht gespeichert (AD-5). Fällt DeepL aus, bleiben die Übersetzungsfelder leer und der Admin füllt sie von Hand; gespeichert wird nur mit allen vier Sprachen.

### AD-13 — Zeit: UTC speichern, Europe/Zurich anzeigen [ADOPTED]

- **Binds:** FR-19, FR-34, Countdown, Magic-Link-Gültigkeit (FR-8)
- **Prevents:** um eine Stunde verschobene Fristen und gemischte Zeitzonen in der DB.
- **Rule:** Zeitpunkte werden in UTC gespeichert. Anzeige und fachliche Fristen (Anmeldeschluss, Countdown) werden in `Europe/Zurich` berechnet.

### AD-14 — Konfiguration und Secrets [ADOPTED]

- **Binds:** NFR-2, FR-50, alle Umgebungen
- **Prevents:** Secrets im Git oder Image, uneinheitliche Konfigurationswege und doppelt angelegte Admin-Konten.
- **Rule:** Spring-Profile `local` und `nas` plus Env-Variablen. Secrets nur als Docker-Secret/Env, nie im Git und nie im Image: DB, SMTP, DeepL, Vorschau-Passwort, HMAC-Schlüssel des Vorschau-Gates, Zugangsdaten des ersten Admin-Kontos. Das Admin-Konto wird beim Start idempotent aus Env angelegt. Im Repo liegt nur `.env.example` ohne Werte.

### AD-15 — TLS in der App mit ACME, kein Reverse-Proxy [ADOPTED, geändert 2026-12-13 und 2026-12-19]

- **Binds:** NFR-1, NFR-16, F10 (FR-45, FR-48)
- **Prevents:** Zertifikate im Image oder Repo, abgelaufene Zertifikate durch Handarbeit, `http://`-Links und vom Client gefälschte `X-Forwarded-*`-Header.
- **Rule:**
  - TLS terminiert in der App: Spring-Boot-SSL-Bundle aus `fullchain.pem`/`privkey.pem` in `/data/tls/`, per Env schaltbar, Neuladen bei Dateiänderung ohne Neustart.
  - Let's Encrypt holt und erneuert die App selbst per ACME (Bibliothek acme4j, Story 8.4); Kontoschlüssel in `/data/tls/`. Bis dahin legt Peter das Zertifikat von Hand ab.
  - Challenge-Weg wird in Story 8.4 entschieden, weil Router-Port 80 heute auf einen bestehenden Apache zeigt: HTTP-01 über Port 80 direkt oder über den Apache auf einen ACME-Port der App, der nur `/.well-known/acme-challenge/**` beantwortet und sonst auf HTTPS umleitet, oder DNS-01.
  - Kein Reverse-Proxy und kein nginx vor der App; Profil `nas`: `forward-headers-strategy=none`.
  - Platzhalter in der App: Ist der Kontextpfad nicht `/`, liefert der eingebettete Tomcat zusätzlich einen statischen Bereich auf `/` mit den Dateien aus `platzhalter/` (im Image, read-only) aus; Unbekanntes ausserhalb des Kontextpfads zeigt den Platzhalter. Kein Spring, kein Gate, keine Session. Header wie der bisherige nginx: `X-Content-Type-Options`, `Referrer-Policy`, keine Server-Version, `index.html` mit `no-cache`; keine strikte CSP (Inline-Code und Google Fonts im Platzhalter). Mit Kontextpfad `/` gibt es diesen Bereich nicht.
  - Ports: App `8086` → intern `8080` (HTTPS, öffentlich; `/` = Platzhalter, `/produktion` = App bis Go-live), ACME-Port (HTTP, nur bei HTTP-01), alter Platzhalter-Container `8085` läuft parallel bis Go-live, Management `8081` nur intern, MariaDB nie publiziert.
  - HSTS setzt die App ab Go-live per Env; vorher aus, weil der Platzhalter auf demselben Host per HTTP läuft.
  - Go-live ohne Code-Änderung: Kontextpfad `/` (AD-9; damit entfällt der Platzhalter in der App), Vorschau-Gate aus (AD-8), HSTS an, Platzhalter-Container 8085 stoppen, Router-Freigabe 8085 schliessen. Gäste-Adresse `https://janaundclaudio.andreses.ch:8086`.

### AD-16 — Image: Dockerfile paketiert nur, jlink, non-root, read-only [ADOPTED]

- **Binds:** NFR-10, NFR-16
- **Prevents:** grosse oder root-laufende Images, unterschiedliche musl-Stände zwischen Build und Runtime und Images mit nicht reproduzierbarer Basis.
- **Rule:** Mehrstufiger Dockerfile ohne Tests: Die Build-Stage (`eclipse-temurin:25-jdk-alpine-3.24`) erstellt die jlink-Custom-Runtime (Module per `jdeps`) auf der Zielplattform (JEP 493, keine JMODs); die Runtime-Stage ist `alpine:3.24`. Beide Stages laufen auf derselben Alpine-Minor; eine Anpassung der Minor erfolgt bewusst per Commit, nie über `latest` oder einen gleitenden Tag. Bei Bildverarbeitung enthält die Runtime `fontconfig` und `ttf-dejavu`. Container läuft non-root mit read-only Root-FS, nur `/tmp` als tmpfs. Dockerfile ist plattformneutral (keine arch-spezifischen Binaries).

### AD-17 — Build und Auslieferung: erst mvnw verify, dann tar ohne Registry [ADOPTED]

- **Binds:** NFR-10, NFR-13, Betrieb
- **Prevents:** ungetestete Releases, abweichende Release-Wege (Registry, CI-Push, Build auf der NAS) und tar-Formate, die der Container Manager nicht laden kann.
- **Rule:** Build-Tool ist Maven über den Wrapper. Build lokal auf Peters PC über ein Build-Skript: zuerst `./mvnw verify` auf dem Host (JUnit, Testcontainers gegen beide DBs, ArchUnit, Coverage-Gate 80 % gemäss NFR-13); nur bei Erfolg `docker buildx build --platform linux/amd64 --provenance=false --sbom=false --output type=docker,dest=wedding-<version>-amd64.tar`. `linux/arm64` per Parameter, ein tar pro Plattform (`wedding-<version>-<arch>.tar`). Import auf der Synology per `docker load`. Zielplattform ist die DS925+ (x86_64) mit MariaDB ab 10.11 (Synology-Paket oder Container `mariadb:10.11`); App-Container mit Memory-Limit 768 MB und `-XX:MaxRAMPercentage=75`. Auf der DS218+ (MariaDB 10.3) läuft die App erst, wenn dort MariaDB auf ab 10.11 gebracht ist; bis zum Umzug wird lokal per Compose getestet. Image-Tag = App-Version (z.B. `wedding:1.3.0`), nie `latest`.

### AD-18 — Lokale Ausführung mit derselben Image-Definition [ADOPTED]

- **Binds:** Entwicklung, alle Stories
- **Prevents:** dass lokal ein anderes Laufzeitbild getestet wird als auf der NAS läuft.
- **Rule:** `docker compose up --build` startet das App-Image aus demselben Dockerfile wie für die NAS, eine lokale MariaDB und Mailpit als Test-SMTP, ohne Tests. Das Release-tar entsteht nur über das Build-Skript (AD-17).

### AD-19 — Betrieb: Logs, Health, Header, CSP, Release und Rollback [ADOPTED]

- **Binds:** NFR-11, NFR-14, NFR-16, S5
- **Prevents:** Personendaten in Logs, volllaufende Platten, öffentlich erreichbare Actuator-Endpunkte, Inline-Skripte, die die CSP aufweichen, und Releases ohne Rückweg.
- **Rule:**
  - Logs nur nach stdout; keine E-Mail-Adressen, Tokens oder Passwörter im Log. Docker-Log-Rotation (`max-size`, `max-file`).
  - `/actuator/health` auf separatem `management.server.port`, nicht publiziert; Docker-Healthcheck und `restart: unless-stopped`.
  - CSP, `X-Content-Type-Options`, `Referrer-Policy`, keine Server-Version und (ab Go-live) HSTS setzt die App (AD-15); der Platzhalter (in der App unter `/` und im alten Container auf 8085) hat eigene, schwächere Header ohne strikte CSP, weil er unverändert übernommen wird. CSP strikt `'self'`: kein Inline-Script, keine Inline-Handler; Daten an Skripte nur über `data-*`-Attribute.
  - Backup: Die Synology-Sicherung sichert täglich MariaDB und Volume `/data`.
  - Caching: dynamische Seiten `Cache-Control: no-store`; statische Assets mit Versions-Hash im Dateinamen und langem Cache; kein Proxy-Cache vor der App.
  - Release-Ablauf: DB-Dump vor `docker load`; Rollback = vorheriges Image plus Restore des Dumps (Flyway nur vorwärts).

### AD-20 — REST-API nur für die eigenen Seiten [ADOPTED]

- **Binds:** Addendum (REST/OpenAPI); dynamische Teile wie Versandfortschritt, Wunschliste-Reservation, Foto-Upload
- **Prevents:** eine zweite Authentifizierung, doppelte Fachlogik neben den Thymeleaf-Controllern und eine öffentlich dokumentierte API.
- **Rule:** JSON-Endpunkte nur für die eigenen Seiten, unter `/api/**` im jeweiligen Fachbereich (`<bereich>.web`); sie rufen dieselben Services wie die Thymeleaf-Controller. Authentifizierung über die Session (Form-Login) plus CSRF, kein Token-Login. OpenAPI über springdoc; Swagger UI nur für `ADMINISTRATOR` bzw. nur im Profil `local`.

### AD-21 — Theming getrennt von Templates und Fachlogik [ADOPTED]

- **Binds:** NFR-8, alle Templates
- **Prevents:** dass Designrunden des Brautpaars Templates oder Fachlogik ändern müssen und Farben über Templates verstreut werden.
- **Rule:** Zwei Layouts in `common`: Admin (Tabler) und Gast. Das Gästedesign wird nur über CSS Custom Properties in einer Theme-Datei gesteuert. Keine Hex-Werte und keine Inline-Styles in Templates.

## Consistency Conventions

| Concern | Convention |
| --- | --- |
| Paket- und Bereichsnamen | Deutsche Fachbegriffe ohne Umlaute, klein (`zugang`, `gaeste`, `rueckmeldung`, `wunschliste`, `versand`, `fotos`, `inhalte`, `dashboard`); Unterpakete immer `web`, `service`, `repository` |
| Referenzen und Austausch | Fremde Daten nur per ID (z.B. `konto_id`); über Bereichsgrenzen nur DTOs; Rückmeldungen als `ApplicationEvent` (AD-2) |
| Gemeinsame Typen | `Rolle` und `Anlass` nur aus `common` |
| URLs | `/admin/**`, `/gast/**`, `/api/**`; Links nur über `@{...}` und konfigurierte Basis-URL (AD-7, AD-9, AD-20) |
| Migrationen | `db/migration`, ein portabler Satz (AD-3) |
| Datum und Zeit | Speicherung UTC, Anzeige und Fristen `Europe/Zurich` (AD-13) |
| Fehler | Fachliche Konflikte als verständliche Meldung, Aktion alles-oder-nichts (AD-4); eigene 403- und 404-Seiten in `common` |
| Texte | Kein Text im Template oder Code, nur Message-Keys (AD-11); deutsche Texte in Schweizer Schreibweise, Anrede gemäss NFR-15 |
| Styles und Skripte | Nur Theme-Variablen, keine Hex-Werte oder Inline-Styles (AD-21); kein Inline-Script, Daten über `data-*` (AD-19) |
| Zustandsänderung | Nur über Services in Transaktionen; veränderbare Entities mit `@Version` (AD-4) |
| Mail | Nur Outbox-Auftrag über den `versand`-Service, minimaler Inhalt (NFR-4), Profilsprache (AD-5, AD-11) |
| Konfiguration | Profile `local`/`nas` + Env; Secrets nur Env/Docker-Secret (AD-14) |
| Logging | stdout, keine Personendaten, Tokens oder Passwörter (AD-19) |
| Auth | Rollen per URL-Bereich und `@PreAuthorize` im Service (AD-7) |
| Externe Dienste | Nur über `Uebersetzer` bzw. `versand`; im Test Dummy bzw. Mailpit (AD-5, AD-12) |

## Stack

| Name | Version |
| --- | --- |
| Java (Eclipse Temurin) | 25 (LTS, 25.0.x) |
| Spring Boot | 4.2.x |
| Spring Framework, Spring Security, Hibernate | gemäss Spring-Boot-4.2.x-BOM |
| Flyway | gemäss BOM (12.x); `spring-boot-starter-flyway`, `flyway-mysql`, `flyway-database-postgresql` |
| Thymeleaf, `thymeleaf-extras-springsecurity6` | gemäss BOM |
| springdoc-openapi | zu Spring Boot 4.2.x kompatible Version |
| Maven | über Wrapper (`mvnw`) |
| JUnit Jupiter | 6 (gemäss BOM) |
| Testcontainers | 2.x (gemäss BOM); Module `testcontainers-mariadb`, `testcontainers-postgresql` |
| ArchUnit | 1.5.x |
| Bootstrap (Gästebereich) | 5.3.x |
| Tabler (Admin-Bereich) | 1.8.x |
| PhotoSwipe | 5.4.x |
| MariaDB | ab 10.11 (Testcontainer `mariadb:10.11`) |
| PostgreSQL | ab 14 |
| DeepL API Free | hinter `Uebersetzer`; nur Admin-Texte ohne Personendaten |
| Mailpit | 1.34.x |
| Build-Stage-Image | `eclipse-temurin:25-jdk-alpine-3.24` |
| Runtime-Image | `alpine:3.24` mit jlink-Runtime |
| Platzhalter | `nginx-unprivileged` alpine-slim (bestehend) |
| acme4j | aktuelle 3.x (ACME-Client für Let's Encrypt, Story 8.4) |

## Structural Seed

### Laufzeit- und Deployment-Topologie

```mermaid
flowchart LR
  I["Internet"] -->|"HTTP :8085 (bis Go-live)"| N["Platzhalter-nginx<br/>read-only, non-root"]
  I -->|"HTTPS :8086"| A["App-Container :8086 -> :8080<br/>/ = Platzhalter, /produktion = App<br/>TLS aus /data/tls, eine Instanz,<br/>non-root, read-only"]
  I -.->|"ACME-Challenge (Weg offen, Story 8.4)"| A
  A -->|"ACME"| LE["Let's Encrypt"]
  A --> DB[("MariaDB 10.11<br/>Container, nicht publiziert")]
  A --> V[("Docker-Volume /data<br/>inkl. tls/")]
  A -->|"SMTP"| M["Infomaniak"]
  A -->|"HTTPS"| D["DeepL API"]
  B["Synology-Sicherung täglich"] -.-> DB
  B -.-> V
```

### Vorschau und Go-live

| Schalter | Vorschau | Go-live |
| --- | --- | --- |
| `/` auf Port 8086 | Platzhalter (aus der App) | Homepage der App |
| Platzhalter-Container / Router 8085 | läuft parallel (alte Adresse) | gestoppt, Freigabe zu |
| HSTS | aus | an |
| Gäste-Adresse | `https://…:8086/produktion` (mit Gate) | `https://…:8086` |
| `server.servlet.context-path` | `/produktion` | `/` |
| Vorschau-Gate (AD-8) | an | aus |
| `/produktion/**` | App unter diesem Präfix | 301 auf denselben Pfad ohne Präfix (AD-9) |
| Code | unverändert | unverändert |

### Build und Auslieferung

```mermaid
flowchart LR
  Dev["Peters PC: Quellcode"] --> MV["./mvnw verify auf dem Host<br/>JUnit, Testcontainers MariaDB + PostgreSQL,<br/>ArchUnit, Coverage-Gate 80 %"]
  MV -->|"nur grün"| BX["docker buildx build<br/>--platform linux/amd64<br/>--output type=docker"]
  BX --> TAR["wedding-version-amd64.tar"]
  TAR -->|"DB-Dump, dann docker load"| NAS["Synology Container Manager"]
  Dev -->|"docker compose up --build, ohne Tests"| L["lokal: App + MariaDB + Mailpit"]
```

### Quellbaum

```text
wedding/
  pom.xml, mvnw              # Maven über Wrapper (AD-17)
  Dockerfile                 # mehrstufig, paketiert nur (AD-16)
  compose.yaml               # lokal: App + MariaDB + Mailpit (AD-18)
  .env.example               # Variablennamen ohne Werte (AD-14)
  build-release              # Build-Skript: mvnw verify, buildx, tar pro Plattform (AD-17)
  src/main/java/             # unter dem Basispaket der App:
    common/                  # i18n, Fehler, Layouts, Security, Vorschau-Gate, Uebersetzer, Rolle, Anlass
    zugang/                  # Konto, Login, Magic Link, Sperre
    gaeste/                  # Haushalte, Import, Einladungsstatus
    rueckmeldung/            # Zu-/Absagen, Anmeldeschluss
    wunschliste/             # Geschenke, Reservationen
    versand/                 # Outbox, Scheduler, SMTP
    fotos/                   # Upload, Metadaten, Auslieferung aus /data
    inhalte/                 # Homepage, Anlass-Seiten, Kurzvorstellung
    dashboard/               # Admin-Übersicht und Kennzahlen
  src/main/resources/
    db/migration/            # Flyway, ein portabler Satz (AD-3)
    messages_*.properties    # de, fr, it, en (AD-11)
    templates/               # Thymeleaf, Layouts admin und gast (AD-21)
    static/                  # Bootstrap, Tabler, PhotoSwipe selbst ausgeliefert, Theme-Datei (NFR-17, AD-21)
  src/test/java/             # JUnit 6, Testcontainers, ArchUnit, Rollenmatrix-Test
```

## Capability → Architecture Map

| Capability / Area | Lives in | Governed by |
| --- | --- | --- |
| F1 Homepage & Login | `inhalte`, `zugang` | AD-7, AD-9, AD-11 |
| F2 Einladung & Konto | `zugang`, `versand` | AD-2, AD-5, AD-7, AD-13 |
| F3 Anlass-Seiten, Galerie | `inhalte`, `fotos` | AD-6, AD-7, AD-11 |
| F4 Rückmeldung | `rueckmeldung`, `versand` | AD-4, AD-5, AD-13 |
| F5 Wunschliste (Gast) | `wunschliste`, `versand` | AD-4, AD-5, AD-20 |
| F6 Gästeverwaltung, Massenversand, Rundmail | `gaeste`, `zugang`, `versand`, `common` (Uebersetzer) | AD-2, AD-5, AD-12, AD-20 |
| F7 Wunschliste (Admin) | `wunschliste`, `common` (Uebersetzer) | AD-4, AD-12 |
| F8 Fotos | `fotos` | AD-6, AD-20 |
| F9 Dashboard | `dashboard` (liest über Services der Bereiche) | AD-2 |
| F10 Vorschau & Go-live | `common` (Vorschau-Gate), Betrieb | AD-8, AD-9, AD-15 |
| NFR-8 Gestaltung | `common` (Layouts), Theme-Datei | AD-21 |
| Betrieb (NFR-9–11, NFR-13, NFR-14, NFR-16) | Dockerfile, Build-Skript, Synology | AD-3, AD-16–AD-19 |

## Deferred

- **Zweiter Faktor (TOTP) für den Administrator** – laut PRD nach v1; wieder aufgreifen, wenn v1 live ist.
- **Mehrere Instanzen / stateless** – erfordert Spring Session JDBC und einen Scheduler-Lock (z.B. ShedLock); erst wenn mehr als eine Instanz nötig wird (AD-10 gilt bis dahin).
- **CI und Container-Registry** – erst wenn der manuelle tar-Weg (AD-17) zu aufwendig wird oder mehrere Personen ausliefern.
- **Domainwechsel auf janaundclaudio.ch mit 301** – bei Wechsel der Domain: neues Zertifikat per ACME (AD-15), Umleitung von janaundclaudio.andreses.ch, Basis-URL (AD-9) anpassen.
- **Aktivitäten-Feed „Letzte Aktivitäten“ (Dashboard)** – ohne FR-Grundlage; erst wenn die UX ihn bestätigt, dann über `ApplicationEvent`s gemäss AD-2.
- **Bildverarbeitung (Verkleinerung, HEIC-Umwandlung, NFR-12)** – Bibliothek und Ablauf in der Story zu F8; Ablage und Auslieferung bleiben gemäss AD-6, Runtime-Pakete gemäss AD-16.
- **Excel/CSV-Import-Bibliothek (FR-26)** – in der Story zu F6 festlegen.
- **Mechanik Testdaten-Reset (FR-49)** – in der Story zu F10 festlegen; muss Datenbesitz (AD-2) respektieren und `/data` mitbereinigen.
- **Monitoring und Alarmierung über den Docker-Healthcheck hinaus** – wenn S5 im Monat vor dem Anmeldeschluss gefährdet erscheint.
- **Datenlöschung nach dem Fest (M6)** – manuell durch Löschen von App, Datenbank und `/data` gemäss PRD; keine Architektur-Unterstützung nötig.

## Offene Fragen

1. **Zustellbarkeit Infomaniak:** Vor M2 einen Testversand machen (Spam-Einstufung, Absenderdomain/SPF/DKIM).
2. **Umzug auf die DS925+:** Ende Dezember 2026; dort MariaDB ab 10.11 bereitstellen (AD-17) vor dem ersten Deployment.
3. **UX-Spines im Entwurf:** Start mit dem GUI gemäss Prototyp V1; die UX wird später nachgeliefert. EXPERIENCE.md und DESIGN.md sind `draft` mit offenen `[ASSUMPTION]`s (u.a. Admin-Sprache nur DE?, Sprachumschalter ändert Profilsprache für Mails?, Fotos/Rundmail/Einstellungen nur spine-beschrieben). Auswirkungen auf AD-11, AD-12 und den Bereichsschnitt nach Bestätigung prüfen.
