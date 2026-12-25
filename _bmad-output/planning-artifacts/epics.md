---
status: final
stepsCompleted: [1, 2, 3, 4]
inputDocuments:
  - _bmad-output/planning-artifacts/prds/prd-wedding-2026-11-29/prd.md
  - _bmad-output/planning-artifacts/prds/prd-wedding-2026-11-29/addendum.md
  - _bmad-output/planning-artifacts/architecture/architecture-wedding-2026-12-06/ARCHITECTURE-SPINE.md
  - _bmad-output/planning-artifacts/ux-designs/ux-wedding-2026-11-29/DESIGN.md
  - _bmad-output/planning-artifacts/ux-designs/ux-wedding-2026-11-29/EXPERIENCE.md
crossCheck:
  - Anforderungen/Anforderungen.md
---

# Hochzeits-App Jana & Claudio – Epic Breakdown

## Overview

Dieses Dokument zerlegt die Anforderungen aus PRD (inkl. Addendum), Architektur-Spine und UX-Spines (DESIGN.md + EXPERIENCE.md, Status Entwurf) in umsetzbare Epics und Stories.

**Konventionen:**
- Die IDs der Anforderungen sind aus den Quelldokumenten übernommen (`FR-n`, `NFR-n`, `AD-n`), damit sie nachverfolgbar bleiben. FR-35 ist im PRD gestrichen.
- UX-Vorgaben mit `[ASSUMPTION]` gelten vorläufig. In den Stories sind sie als **offen** markiert und blockieren die Umsetzung nicht. Peter entscheidet sie später.
- Bei Widersprüchen gilt: PRD > Architektur > UX. Bekannte Widersprüche stehen unter „Abweichungen zwischen den Quellen“.

**Design-Flexibilität (Vorgabe Peter, 2026-12-06):** Wir bauen zuerst die Funktion, das UX und vor allem das visuelle Design werden später fertiggestellt. Für alle Stories gilt deshalb:
- **Funktion und Verhalten sind verbindlich, das Aussehen ist vorläufig.** Die Akzeptanzkriterien prüfen Inhalte, Zustände, Rechte, Abläufe und Texte, nicht Farben, Abstände oder Schriften.
- **Startpunkt fürs Aussehen:** Gäste gemäss Prototyp V1, Admin gemäss Tabler-Standard, beide mit den Tokens aus DESIGN.md als Vorgabewerten.
- **Leitplanken, die von Anfang an gelten:** Damit spätere Designrunden nur Theme-Dateien und Templates ändern, nie die Fachlogik, gilt: Werte nur über Theme-Variablen, keine Hex-Werte oder Inline-Styles im Template, Texte nur über Message-Keys, Fachlogik nur im Service (AD-2, AD-11, AD-21).
- **Offene UX-Punkte** werden mit einer vernünftigen Annahme umgesetzt und in der Story als `(offen)` notiert. Sie blockieren nie.
- **Design-Feinschliff** (Designrunden der Braut, bestätigte UX-Entscheide) kommt später als eigenes Epic oder über `bmad-correct-course`, sobald die Vorgaben feststehen.

## Requirements Inventory

### Functional Requirements

**F1 – Öffentliche Homepage & Login**
- FR-1: Jeder Besucher sieht ohne Login die Homepage mit minimalen Informationen (Jana und Claudio heiraten, Datum), **ohne Ortsangaben**; Orte und Details nur in rollengeschützten Bereichen.
- FR-2: Ein Gast kann sich mit E-Mail-Adresse und Passwort einloggen und wieder ausloggen.
- FR-3: Die gesamte Oberfläche ist in DE, FR, IT und EN verfügbar; Standard Browsersprache, Fallback DE; Sprachumschalter für jeden Besucher, Wahl bleibt für weitere Besuche erhalten.
- FR-4: Nach 3 aufeinanderfolgenden fehlgeschlagenen Logins ist ein neuer Versuch erst nach 5 Minuten möglich; der Gast sieht einen Hinweis.
- FR-5: Nach 5 aufeinanderfolgenden fehlgeschlagenen Logins wird das Konto gesperrt; nur der Administrator kann reaktivieren; Hinweis, sich beim Brautpaar zu melden; erfolgreicher Login setzt den Fehlerzähler zurück.
- FR-6: „Passwort vergessen“ sendet einen neuen Magic Link (Regeln FR-8) an die hinterlegte E-Mail; die Antwort verrät nicht, ob die Adresse existiert.
- FR-7: Ein gesperrtes Konto kann sich weder einloggen noch über einen Magic Link ein Passwort setzen.
- FR-52: Datenschutzhinweis und Impressum sind von jeder Seite aus unauffällig erreichbar (z. B. Fusszeile).

**F2 – Einladung & Konto**
- FR-8: Ein Magic Link ist persönlich, 14 Tage gültig und nur einmal verwendbar; ein neuer Link macht ältere Links desselben Gastes ungültig.
- FR-9: Über einen gültigen Magic Link setzt der Gast sein Passwort (mindestens 10 Zeichen).
- FR-10: Nach dem Setzen des Passworts ist der Gast eingeloggt und landet direkt auf der Gäste-Seite mit seinen berechtigten Bereichen.
- FR-11: Ein verwendeter oder abgelaufener Link führt auf die Fehlerseite „Link nicht mehr gültig“ mit Hinweis, sich beim Brautpaar zu melden, und Link „Zur Homepage“ sowie dem Link „Neuen Link selbst anfordern“ zu „Passwort vergessen“ (ergänzt mit Story 3.5).

**F3 – Anlass-Seiten**
- FR-12: Ein Gast sieht in der Navigation nur die Bereiche, für die er eine Rolle hat (APERO, HOCHZEIT, FERIEN, WUNSCHLISTE); der Administrator sieht alle.
- FR-13: Der direkte Aufruf eines Bereichs ohne passende Rolle wird verweigert (S4).
- FR-14: Jeder Anlass-Bereich zeigt knappe Informationen (Ort, Zeit, wenige Zusatzinfos gemäss Prototyp V1) in allen vier Sprachen; Texte fest in der App hinterlegt.
- FR-15: Jeder Anlass-Bereich hat eine Fotogalerie mit den vom Administrator hochgeladenen Fotos: Übersicht, Vollbild, Blättern (auch Wischen auf dem Handy), „Wow-Effekt“.
- FR-51: Ein eingeloggter Gast mit mindestens einer Rolle sieht eine Kurzvorstellung von Braut und Bräutigam; ohne Login nicht sichtbar.

**F4 – Rückmeldung (Zu- & Absage)**
- FR-16: Ein Gast mit mindestens einer der Rollen APERO, HOCHZEIT oder FERIEN sieht den Rückmeldedialog inkl. Anmeldeschluss.
- FR-17: Der Dialog zeigt nur die Anlässe mit Rolle; pro Anlass Zu- oder Absage; eine Anzahl Personen für den Haushalt (1–10, gilt für alle Anlässe) und eine optionale Bemerkung.
- FR-18: Bis zum Anmeldeschluss kann der Gast seine Rückmeldung beliebig ändern, auch von Zu- auf Absage.
- FR-19: Nach dem Anmeldeschluss ist der Dialog gesperrt; der Gast sieht seine Angaben und den Hinweis, sich direkt beim Brautpaar zu melden.
- FR-20: Bei jeder Rückmeldung und jeder Änderung erhalten Gast und Administrator eine E-Mail mit minimalen Angaben (Anlass, Zu-/Absage, Anzahl Personen).

**F5 – Wunschliste (Gast)**
- FR-21: Ein Gast mit Rolle WUNSCHLISTE sieht die verfügbaren Geschenke mit Icon, Text und verfügbarer Anzahl; vollständig vergebene verschwinden; er sieht nicht, wer was reserviert hat.
- FR-22: Der Gast wählt ein oder mehrere Geschenke aus und kann die Auswahl bis zur Bestätigung ändern; die Wunschliste ist unabhängig vom Anmeldeschluss jederzeit offen.
- FR-23: Mit der Bestätigung werden die Geschenke verbindlich reserviert und die verfügbare Anzahl pro Geschenk um eins reduziert; die Anzahl fällt nie unter null, auch bei gleichzeitigen Bestätigungen (S3).
- FR-24: Nach der Bestätigung erhalten Gast und Administrator eine E-Mail mit minimalen Angaben (welche Geschenke).
- FR-25: Der Gast sieht seine reservierten Geschenke; zurücknehmen kann er sie nicht (Hinweis, sich beim Brautpaar zu melden).

**F6 – Gästeverwaltung (Admin)**
- FR-26: Import aus Excel oder CSV mit festen Spalten Name, Vorname, E-Mail, Rollen (kommagetrennt), Sprache (DE/FR/IT/EN); fehlerhafte Zeilen und Zeilen mit bereits vorhandener E-Mail werden mit Grund gemeldet und nicht übernommen.
- FR-27: Der Administrator kann einzelne Gäste erfassen, bearbeiten und löschen (Name, Vorname, E-Mail, Rollen, Sprache).
- FR-28: Einem Gast können eine oder mehrere Rollen zugewiesen werden (ADMINISTRATOR, APERO, HOCHZEIT, FERIEN, WUNSCHLISTE); kumulierbar; ADMINISTRATOR sieht alles.
- FR-29: Der Administrator kann ein Konto sperren und reaktivieren; Reaktivierung setzt den Fehlerzähler zurück.
- FR-30: Mit einer Aktion löst der Administrator den Versand der Einladungen (Magic Link) an alle noch nicht eingeladenen Gäste aus, jeweils in deren Sprache, in Etappen (NFR-18), mit sichtbarem Fortschritt.
- FR-31: Der Administrator sieht, wer seinen Link noch nicht eingelöst hat (inkl. abgelaufener Links), und kann pro Gast einen neuen Link auslösen.
- FR-32: Der Administrator sieht, wer noch keine Rückmeldung gegeben hat, und kann Reminder senden (einzeln oder allen); keine Obergrenze; Datum des letzten Reminders pro Gast sichtbar.
- FR-33: Rundmail mit frei formuliertem deutschem Text an alle Gäste ausgewählter Rollen; automatische Übersetzung in FR, IT, EN; Admin sieht und korrigiert die Übersetzungen vor dem Versand; jeder Gast erhält seine Sprache; Text wird nicht gespeichert.
- FR-34: Der Administrator setzt den gemeinsamen Anmeldeschluss für alle drei Anlässe und kann ihn ändern.
- ~~FR-35~~: entfällt (Datenlöschung manuell durch Löschen von App und DB).

**F7 – Wunschliste (Admin)**
- FR-36: Der Administrator kann beliebig viele Geschenke erfassen, bearbeiten und löschen und die Anzahl festlegen; Text auf Deutsch, automatische Übersetzung in FR, IT, EN; Übersetzungen vor dem Speichern sichtbar und korrigierbar.
- FR-37: Unterstützung beim Erfassen über feste deutsche Textbausteine pro Geschenk-Kategorie; Text frei anpassbar, danach Übersetzung gemäss FR-36. _(Liste der Bausteine liefert Peter.)_
- FR-38: Jedem neuen Geschenk wird anhand mehrsprachiger Stichwortlisten automatisch ein Icon aus einer festen Auswahl zugeordnet, sonst ein Fallback-Icon; manuell änderbar; ohne KI.
- FR-39: Der Administrator sieht die ganze Wunschliste mit offenen und reservierten Geschenken.
- FR-40: Der Administrator sieht die reservierten Geschenke pro Gast.
- FR-41: Der Administrator kann eine Reservation aufheben; die verfügbare Anzahl erhöht sich und das Geschenk erscheint wieder bei den Gästen.

**F8 – Fotos (Admin)**
- FR-42: Der Administrator kann pro Bereich (APERO, HOCHZEIT, FERIEN) mehrere Fotos auf einmal hochladen und einzelne löschen; JPG, PNG, HEIC; max. 20 MB pro Foto.

**F9 – Dashboard (Admin)**
- FR-43: Der Administrator sieht alle Rückmeldungen (Zu- und Absagen), sortierbar nach Name, Vorname und Anlass, inkl. Anzahl Personen und Bemerkung.
- FR-44: Das Dashboard zeigt Kennzahlen: Zusagen mit Personenzahl, Absagen und offene Rückmeldungen pro Anlass, reservierte Geschenke, nicht eingelöste Links.

**F10 – Vorschau & Go-live**
- FR-45: Bis zum Go-live sehen Besucher unter `/` immer die bestehende Platzhalterseite (`platzhalter/`), unter derselben Adresse wie die App; die App liegt in einem eigenen Bereich darunter (z. B. `/produktion`).
- FR-46: Die App ist bis zum Go-live in einem eigenen Bereich erreichbar, geschützt durch einen gemeinsamen Vorschau-Login; Zugang per Cookie 30 Tage gemerkt.
- FR-47: Nach dem Vorschau-Login funktioniert die App vollständig, inkl. persönlicher Logins und Rollen.
- FR-48: Go-live per Umkonfiguration ohne Code-Änderung: Vorschau-Login entfällt, unter `/` erscheint die Homepage der App statt der Platzhalterseite.
- FR-49: Vor dem Go-live können alle Testdaten (Gäste, Rückmeldungen, Reservationen, Fotos, Geschenke) zurückgesetzt werden; das Administratorkonto bleibt.
- FR-50: Das erste Administratorkonto wird direkt angelegt, ohne Magic Link; Zugangsdaten ausschliesslich aus der Laufzeitkonfiguration (Env/Secret).

### NonFunctional Requirements

**Sicherheit & Datenschutz**
- NFR-1: Zugriff ausschliesslich über TLS mit automatisch erneuertem Zertifikat.
- NFR-2: Passwörter nur als sicherer Hash; Secrets (DB, SMTP, Übersetzungs-API, Admin-Zugang) weder im Code noch im Image, nur zur Laufzeit aus Env/Secrets.
- NFR-3: Rollenprüfung serverseitig für jede Seite und jeden API-Aufruf (S4).
- NFR-4: E-Mails enthalten nur die minimal nötigen Informationen.
- NFR-5: Personendaten nur für die Hochzeit, spätestens 6 Monate nach dem Fest gelöscht; Texte an die Übersetzungs-API ohne Personendaten.
- NFR-16: Mindestens das Sicherheitsniveau des Platzhalters (`X-Content-Type-Options`, `Referrer-Policy`, keine Server-Version, Container non-root und möglichst read-only), zusätzlich Content-Security-Policy und ab dem Go-live HSTS (vorher nicht, weil der Platzhalter auf demselben Host per HTTP läuft).
- NFR-17: Keine Laufzeit-Abhängigkeit der Darstellung von Drittanbietern (Schriften, Skripte, Styles selbst ausgeliefert); externe Dienste (E-Mail, Übersetzung) nur mit kostenlosen Konten. _(E-Mail: Infomaniak ist ein bestehendes bezahltes Abo von Peter, Entscheid 2026-12-06.)_

**Benutzbarkeit**
- NFR-6: Responsiv; Gästebereich mobile-first und auf Smartphone, Tablet, PC voll nutzbar; Admin für PC mit grossem Fenster optimiert und auf dem Handy bedienbar; aktuelle Chrome, Safari, Firefox, Edge.
- NFR-7: Alle Gäste-Oberflächen und E-Mails in DE, FR, IT, EN (Ausnahme: Platzhalter nur DE bis Go-live).
- NFR-15: Tonalität: Brautpaar spricht als „wir“, duzt die Gäste („ihr“); Schweizer Schreibweise (ss statt ß).

**Änderbarkeit**
- NFR-8: Grafische Gestaltung (Farben, Schriften, Bilder, Layout) anpassbar ohne Änderung der Fachlogik.

**Betrieb & Zuverlässigkeit**
- NFR-9: Läuft mit MariaDB ab 10.11 und ohne Code-Änderung mit PostgreSQL.
- NFR-10: Auslieferung als Docker-Image; pro Release ein neues Image bauen und exportieren.
- NFR-11: Im Monat vor dem Anmeldeschluss weniger als 3 Ausfälle (S5); DB täglich gesichert (Synology).
- NFR-12: Seiten laden auf dem Handy über Mobilfunk in unter 3 Sekunden; Fotos für die Anzeige verkleinert.
- NFR-14: Übliche Anwendungslogs zur Fehleranalyse; keine Passwörter oder Magic-Link-Tokens im Log.
- NFR-18: Massenmails (Einladungen, Reminder, Rundmail) über Infomaniak-SMTP, einzeln pro Empfänger, gedrosselt in Etappen von 50 mit Pause; Tageskontingent 500 eingehalten, danach Fortsetzung am nächsten Tag; Etappengrösse, Pause, Kontingent konfigurierbar; fehlgeschlagene Mails dem Admin angezeigt. Risiko Zustellbarkeit (SPF/DKIM) vor M2 per Testversand prüfen.

**Qualität**
- NFR-13: Testabdeckung über 80 %; sauberer, dokumentierter Code.

### Additional Requirements

Aus dem Architektur-Spine (AD-1 bis AD-21). **Kein Starter-Template:** Das Projekt wird greenfield aufgesetzt (Spring Boot 4.2.x, Java 25, Maven Wrapper). Das Projektgerüst inkl. Build-, Test- und Image-Kette bildet deshalb **Epic 1, Story 1**.

**Projektgerüst & Struktur**
- AR-1 (AD-1): Modularer Monolith, Package-by-Feature. Top-Level-Pakete `zugang`, `gaeste`, `rueckmeldung`, `wunschliste`, `versand`, `fotos`, `inhalte`, `dashboard` mit Unterpaketen `web`, `service`, `repository`; Querschnitt in `common` (importiert keinen Fachbereich).
- AR-2 (AD-2): Jede Tabelle gehört genau einem Bereich; Fremdzugriff nur über dessen Service, Referenzen nur per ID, Austausch nur über DTOs, Rückmeldungen gegen die Abhängigkeitsrichtung per `ApplicationEvent`; keine Fachlogik in Controllern/Templates. **ArchUnit-Test** (Schichten, Fremdzugriffe, Zyklenfreiheit) bricht den Build. Datenbesitz: Konto → `zugang` (Admin-Konto ohne Haushalt); Haushalt mit `konto_id` → `gaeste` (`gaeste` → `zugang`, nie umgekehrt); Outbox → `versand`; Geschenk inkl. `verfuegbar` → `wunschliste`; Foto-Metadaten → `fotos`.
- AR-3: Gemeinsame Enums `Rolle` und `Anlass` liegen in `common`.
- AR-4 (Stack): Java 25 (Temurin), Spring Boot 4.2.x, Spring Security/Hibernate/Flyway 12.x/Thymeleaf/JUnit 6/Testcontainers 2.x gemäss BOM, ArchUnit 1.5.x, springdoc-openapi, Bootstrap 5.3.x (Gäste), Tabler 1.8.x (Admin), PhotoSwipe 5.4.x, Mailpit 1.34.x.

**Datenbank**
- AR-5 (AD-3): Schema nur über Flyway-Migrationen in **einem** portablen SQL-Satz (`db/migration`); Datenzugriff nur über JPA, kein DB-spezifisches SQL; MariaDB ≥ 10.11 und PostgreSQL ≥ 14. Jeder Build führt Integrationstests mit Testcontainers gegen `mariadb:10.11` **und** PostgreSQL aus.
- AR-6 (AD-4): Veränderbare Entities mit `@Version`; `Geschenk.verfuegbar` ist der einzige Bestandszähler mit DB-`CHECK (verfuegbar >= 0)`; Versionskonflikt → fachliche Meldung, alles-oder-nichts. **Paralleltest** gegen beide DBs belegt, dass der Zähler nie unter null fällt.
- AR-7 (AD-13): Zeitpunkte in UTC speichern; Anzeige und Fristen (Anmeldeschluss, Countdown, Link-Gültigkeit) in `Europe/Zurich`.

**Mailversand (Outbox)**
- AR-8 (AD-5): Jede Mail ist ein Auftrag in der Outbox von `versand`; nur `versand` spricht SMTP (Infomaniak), eine Mail pro Empfänger. Auftrag mit `typ`, `lauf_id`, `prioritaet` (`EINZEL` vor `MASSE`); höchstens ein Massenlauf gleichzeitig.
- AR-9 (AD-5): Scheduler versendet in Etappen (Standard 50) mit Pause, zählt pro Kalendertag (Europe/Zurich), pausiert beim Tageskontingent (500) bis zum nächsten Tag, setzt nach Neustart fort; alle drei Werte konfigurierbar.
- AR-10 (AD-5): Magic-Link-Aufträge speichern nur Typ + `konto_id`; das Token erzeugt `zugang` erst beim Versand über den Port `LinkErzeuger` (Port in `versand`, Implementierung in `zugang`).
- AR-11 (AD-5): Rundmail: Outbox hält nur die fertige Mail pro Empfänger bis zum Versand; nach dem Versand wird jeder Mailinhalt geleert.
- AR-12 (AD-5): Zustände `offen → in_versand → gesendet | fehlgeschlagen`, `offen → abgebrochen`, `fehlgeschlagen → offen` (Admin sendet erneut). `in_versand` wird beim Neustart `fehlgeschlagen` (kein Doppelversand); kein automatischer Retry; Abbrechen pro Lauf; Fortschritt und Fehlerliste aus der Outbox.
- AR-13 (AD-5): „Passwort vergessen“ gedrosselt: höchstens eine Link-Mail pro Konto und Zeitfenster.

**Fotos**
- AR-14 (AD-6): Fotos im Docker-Volume `/data`, DB nur Metadaten; UUID-Dateinamen; Auslieferung nur über den `fotos`-Controller mit Rollenprüfung und `Cache-Control: private`, kein Resource-Handler auf `/data`; ein Request pro Datei; 20-MB-Limit durchgängig (Spring Multipart, Tomcat-Connector; kein Proxy davor); temporäre Uploads in `/data/tmp`.
- AR-15 (Deferred → Story F8): Bildverarbeitung (Verkleinerung Kachel + Vollbild, HEIC-Umwandlung, Breite/Höhe für PhotoSwipe) – Bibliothek wird in der Foto-Story gewählt; Runtime braucht dann `fontconfig` + `ttf-dejavu`.

**Zugang & Sicherheit**
- AR-16 (AD-7): Spring Security Form-Login; `DelegatingPasswordEncoder` (Argon2/BCrypt); CSRF überall aktiv; Magic-Link-Tokens nur als Hash; Fehlversuche und Sperre pro Konto in der DB.
- AR-17 (AD-7): URL-Schema `/admin/**` nur ADMINISTRATOR, `/gast/**` mit Sektionen über zentralen Berechtigungs-Service, `/api/**` je Bereich; `RoleHierarchy` ADMINISTRATOR über allen Rollen; Services zusätzlich mit `@PreAuthorize`; **Rollenmatrix-Test** prüft jede Route.
- AR-18 (AD-7): Sperre oder Rollenänderung invalidiert bestehende Sessions des Kontos.
- AR-19 (AD-8): Vorschau-Gate als Servlet-Filter vor Spring Security; Passwort aus Env/Secret; HMAC-signiertes Cookie (`HttpOnly`, `Secure`, `SameSite`, `Path` = Kontextpfad, 30 Tage) mit eigenem HMAC-Secret; CSRF-Token im Formular; Fehlversuche gedrosselt; ausgenommen `/actuator/health` und statische Assets; per Env abschaltbar.
- AR-20 (AD-9): `server.servlet.context-path` aus Env (`/produktion` vor, `/` nach Go-live); alle Links via `@{...}`; Redirects/Cookies kontextrelativ; Mail-Links aus konfigurierter Basis-URL; `server.forward-headers-strategy=framework`; nach Go-live 301 von `/produktion/**` auf denselben Pfad ohne Präfix.
- AR-21 (AD-10): Genau eine App-Instanz, Sessions im Arbeitsspeicher; kein Code setzt eine zweite Instanz voraus.
- AR-22 (AD-14): Spring-Profile `local` und `nas` plus Env; Secrets nur als Env/Docker-Secret (DB, SMTP, DeepL, Vorschau-Passwort, HMAC-Schlüssel, erstes Admin-Konto); Admin-Konto beim Start idempotent aus Env; im Repo nur `.env.example`.

**i18n & Übersetzung**
- AR-23 (AD-11): UI- und Anlasstexte in `messages_de/fr/it/en.properties`; Anzeigesprache aus Cookie bzw. Profil; Mails immer in der Profilsprache des Empfängers; kein Text in Template oder Code.
- AR-24 (AD-12): Schnittstelle `Uebersetzer` in `common`, DeepL-Free-Adapter austauschbar, im Test Dummy; Admin sieht und bearbeitet alle vier Fassungen vor Speichern/Versand; gespeicherte Inhalte halten alle vier Fassungen; bei DeepL-Ausfall Felder leer und Handeingabe; gespeichert nur mit allen vier Sprachen.

**Theming & API**
- AR-25 (AD-21): Zwei Layouts in `common` (Admin = Tabler, Gast); Gästedesign nur über CSS Custom Properties in einer Theme-Datei; keine Hex-Werte, keine Inline-Styles in Templates.
- AR-26 (AD-20): JSON-Endpunkte nur für eigene Seiten unter `/api/**` im jeweiligen Bereich, gleiche Services wie Thymeleaf-Controller; Auth über Session + CSRF; OpenAPI via springdoc, Swagger UI nur für ADMINISTRATOR bzw. Profil `local`.

**Build, Image, Betrieb**
- AR-27 (AD-16): Mehrstufiges Dockerfile ohne Tests; Build-Stage `eclipse-temurin:25-jdk-alpine-3.24` erzeugt jlink-Runtime (Module per `jdeps`, JEP 493); Runtime-Stage `alpine:3.24`; gleiche Alpine-Minor, kein `latest`; non-root, read-only Root-FS, nur `/tmp` als tmpfs; plattformneutral.
- AR-28 (AD-17): Build-Skript `build-release`: zuerst `./mvnw verify` (JUnit, Testcontainers beide DBs, ArchUnit, Coverage-Gate 80 %), nur bei Erfolg `docker buildx build --platform linux/amd64 … --output type=docker,dest=wedding-<version>-amd64.tar`; `linux/arm64` per Parameter; Import per `docker load`; Image-Tag = App-Version; Ziel DS925+; Memory-Limit 768 MB, `-XX:MaxRAMPercentage=75`.
- AR-29 (AD-18): `docker compose up --build` startet App (gleiches Dockerfile), lokale MariaDB und Mailpit, ohne Tests.
- AR-30 (AD-19): Logs nur nach stdout, keine E-Mail-Adressen/Tokens/Passwörter; Docker-Log-Rotation; `/actuator/health` auf separatem, nicht publiziertem Management-Port; Docker-Healthcheck, `restart: unless-stopped`.
- AR-31 (AD-19): Header: CSP strikt `'self'` (kein Inline-Script, keine Inline-Handler, Daten an Skripte über `data-*`), `X-Content-Type-Options`, `Referrer-Policy`, keine Server-Version; HSTS setzt die App, aber erst ab Go-live (per Env), solange der Platzhalter auf demselben Host per HTTP läuft, ist es aus. Caching: dynamische Seiten `no-store`, statische Assets mit Hash im Dateinamen und langem Cache.
- AR-32 (AD-19): Backup täglich MariaDB + `/data` (Synology); Release-Ablauf: DB-Dump vor `docker load`; Rollback = vorheriges Image + Restore (Flyway nur vorwärts). → Betriebsdokumentation.
- AR-33 (AD-15): TLS terminiert in der App (Spring-Boot-SSL-Bundle aus PEM in `/data/tls/`, Neuladen ohne Neustart); Let's Encrypt holt und erneuert die App selbst per ACME (Story 8.4, Challenge-Weg dort entschieden, da Router-Port 80 heute auf einen Apache zeigt; bis dahin Zertifikat von Hand). Kein Reverse-Proxy und kein nginx vor der App, `forward-headers-strategy` im Profil `nas` = `none`. Ports: App `8086` → intern `8080` (HTTPS, öffentlich), ACME-Port (HTTP, nur Challenge, nur bei HTTP-01), alter Platzhalter-Container `8085` läuft parallel bis Go-live; MariaDB nie publiziert. Bis Go-live liefert die App unter `/` den Platzhalter aus `platzhalter/` (statischer Tomcat-Bereich, eigene Header ohne CSP). Go-live = Kontextpfad `/` (Platzhalter in der App entfällt), Gate aus, HSTS an, Platzhalter-Container stoppen und Router-Freigabe 8085 schliessen; Gäste-Adresse `https://janaundclaudio.andreses.ch:8086`.
- AR-34 (Addendum): Echte 404-Seite in der App (der Platzhalter leitet heute alles auf `index.html` um).

**Deferred aus der Architektur, in Stories zu klären**
- AR-35: Excel/CSV-Import-Bibliothek → Import-Story (F6).
- AR-36: Mechanik Testdaten-Reset → Reset-Story (F10); respektiert Datenbesitz (AD-2) und bereinigt `/data`.

### UX Design Requirements

Quelle: DESIGN.md (visuell) + EXPERIENCE.md (Verhalten), beide **Entwurf**. `(offen)` = basiert auf einer `[ASSUMPTION]`.

**Design-Tokens & Theming**
- UX-DR1: Gäste-Theme-Datei mit allen `guest-*`-Tokens aus DESIGN.md als CSS Custom Properties (Farben, Typografie, Radien, Abstände, Schatten); Templates nutzen nur diese Variablen. (offen: Dateiname/Umsetzung)
- UX-DR2: Admin-Theme auf Tabler-Basis mit eingefrorenen `admin-*`-Tokens (Akzent `#c48a5a` nur dekorativ, Primär `#8c5730`, abgedunkelte Statusfarben ok/wait/info); Systemschrift, kein Inter. (offen: Abdunkelung)
- UX-DR3: Gästeschriften Alice, Zilla Slab 700, Pinyon Script selbst gehostet als woff2; Mindestgrösse Gästetext 16 px, Labels ≥ 0.78 rem. (offen)
- UX-DR4: Bildbehandlung Sepia `sepia(.06–.12) saturate(.92)` für Hero/Porträts/Anlassbilder, nicht in der Vollbildansicht; kein Dark Mode. (offen)

**Layouts & Navigation**
- UX-DR5: Admin-Layout: vertikale Sidebar 232 px (Übersicht · Gäste · Rückmeldungen · Wunschliste · Fotos · Rundmail · Einstellungen · Gästeansicht · Abmelden) mit Zählern bei Gäste und Wunschliste; unter `lg` Top-Navigation mit Hamburger; Inhalt max. 1200 px; optimiert ab 1280 px.
- UX-DR6: Admin landet nach Login auf der Übersicht; Link „Gästeansicht“ in der Sidebar, Link „Admin“ in der Gäste-Navigation. (offen)
- UX-DR7: Gäste-Seite als One-Pager mit fixer `guest-navbar` (transparent über Hero, ab 200 px fest, ab 300 px beim Runterscrollen ausblenden), Scrollspy, Sprachumschalter und Abmelden; Server rendert nur Sektionen mit Rolle; eigene URL pro Bereich springt zum Anker, ohne Rolle 403. (offen: eigene URLs)
- UX-DR8: Gäste-Sektionen in Reihenfolge Hero + Countdown · Brautpaar · Apéro · Hochzeit · Ferien · Rückmeldung · Wunschliste · Footer; Hero mit persönlichem Gruss (Haushaltsname, offen), Anmeldeschluss gut sichtbar; ruhendes Hero-Bild statt Slider (offen).
- UX-DR9: Responsive Raster gemäss EXPERIENCE › Responsive: Gäste-Galerie 2/3/4 Spalten, Anlass-Sektionen ab `lg` zweispaltig im Zickzack, Wunschliste `minmax(230px, 1fr)`; Admin-Tabellen auf dem Handy horizontal scrollbar mit fixierter Namensspalte, **keine Kartenansicht**; Seitenpanel unter 1280 px als Offcanvas.

**Gäste-Komponenten**
- UX-DR10: `guest-login-card` (Papier-Karte auf abgedunkeltem Foto, Sprachumschalter oben, Felder, Primär-Button, Link „Passwort vergessen?“) für Login, Passwort setzen, Passwort vergessen, Vorschau-Login; Passwortfeld mit „Anzeigen“ (offen); Fehler am Feld mit Fokus.
- UX-DR11: `guest-error-page` (ein Satz, eine Aktion, Sprachumschalter) für Link ungültig, 403, 404 und 500.
- UX-DR12: `guest-countdown-band` (Tage/Std/Min/Sek, mobil 2×2), sekündlich, bei `prefers-reduced-motion` minütlich; Zustände vor/am/nach dem Fest. (offen: Zielzeit 00:00 vs. 14:00)
- UX-DR13: `guest-portrait` (zwei Porträts mit Script-„&“, Akzentring, max. 360 px) für die Kurzvorstellung.
- UX-DR14: `guest-section-title` (Script-Eyebrow + h2 + 64×2-px-Akzentstrich) und `guest-info-card` (Passepartout, Datum, Ort, Adresse, Programm-Liste, Aktionen „Karte öffnen“ → externer Kartendienst neuer Tab (offen), „Jetzt antworten“ → scrollt zur Rückmeldung); `guest-facts-list` für Ferien.
- UX-DR15: `guest-gallery-tile` (1:1, lazy, unscharfer Platzhalter, erste Kachel ab `md` 2×2 (offen)) + `guest-lightbox` mit **PhotoSwipe v5** (Zoom aus der Kachel, Wischen nur innerhalb des Anlasses, Pinch-Zoom, Drag-to-close, Zähler, kein Download/Teilen (offen)); PhotoSwipe-Kern erst beim ersten Tippen nachladen; Galerie ohne Fotos ausgeblendet (offen).
- UX-DR16: `guest-rsvp-card` mit Statusbalken pro Anlass (grau/grün/rot), `guest-choice-pill` „Ja, gerne“ / „Leider nicht“, eine Personenzahl 1–10 (ausgeblendet wenn alles abgesagt), Bemerkung max. 500 Zeichen mit Hinweis; Zustände „Noch keine Antwort“ / gespeichert („Antwort ändern“) / nach Anmeldeschluss read-only; Teil-Antworten erlaubt (offen).
- UX-DR17: `guest-wish-card` (Icon-Kreis 54 px, Titel, Text, „noch n verfügbar“, Auswahl per Tippen mit Häkchen, eigene Reservation mit grünem Rahmen „✓ Von euch reserviert“, kein Preis (offen)) + `guest-selection-bar` (haftet unten ab 1 Auswahl, „Verbindlich reservieren“ → Bestätigungsdialog mit Liste und Satz zur Unwiderruflichkeit); Bereich „Eure Reservationen“; Leerzustand „Alle Wünsche sind vergeben …“; Konflikt „inzwischen vergeben“ → nichts reserviert, Auswahl ohne dieses Geschenk bleibt (offen: alles-oder-nichts).
- UX-DR18: `guest-lang-switch` (Pillen DE · FR · IT · EN, `aria-pressed`) auf allen Seiten inkl. Login und Fehlerseiten; ungespeicherte Formulareingaben bleiben beim Wechsel erhalten (offen: Mechanik).
- UX-DR19: `guest-alert` (Papier, gestrichelter Akzentrahmen; Erfolg grün, Fehler rot), nie automatisch ausgeblendet; `guest-form-field` (Label Versalien, Feld ≥ 16 px, Fehler in `guest-no`); `guest-footer` mit Abmelden, Datenschutz, Impressum.

**Admin-Komponenten**
- UX-DR20: `admin-table` (serverseitige Sortierung per Spaltenkopf-Link mit ▲/▼, Kopf bleibt stehen, keine Pagination ≤ 200 Zeilen (offen), leere Werte „–“, `th scope` + `aria-sort`) und `admin-filter-tabs` (Filter per URL-Parameter, Zähler pro Tab unabhängig von der Suche).
- UX-DR21: `admin-status-chip` mit festen Wörtern: Einladung „Nicht eingeladen“ · „Link offen · n T.“ · „Link abgelaufen“ · „Passwort gesetzt“ · „Gesperrt“; Rückmeldung „Zusage“ · „Absage“ · „offen“; Wunsch „offen“ · „teilweise“ · „vergeben“; Übersetzung „auto“ · „bearbeitet“; nie nur Farbe.
- UX-DR22: `admin-role-badge` (22-px-Kürzel A/H/F/W/AD mit `aria-label`); im Panel Checkboxen mit vollem Namen; ADMINISTRATOR nur mit Rückfrage (offen).
- UX-DR23: `admin-row-menu` (⋯: Bearbeiten · Neuen Link senden · Sperren/Reaktivieren · Löschen; destruktive Einträge unten, rot) und `admin-confirm-modal` (Titel als Frage, nennt Objekt und Folgen, Fokus auf „Abbrechen“ bei destruktiven Aktionen).
- UX-DR24: `admin-side-panel` (rechts 420 px neben der Liste, darunter Offcanvas; ✕/Esc/Abbrechen mit Rückfrage bei ungespeicherten Änderungen; nach Speichern Zeile kurz hervorheben) für Geschenk und Gast (Gast-Panel offen).
- UX-DR25: `admin-stepper` (3 Schritte, Zurück bis vor „Übernehmen“, nichts gespeichert vor Schritt 3), `admin-dropzone` (Klick + Drag & Drop, falsche Typen sofort abgewiesen), `admin-summary-tiles`.
- UX-DR26: Versand-Komponenten: `admin-mail-preview` (Sprach-Pillen mit Empfängerzahl, Beispielname erster Empfänger (offen), Link inaktiv), `admin-progress` + `admin-batch-cell` (Aktualisierung ca. alle 5 s ohne Neuladen (offen), „Etappe x von y“, „n von m gesendet“, „nächste Etappe in m:ss“), `admin-error-list` (Name, E-Mail, Grund; „E-Mail korrigieren“, „Erneut senden“).
- UX-DR27: `admin-kpi-card` (Hauptzahl Personen, gestapelter Balken in Haushalten Zusage/Absage/offen mit Legende; ganze Kachel verlinkt auf Rückmeldungen mit Anlass (offen)), `admin-todo-list` (nur Einträge > 0, Direktaktion öffnet immer zuerst eine Vorschau), `admin-activity-list` (letzte 10 Ereignisse, offen – ohne FR-Grundlage, in Architektur deferred).
- UX-DR28: `admin-icon-picker` (Vorschlag aus Stichwortliste vorausgewählt mit Hinweis „Vorgeschlagen wegen Stichwort ‚…‘“, Fallback „gift“; feste Inline-SVG-Auswahl aus V1), `admin-choice-pills` (Kategorie fügt Textbaustein ein, überschreibt nur leere/unveränderte Felder (offen)), `admin-translation-row` (Button „Übersetzen“, Chip „auto“ → „bearbeitet“, Hinweis „Deutscher Text geändert – neu übersetzen?“ (offen)).
- UX-DR29: `admin-alert` (Flash-Meldung oben auf der Zielseite, schliessbar, Erfolg schliesst nicht selbst) und `admin-empty-state` (ein Satz + eine Aktion) mit den Texten aus EXPERIENCE › State Patterns › Admin.

**Admin-Abläufe (Flächen)**
- UX-DR30: Gäste-Liste (Variante B): Filter-Tabs Alle · Nicht eingeladen (offen) · Link offen · Gesperrt; Suche; Spalten Haushalt · E-Mail · Sprache · Rollen · Einladung · Rückmeldung „x/y beantwortet“ (Klick → Rückmeldungen gefiltert, offen) · ⋯; Kopf-Aktionen Importieren · + Gast · Einladungen senden (primär).
- UX-DR31: Import in 3 Schritten (Datei → Vorschau mit Zusammenfassung, Fehlerzeilen rot mit Grund-Chip, Filter „nur Fehler“ → Übernehmen); Fehlertexte gemäss State Patterns; „Vorlage herunterladen“ (offen, ohne FR).
- UX-DR32: Massenversand-Ablauf (Einladungen, Neue Links, Reminder, Rundmail): Vorschau mit Empfänger/Etappen/Dauer und Mailvorschau pro Sprache, „Testmail an mich“, Primär-Button nennt Zahl + Bestätigungsdialog, Fortschrittsansicht (Seite darf geschlossen werden, Banner auf Übersicht), Fehlerliste, **nur Abbrechen (kein Pausieren)**, danach „An die offenen n Empfänger senden“; Einzelversand ohne Etappen mit Alert.
- UX-DR33: Rückmeldungen-Liste: Anlass-Tabs Alle · Apéro · Hochzeit · Ferien, Status-Filter Alle · Zusage · Absage · Keine Rückmeldung; Spalten Name · Vorname · Anlass · Status · Pers. · Bemerkung · Datum · Letzter Reminder (offen); „Reminder an alle ohne Rückmeldung“ + pro Zeile „Reminder senden“.
- UX-DR34: Wunschliste-Admin: Umschalter Geschenke / Pro Gast; Liste mit Icon, Titel, Text, „Reserviert x / y“, Status; Seitenpanel Erfassen/Bearbeiten; Reservation aufheben mit Dialog; Validierung „Anzahl mindestens reserviert“ (offen); Titel + Beschreibung statt nur Text (offen).
- UX-DR35: Fotos-Admin (offen, nur spine-beschrieben): Tabs pro Anlass mit Zähler, Dropzone mit Mehrfachauswahl, Fortschritt pro Datei, abgelehnte Dateien mit Grund, Raster der Vorschaubilder mit Löschen (Dialog); keine Sortierung/Bildtexte.
- UX-DR36: Rundmail (offen): Rollen-Pillen mit Live-Zähler Haushalte, Betreff + Text DE, Datenschutzhinweis, „Übersetzen“ → Übersetzungszeilen für Betreff und Text, Vorschau pro Sprache, Testmail, Versand; Hinweis „Text wird nicht gespeichert“; Rückfrage beim Verlassen mit Text.
- UX-DR37: Einstellungen (offen): Karte Anmeldeschluss (Datum, „noch n Tage“, Bestätigung bei Datum in der Vergangenheit); Karte Testdaten zurücksetzen (nur im Vorschau-Modus, listet Folgen, Bestätigung durch Eintippen „ZURÜCKSETZEN“); Karte Status (read-only: Vorschau/Go-live, Versand-Konto erreichbar); kein Go-live-Schalter.

**Zustände, Interaktion, Barrierefreiheit, i18n**
- UX-DR38: Interaktionsprinzipien: alles als Link oder Formular-Post mit Post/Redirect/Get + Flash-Meldung (kein Doppel bei Zurück/Neuladen); Buttons nach Absenden gesperrt mit Spinner (offen); Vorschau vor Wirkung; Bestätigen statt Rückgängig; JavaScript nur für Galerie, Countdown, Fortschritt, Seitenpanel, Dialoge; Formularfehler mit erhaltenen Eingaben, Zusammenfassung oben + Fehler am Feld; Sitzung abgelaufen → Login mit Hinweis und Rücksprung (offen).
- UX-DR39: Barrierefreiheit **WCAG 2.2 AA** (offen als Messlatte): Kontrast ≥ 4.5:1 bzw. 3:1, Zoom 200 %, `lang` pro Sprache (`de-CH`, `fr-CH`, `it-CH`, `en`), sichtbarer Fokusring, Status nie nur über Farbe, Labels + `aria-describedby`, Dialoge/PhotoSwipe mit Fokusfalle, `aria-live` für Fortschritt und Erfolgsmeldungen, `prefers-reduced-motion` respektiert, Tippziele ≥ 44 px.
- UX-DR40: Texte & Ton: Gäste „wir“/„ihr“ durchgehend (offen: auch Einzelpersonen), FR „vous“, IT „voi“; Admin Deutsch, Peter wird geduzt (offen: Admin nur DE); Do/Don't-Formulierungen aus EXPERIENCE › Voice and Tone; Datums-/Zahlenformate pro Locale, 24 h; FR/IT-Längen (Buttons umbrechen, `hyphens: auto`).
- UX-DR41: Sieben E-Mail-Vorlagen (Einladung, Neuer Link, Passwort vergessen, Reminder ohne Magic Link (offen), Rückmeldung bestätigt, Reservation bestätigt, Rundmail): Absender „Jana & Claudio“, schlichtes HTML auf Gästepapier mit Text-Alternative, ohne externe Bilder (offen), keine Orte/Passwörter, in Profilsprache; Admin-Benachrichtigungen einzeln sofort (offen).
- UX-DR42: Sprachumschalter ändert nur die Anzeige, nicht die Profilsprache für Mails. (offen)

### Abweichungen zwischen den Quellen

- **Etappengrösse Massenversand:** EXPERIENCE.md nennt 10er-Etappen, ca. 1 Minute Pause und GMX. Massgeblich sind PRD NFR-18 und AD-5 (Infomaniak, 50er-Etappen, 500 pro Tag, konfigurierbar). Die Vorschau zeigt die konfigurierten Werte.
- **Aktivitäten-Feed** (UX-DR27): Dafür gibt es keine FR-Grundlage, die Architektur hat ihn deferred. Er wird nicht als Pflicht-Story geplant.
- **Admin-Sprache:** FR-3 sagt „gesamte Oberfläche“, die UX nimmt für den Admin nur DE an. Bis zur Entscheidung gilt: Admin-Texte laufen trotzdem über Message-Keys (AD-11), es wird aber nur DE gepflegt.

### Ausblick (nicht im Umfang, keine Stories)

- **Geschützter Gästebereich mit SUPERADMIN (Peter, 2026-12-06):** Möglicherweise kommt später ein Bereich dazu, den die Gäste sehen, der Administrator und das Brautpaar aber nicht. Dafür braucht es eine Rolle SUPERADMIN mit mehr Rechten als ADMINISTRATOR. Bis dahin gilt für die Umsetzung von Rollen und Berechtigungen: `Rolle` als erweiterbares Enum, Sektionen nur über den zentralen Berechtigungs-Service, keine fest verdrahtete Annahme „ADMINISTRATOR sieht alles“ ausserhalb der `RoleHierarchy`. Wenn die Anforderung konkret wird, läuft sie über `bmad-correct-course` (PRD → Architektur → Stories).
- **TOTP für den Administrator:** laut PRD nach v1.

### FR Coverage Map

| FR | Epic | Kurz |
|---|---|---|
| FR-1 | Epic 4 | Öffentliche Homepage ohne Ort |
| FR-2 | Epic 1 | Login/Logout mit E-Mail + Passwort |
| FR-3 | Epic 1 | Vier Sprachen, Browsersprache, Umschalter mit Cookie |
| FR-4 | Epic 3 | 3 Fehlversuche → 5 Min. warten |
| FR-5 | Epic 3 | 5 Fehlversuche → Sperre |
| FR-6 | Epic 3 | Passwort vergessen, neutrale Antwort |
| FR-7 | Epic 3 | Gesperrt: kein Login, kein Link |
| FR-8 | Epic 3 | Magic Link 14 Tage, einmalig, invalidiert ältere |
| FR-9 | Epic 3 | Passwort setzen (≥ 10 Zeichen) |
| FR-10 | Epic 3 | Danach eingeloggt auf der Gäste-Seite |
| FR-11 | Epic 3 | Fehlerseite „Link nicht mehr gültig“ |
| FR-12 | Epic 3 | Navigation nur mit Rolle |
| FR-13 | Epic 3 | Direktaufruf ohne Rolle → 403 (403-Seite und Rollenmatrix-Test ab Epic 1) |
| FR-14 | Epic 4 | Info-Karten der Anlässe |
| FR-15 | Epic 7 | Fotogalerie mit Wow-Effekt |
| FR-16 | Epic 5 | Rückmeldedialog mit Anmeldeschluss |
| FR-17 | Epic 5 | Anlässe nach Rolle, Personenzahl, Bemerkung |
| FR-18 | Epic 5 | Ändern bis zum Anmeldeschluss |
| FR-19 | Epic 5 | Gesperrt nach dem Anmeldeschluss |
| FR-20 | Epic 5 | Bestätigungsmail an Gast + Admin |
| FR-21 | Epic 6 | Verfügbare Geschenke sehen |
| FR-22 | Epic 6 | Auswahl bis zur Bestätigung ändern |
| FR-23 | Epic 6 | Verbindlich reservieren, nie unter null |
| FR-24 | Epic 6 | Reservationsmail an Gast + Admin |
| FR-25 | Epic 6 | Eigene Reservationen sehen, nicht zurücknehmen |
| FR-26 | Epic 2 | Import Excel/CSV |
| FR-27 | Epic 2 | Gäste erfassen, bearbeiten, löschen |
| FR-28 | Epic 2 | Rollen kumulierbar zuweisen |
| FR-29 | Epic 2 | Konto sperren/reaktivieren |
| FR-30 | Epic 3 | Einladungen in Etappen versenden |
| FR-31 | Epic 3 | Nicht eingelöste Links sehen, neuen Link senden |
| FR-32 | Epic 5 | Gäste ohne Rückmeldung, Reminder |
| FR-33 | Epic 9 | Rundmail mit Übersetzung |
| FR-34 | Epic 5 | Anmeldeschluss setzen |
| FR-35 | – | entfällt |
| FR-36 | Epic 6 | Geschenke pflegen mit Übersetzung |
| FR-37 | Epic 6 | Textbausteine pro Kategorie |
| FR-38 | Epic 6 | Icon automatisch per Stichwort |
| FR-39 | Epic 6 | Ganze Wunschliste (Admin) |
| FR-40 | Epic 6 | Reservationen pro Gast |
| FR-41 | Epic 6 | Reservation aufheben |
| FR-42 | Epic 7 | Fotos hochladen/löschen |
| FR-43 | Epic 5 | Rückmeldungsliste sortierbar |
| FR-44 | Epic 8 | Dashboard-Kennzahlen |
| FR-45 | Epic 1 (Story 1.6) | `/` zeigt Platzhalter aus der App |
| FR-46 | Epic 1 | Vorschau-Login mit Cookie 30 Tage |
| FR-47 | Epic 1 | App hinter dem Gate voll funktionsfähig |
| FR-48 | Epic 8 | Go-live per Umkonfiguration |
| FR-49 | Epic 8 | Testdaten zurücksetzen |
| FR-50 | Epic 1 | Erstes Admin-Konto aus Env |
| FR-51 | Epic 4 | Kurzvorstellung Brautpaar |
| FR-52 | Epic 1 | Datenschutz/Impressum im Footer |

**Querschnitt (NFRs/ARs):** Grundlage in Epic 1 (NFR-1 ohne automatische Erneuerung, -2, -3, -9, -10, -13, -14, -16, -17; AR-1–5, AR-16–23, AR-25–34). Versand-Outbox in Epic 3 (NFR-4, NFR-18; AR-8–13). Übersetzer in Epic 6 (AR-24, NFR-5). Bilder und Performance in Epic 7 (NFR-12; AR-14, AR-15). Zertifikatserneuerung per ACME in Epic 8, Story 8.4 (NFR-1). NFR-6, -7, -8, -15 und die UX-DRs gelten in jeder Story mit Oberfläche.

## Epic List

### Epic 1: Fundament: Peter kann die App bauen, ausliefern und sich in der Vorschau einloggen
Peter baut mit `build-release` ein getestetes Image als tar, startet es lokal per Compose oder auf der NAS und loggt sich hinter dem Vorschau-Login unter `/produktion` mit dem Admin-Konto aus Env ein. Admin- und Gäste-Layout (vorläufiges Design), Sprachumschalter, Fehlerseiten, Datenschutz/Impressum und Security-Header stehen.
**FRs covered:** FR-2, FR-3, FR-45, FR-46, FR-47, FR-50, FR-52
**Hinweis:** Story 1.1 = Projektgerüst (kein Starter-Template). Hier sind die meisten Querschnitts-Anforderungen verankert.

### Epic 2: Gästeverwaltung: Peter pflegt Haushalte, Rollen und Konten
Peter importiert die Gästeliste aus Excel/CSV in drei Schritten, erfasst, bearbeitet und löscht Gäste, vergibt Rollen und sperrt bzw. reaktiviert Konten (Gäste-Liste Variante B).
**FRs covered:** FR-26, FR-27, FR-28, FR-29

### Epic 3: Einladen & Anmelden: Gäste kommen per Magic Link in ihren Bereich
Peter versendet die Einladungen in Etappen mit Fortschritt, Fehlerliste und Abbrechen. Gäste setzen ihr Passwort, loggen sich ein und sehen eine schlichte Gäste-Seite nur mit ihren Bereichen; dazu Login-Sperre, „Passwort vergessen“ und neue Links.
**FRs covered:** FR-4, FR-5, FR-6, FR-7, FR-8, FR-9, FR-10, FR-11, FR-12, FR-13, FR-30, FR-31
**Hinweis:** Hier entsteht der ganze Bereich `versand` (Outbox, Scheduler, Massenlauf-UI); spätere Epics nutzen ihn nur noch.

### Epic 4: Homepage & Anlässe: Gäste sehen, was sie erwartet
Öffentliche Homepage mit Namen, Datum und Countdown, ohne Ort. Auf der Gäste-Seite stehen die Kurzvorstellung des Brautpaars und die Info-Karten zu Apéro, Hochzeit und Ferien in vier Sprachen.
**FRs covered:** FR-1, FR-14, FR-51

### Epic 5: Rückmeldung: Gäste sagen zu oder ab, Peter behält den Überblick
Gäste geben ihre Rückmeldung bis zum Anmeldeschluss und ändern sie bei Bedarf, mit Bestätigungsmails. Peter setzt den Anmeldeschluss, sieht die sortierbare Rückmeldungsliste und sendet Reminder.
**FRs covered:** FR-16, FR-17, FR-18, FR-19, FR-20, FR-32, FR-34, FR-43

### Epic 6: Wunschliste: Gäste reservieren Geschenke, Peter pflegt die Liste
Peter erfasst Geschenke mit Textbausteinen, automatischem Icon und korrigierbarer DeepL-Übersetzung. Gäste reservieren verbindlich ohne Überbuchung; Peter sieht Reservationen pro Gast und kann sie aufheben.
**FRs covered:** FR-21, FR-22, FR-23, FR-24, FR-25, FR-36, FR-37, FR-38, FR-39, FR-40, FR-41
**Hinweis:** Schnittstelle `Uebersetzer` mit DeepL-Adapter und Paralleltest des Bestandszählers entstehen hier.

### Epic 7: Fotos & Galerie: Gäste schauen Fotos mit Wow-Effekt
Peter lädt Fotos pro Anlass hoch (JPG, PNG, HEIC, verkleinert) und löscht sie; Gäste blättern auf dem Handy per Wischen durch die PhotoSwipe-Galerie.
**FRs covered:** FR-15, FR-42

### Epic 8: Übersicht & Go-live: Peter sieht auf einen Blick, was zu tun ist, und schaltet live
Dashboard mit Kennzahlen pro Anlass und „Was ist zu tun?“, Testdaten-Reset, Let's-Encrypt-Zertifikat per ACME, Umstellung auf Go-live (Kontextpfad `/`, Gate aus, 301 von `/produktion`) und Betriebsdokumentation für Release und Rollback.
**FRs covered:** FR-44, FR-48, FR-49

### Epic 9: Rundmail: Peter schreibt allen Gästen ausgewählter Rollen
Peter schreibt einen deutschen Text, lässt ihn übersetzen, korrigiert ihn und versendet ihn in Etappen in der Sprache jedes Gastes; der Text wird nicht gespeichert.
**FRs covered:** FR-33

**Meilensteine:** Für M1 (Go-live 31.01.2027) sind Epics 1–6 und 8 nötig. Epic 7 (Fotos) und Epic 9 (Rundmail, M5) können auch nach dem Go-live kommen.
**Später, noch ohne Stories:** Design-Feinschliff (Designrunden der Braut, bestätigte UX-Entscheide) – siehe „Design-Flexibilität“.

## Epic 1: Fundament: Peter kann die App bauen, ausliefern und sich in der Vorschau einloggen

Peter baut mit `build-release` ein getestetes Image als tar, startet es lokal per Compose oder auf der NAS und loggt sich hinter dem Vorschau-Login unter `/produktion` mit dem Admin-Konto aus Env ein. Layouts (vorläufiges Design), Sprachen, Fehlerseiten, Datenschutz/Impressum und Security-Header stehen.

### Story 1.1: Projektgerüst mit Build- und Testkette

Als Peter (Entwickler),
möchte ich ein lauffähiges Spring-Boot-Gerüst mit Architektur-, Datenbank- und Coverage-Tests,
damit jede weitere Story auf einer geprüften Struktur aufbaut.

**Acceptance Criteria:**

**Given** ein frischer Checkout des Repos
**When** ich `./mvnw verify` ausführe
**Then** baut das Projekt mit Java 25 und Spring Boot 4.2.x (Maven Wrapper) grün; die Versionen folgen dem festgelegten Stack (AR-4)
**And** die Paketstruktur enthält `common` und die Fachbereiche `zugang`, `gaeste`, `rueckmeldung`, `wunschliste`, `versand`, `fotos`, `inhalte`, `dashboard`, jeweils mit `web`, `service`, `repository` (vorerst nur `package-info.java`) (AR-1)
**And** die Enums `Rolle` (ADMINISTRATOR, APERO, HOCHZEIT, FERIEN, WUNSCHLISTE) und `Anlass` (APERO, HOCHZEIT, FERIEN) liegen in `common` (AR-3)

**Given** der Build läuft
**When** die Tests ausgeführt werden
**Then** prüft ein ArchUnit-Test Schichtregeln (`web` → `service` → `repository`), das Verbot fremder Repositories/Entities, `common` ohne Fachbereich-Imports und Zyklenfreiheit; ein Verstoss bricht den Build (AR-2)
**And** ein Integrationstest startet die App mit Testcontainers gegen `mariadb:10.11` **und** PostgreSQL, und Flyway wendet eine erste portable Migration aus `db/migration` auf beiden an (AR-5, NFR-9)
**And** ein JaCoCo-Coverage-Gate von 80 % ist aktiv und bricht den Build bei Unterschreitung (NFR-13)

**Given** die Konfiguration
**When** ich das Repo ansehe
**Then** enthält es `.env.example` mit allen Variablennamen ohne Werte sowie die Profile `local` und `nas`, aber keine Secrets (AR-22, NFR-2)
**And** Logs gehen nur nach stdout (AR-30)
**And** die App ist für genau eine Instanz mit Sessions im Arbeitsspeicher ausgelegt; kein Code setzt eine zweite Instanz voraus (AR-21)

### Story 1.2: Image, Compose und Release-Skript

Als Peter (Betreiber),
möchte ich aus dem Gerüst ein schlankes, gehärtetes Image bauen und lokal per Compose starten,
damit jedes Release reproduzierbar als tar auf die NAS kommt und Probleme mit dem Image früh auffallen.

**Acceptance Criteria:**

**Given** ein Docker-Host

**When** ich `docker compose up --build` ausführe
**Then** starten App (aus dem Release-Dockerfile, ohne Tests), MariaDB 10.11 und Mailpit; die App ist auf `127.0.0.1:8086` erreichbar (AR-29)
**And** `/actuator/health` antwortet auf einem separaten, nicht publizierten Management-Port und dient als Docker-Healthcheck; `restart: unless-stopped` und Log-Rotation sind gesetzt (AR-30)

**Given** das Dockerfile
**When** das Image gebaut wird
**Then** erzeugt die Build-Stage `eclipse-temurin:25-jdk-alpine-3.24` eine jlink-Runtime (Module per `jdeps`), die Runtime-Stage ist `alpine:3.24`; der Container läuft non-root mit read-only Root-FS, `/tmp` als tmpfs und `/data` als Volume (AR-27)

**Given** das Skript `build-release`
**When** ich es mit einer Version ausführe
**Then** läuft zuerst `./mvnw verify`, und nur bei Erfolg entsteht per `docker buildx` die Datei `wedding-<version>-amd64.tar` mit Image-Tag = Version (nie `latest`); `arm64` per Parameter (AR-28, NFR-10)
**And** das Image enthält keine Secrets; sie kommen zur Laufzeit aus Env/Docker-Secret (AR-22, NFR-2)

### Story 1.3: Layouts, Sprachen und Fehlerseiten

Als Besucher,
möchte ich die App in meiner Sprache mit einem einheitlichen Rahmen und verständlichen Fehlerseiten sehen,
damit ich mich zurechtfinde, auch wenn etwas schiefgeht.

**Acceptance Criteria:**

**Given** die App läuft
**When** ich eine Seite aufrufe
**Then** gibt es zwei Thymeleaf-Layouts in `common`: Admin (Tabler, selbst ausgeliefert) und Gast (Bootstrap 5.3, Prototyp V1 als vorläufiges Design) (AR-25, UX-DR5)
**And** das Gästedesign wird ausschliesslich über CSS Custom Properties in einer Theme-Datei gesteuert, mit den `guest-*`-Tokens aus DESIGN.md als Vorgabewerten; das Admin-Theme nutzt die `admin-*`-Tokens; so lässt sich das Design ohne Änderung der Fachlogik austauschen (UX-DR1, UX-DR2, NFR-8)
**And** Schriften, Skripte und Styles werden selbst ausgeliefert, nichts lädt von Drittservern (NFR-17, UX-DR3)
**And** ein Test schlägt fehl, wenn ein Template Hex-Farbwerte oder `style`-Attribute enthält (AD-21)

**Given** ich besuche die App zum ersten Mal
**When** mein Browser FR, IT oder EN bevorzugt
**Then** erscheint die Oberfläche in dieser Sprache, sonst in DE (FR-3)
**And** alle Texte kommen aus `messages_de/fr/it/en.properties`; ein Test prüft, dass alle vier Bundles dieselben Schlüssel haben (AR-23)
**And** das `lang`-Attribut entspricht der aktiven Sprache (`de-CH`, `fr-CH`, `it-CH`, `en`) (UX-DR39)

**Given** ich wähle im Sprachumschalter (DE · FR · IT · EN) eine Sprache
**When** ich die Seite neu lade oder später wiederkomme
**Then** bleibt die gewählte Sprache per Cookie erhalten (FR-3, UX-DR18)
**And** der Umschalter ändert nur die Anzeige, nicht die Profilsprache für Mails (offen) (UX-DR42)
**And** das Erhalten ungespeicherter Formulareingaben beim Sprachwechsel ist (offen) und kein Kriterium dieser Story

**Given** ich rufe einen unbekannten Pfad auf
**When** die Seite gerendert wird
**Then** sehe ich eine echte 404-Seite (HTTP 404) im Gästedesign mit einem Satz, der Aktion „Zur Homepage“ und dem Sprachumschalter (AR-34, UX-DR11)
**And** analog gibt es eine 403-Seite und eine 500-Seite („Da ist etwas schiefgelaufen …“) ohne technische Details

**Given** eine beliebige Seite
**When** ich in den Footer schaue
**Then** finde ich unauffällige Links „Datenschutz“ und „Impressum“, die auf eigene Seiten in allen vier Sprachen führen (FR-52)
**And** die Rechtstexte sind vorerst Platzhalter (offen: Inhalte liefert Peter)

### Story 1.4: Admin-Konto aus der Konfiguration und Login/Logout

Als Peter (Administrator),
möchte ich mich mit dem beim Start angelegten Admin-Konto ein- und ausloggen,
damit ich ohne Magic Link sofort in einen geschützten Admin-Bereich komme.

**Acceptance Criteria:**

**Given** E-Mail und Passwort des Admins sind als Env/Docker-Secret gesetzt
**When** die App startet
**Then** legt der Bereich `zugang` per Flyway-Migration die Kontotabelle an und erzeugt das Konto mit Rolle ADMINISTRATOR idempotent; ein zweiter Start erzeugt kein zweites Konto (FR-50, AR-22)
**And** das Passwort ist nur als Hash über `DelegatingPasswordEncoder` (Argon2/BCrypt) gespeichert (NFR-2, AR-16)
**And** das Admin-Konto hat keinen Haushalt (AR-2)

**Given** die Login-Seite (`guest-login-card`, vorläufiges Design)
**When** ich gültige Zugangsdaten eingebe
**Then** bin ich per Spring-Security-Form-Login eingeloggt und lande auf der Admin-Übersicht `/admin` mit Sidebar (Übersicht · Gäste · Rückmeldungen · Wunschliste · Fotos · Rundmail · Einstellungen · Gästeansicht · Abmelden); noch nicht gebaute Seiten zeigen einen Empty State (FR-2, UX-DR5, UX-DR6)
**And** bei falschen Daten erscheint „E-Mail oder Passwort stimmt nicht.“, ohne zu verraten, was falsch ist

**Given** ich bin eingeloggt
**When** ich „Abmelden“ wähle
**Then** ist die Session beendet, und geschützte Seiten leiten wieder auf den Login (FR-2)

**Given** die Security-Konfiguration
**When** Routen aufgerufen werden
**Then** gilt: `/admin/**` nur ADMINISTRATOR, `/gast/**` nur eingeloggt, `/api/**` je Bereich; CSRF ist überall aktiv; `RoleHierarchy` stellt ADMINISTRATOR über alle Rollen (AR-16, AR-17)
**And** ein Rollenmatrix-Test prüft jede bestehende Route für anonym, Gast ohne Rolle und ADMINISTRATOR; jede spätere Story erweitert ihn (NFR-3)
**And** `Rolle` bleibt erweiterbar; ausserhalb der `RoleHierarchy` gibt es keine fest verdrahtete Annahme „Admin sieht alles“ (Ausblick SUPERADMIN)
**And** Logs enthalten weder Passwörter noch E-Mail-Adressen (NFR-14)

### Story 1.5: Vorschau-Gate, Kontextpfad und Security-Header für den Betrieb auf der NAS

Als Peter (Betreiber),
möchte ich die App unter `/produktion` hinter einem gemeinsamen Vorschau-Login betreiben, während `/` weiterhin den Platzhalter zeigt,
damit ich auf der NAS testen kann, ohne dass zufällige Besucher die App sehen.

**Acceptance Criteria:**

**Given** das Vorschau-Gate ist per Env aktiv, Vorschau-Passwort und HMAC-Schlüssel sind als Secret gesetzt
**When** ich ohne gültiges Vorschau-Cookie eine Seite der App aufrufe
**Then** zeigt ein Servlet-Filter vor Spring Security das Vorschau-Login (ein Passwortfeld, nur DE, CSRF-Token) (FR-46, AR-19, UX-DR10)
**And** nach korrektem Passwort setzt die App ein HMAC-signiertes Cookie (`HttpOnly`, `Secure`, `SameSite`, `Path` = Kontextpfad, 30 Tage), und ich komme zur ursprünglich aufgerufenen Seite
**And** wiederholte Fehlversuche werden gedrosselt; ein manipuliertes Cookie wird abgelehnt
**And** `/actuator/health` und statische Assets sind vom Gate ausgenommen

**Given** ich habe das Gate passiert
**When** ich die App benutze
**Then** funktioniert sie vollständig inkl. persönlichem Login und Rollen (FR-47)
**And** ist das Gate per Env abgeschaltet, erscheint kein Vorschau-Login

**Given** `server.servlet.context-path=/produktion` aus Env
**When** ich durch die App navigiere und mich ein- und auslogge
**Then** funktionieren alle Links (`@{...}`), Redirects und Cookies unter dem Präfix; in Code und Templates steht kein absoluter Pfad und kein Host (AR-20)
**And** mit `forward-headers-strategy=framework` und `X-Forwarded-Proto: https` erzeugt die App nur `https`-URLs; im Profil `nas` (kein Proxy davor) ist die Strategie `none`
**And** ein Test startet die App einmal mit Kontextpfad `/produktion` und einmal mit `/` und prüft Login und Redirects in beiden Fällen

**Given** eine beliebige Antwort der App
**When** ich die Header prüfe
**Then** sind eine strikte `Content-Security-Policy` (nur eigene Quellen, kein Inline-Script), `X-Content-Type-Options: nosniff` und `Referrer-Policy` gesetzt, und es wird keine Server-Version angegeben (NFR-16, AR-31)
**And** es wird kein HSTS gesendet, solange der Platzhalter auf demselben Host per HTTP läuft (HSTS gilt für alle Ports)
**And** dynamische Seiten tragen `Cache-Control: no-store`, statische Assets haben einen Versions-Hash im Dateinamen und einen langen Cache

**Given** HTTPS ist per Env aktiv und `fullchain.pem`/`privkey.pem` liegen in `/data/tls/`
**When** die App auf der NAS startet
**Then** spricht sie auf Port 8086 direkt HTTPS, ohne Reverse-Proxy oder nginx davor; fehlen die Dateien, bricht der Start mit klarer Meldung ab; geänderte Dateien werden ohne Neustart neu geladen (AR-33)
**And** der Platzhalter-Container auf Port 8085 bleibt unverändert (FR-45; `/` auf Port 8086 liefert ab Story 1.6 die App selbst)
**And** `deploy/nas/compose.yaml` startet App und MariaDB 10.11; nur Port 8086 ist publiziert
**And** eine Betriebsanleitung `docs/betrieb.md` beschreibt Aufbau und Ports, Zertifikat in `/data/tls/` (bis Story 8.4 von Hand), warum kein HSTS, `docker load` des tar, Secrets, Vorschau-Gate und Sperre sowie den DB-Dump vor jedem Release (NFR-1, AR-32)

_Geändert 2026-12-13 (Sprint Change Proposal): an den gebauten Stand angepasst, TLS in der App statt DSM-Proxy und nginx._
_Geändert 2026-12-19 (Sprint Change Proposal): Platzhalter unter / auf 8086 in Story 1.6._

### Story 1.6: Platzhalter unter `/` in der App

Als Peter (Betreiber),
möchte ich, dass unter `https://janaundclaudio.andreses.ch:8086/` bis zum Go-live der Platzhalter erscheint und die App unter `/produktion`,
damit Gäste von Anfang an die endgültige Adresse haben und der Go-live ein reiner Konfigurationswechsel bleibt.

**Acceptance Criteria:**

**Given** der Kontextpfad ist `/produktion`
**When** ich `/` oder einen beliebigen Pfad ausserhalb von `/produktion` aufrufe
**Then** zeigt die App den unveränderten Platzhalter aus `platzhalter/` (inkl. Bild), ohne Vorschau-Gate und ohne Session-Cookie (FR-45, AR-33)
**And** die Antworten tragen `X-Content-Type-Options: nosniff`, `Referrer-Policy` und keine Server-Version; `index.html` hat `Cache-Control: no-cache`, Bilder einen Cache von 7 Tagen (NFR-16)
**And** `/produktion` und alles darunter beantwortet weiterhin nur die App (Gate, Login, 404-Seite der App)

**Given** der Kontextpfad ist `/`
**When** die App startet
**Then** gibt es keinen Platzhalter-Bereich; `/` ist die App (FR-48)

**Given** HTTPS ist aktiv
**When** ich den Platzhalter aufrufe
**Then** wird er über denselben TLS-Port 8086 ausgeliefert
**And** das Image übernimmt `platzhalter/index.html` und `platzhalter/img/` beim Build (eine Quelle, keine Kopie im Repo); der Container bleibt read-only und non-root
**And** ein Integrationstest prüft mit `/produktion`: `/` und `/irgendwas` → Platzhalter mit Headern, `/produktion/` → Vorschau-Gate; mit `/`: kein Platzhalter
**And** `docs/betrieb.md` und das lokale `compose.yaml` beschreiben die neue Aufteilung; der Container auf 8085 läuft bis zum Go-live parallel
**And** (aus der Epic-1-Retrospektive) eine abgelaufene Session beim Absenden des Vorschau-Formulars führt zurück auf `/vorschau` statt auf die 403-Seite, mit Test

_Neu 2026-12-19 (Sprint Change Proposal 2026-12-19)._

## Epic 2: Gästeverwaltung: Peter pflegt Haushalte, Rollen und Konten

Peter importiert die Gästeliste aus Excel/CSV in drei Schritten, erfasst, bearbeitet und löscht Gäste, vergibt Rollen und sperrt bzw. reaktiviert Konten (Gäste-Liste Variante B).

### Story 2.1: Gäste-Liste und Gast erfassen/bearbeiten

Als Peter (Administrator),
möchte ich Haushalte mit Name, Vorname, E-Mail, Rollen und Sprache erfassen, bearbeiten und in einer Liste finden,
damit die Gästedaten vollständig in der App liegen, bevor ich einlade.

**Acceptance Criteria:**

**Given** die Datenhaltung
**When** diese Story umgesetzt ist
**Then** besitzt `gaeste` die Haushaltstabelle (Name, Vorname, `konto_id`, Einladungsstatus) und `zugang` erweitert das Konto um Sprache (DE/FR/IT/EN) und mehrere Rollen; `gaeste` greift nur über den `zugang`-Service auf Konten zu (AR-2)
**And** veränderbare Entities tragen `@Version`; alle Schemaänderungen sind portable Flyway-Migrationen (AR-5, AR-6)

**Given** ich bin als Admin auf „Gäste“
**When** noch keine Gäste existieren
**Then** sehe ich den Empty State „Noch keine Gäste. Importiere deine Gästeliste oder erfasse einen Gast.“ mit Aktion (UX-DR29)

**Given** ich klicke „+ Gast“
**When** ich Name, Vorname, E-Mail, mindestens eine Rolle und Sprache eingebe und speichere
**Then** werden Haushalt und Konto (ohne Passwort, Einladungsstatus „Nicht eingeladen“) in einer Transaktion angelegt, und eine Flash-Meldung bestätigt das (FR-27, FR-28, UX-DR29)
**And** Rollen sind kumulierbar (APERO, HOCHZEIT, FERIEN, WUNSCHLISTE, ADMINISTRATOR); die Vergabe von ADMINISTRATOR verlangt eine Rückfrage (offen) (UX-DR22)
**And** eine bereits vorhandene E-Mail-Adresse (ohne Gross-/Kleinschreibung) wird mit Fehlermeldung am Feld abgelehnt; die Eingaben bleiben erhalten (UX-DR38)

**Given** ein bestehender Gast
**When** ich ihn über die Zeile bzw. das ⋯-Menü bearbeite und speichere
**Then** werden die Änderungen gespeichert; gleichzeitige Änderungen führen zu einer verständlichen Konfliktmeldung statt eines stillen Überschreibens (AR-6)
**And** eine Rollenänderung beendet bestehende Sessions dieses Kontos (AR-18)
**And** Rollen werden in der Praxis nicht entzogen: Wer nicht kommt, bleibt eingeladen und sagt ab. Wird eine Anlass-Rolle trotzdem entfernt, bleiben bestehende Antworten unverändert; es gibt dafür keine Sonderlogik (Entscheid Peter, 2026-12-06)

**Given** die Gäste-Liste mit mehreren Haushalten
**When** ich sie ansehe
**Then** zeigt sie die Spalten Haushalt · E-Mail · Sprache · Rollen (Kürzel-Badges mit vollem Namen als `aria-label`) · Einladung (Status-Chip) · ⋯ (UX-DR21, UX-DR22, UX-DR30)
**And** Filter-Tabs Alle · Nicht eingeladen · Gesperrt mit Trefferzahl wirken per URL-Parameter; eine Suche filtert nach Name, Vorname und E-Mail; Spalten sind serverseitig sortierbar (UX-DR20)
**And** die Sidebar zeigt die Anzahl Haushalte (UX-DR5)
**And** das Formular erscheint als Seitenpanel oder als eigene Seite; die Darstellung als Seitenpanel ist (offen) (UX-DR24)
**And** der Rollenmatrix-Test deckt die neuen Routen ab (NFR-3)

### Story 2.2: Gast löschen sowie Konto sperren und reaktivieren

Als Peter (Administrator),
möchte ich Gäste löschen und Konten sperren bzw. reaktivieren,
damit ich Fehler bereinigen und gesperrten Gästen wieder Zugang geben kann.

**Acceptance Criteria:**

**Given** ein Gast in der Liste
**When** ich im ⋯-Menü „Sperren“ wähle und den Dialog bestätige
**Then** ist das Konto gesperrt, bestehende Sessions des Kontos sind beendet, und die Liste zeigt den Chip „Gesperrt“ (FR-29, AR-18, UX-DR23)
**And** ein gesperrtes Konto kann sich nicht mehr einloggen (Login-Prüfung aus Story 1.4)

**Given** ein gesperrter Gast
**When** ich „Reaktivieren“ wähle und bestätige
**Then** ist die Sperre aufgehoben und der Fehlversuchszähler des Kontos auf null gesetzt (FR-29)
**And** der Zähler liegt als Feld am Konto in `zugang`; Epic 3 nutzt ihn für die Login-Sperre

**Given** ein Gast
**When** ich „Löschen“ wähle
**Then** nennt der Bestätigungsdialog den Haushalt und die Folgen; der Fokus startet auf „Abbrechen“ (UX-DR23)
**And** nach der Bestätigung sind Haushalt und Konto gelöscht; `gaeste` veröffentlicht dafür ein Event `KontoWirdGeloescht`, auf das spätere Bereiche (Rückmeldungen, Reservationen) reagieren (AR-2)

**Given** das Admin-Konto aus der Konfiguration
**When** ich versuche, es zu sperren oder zu löschen
**Then** wird das verhindert, weil es keinen Haushalt hat und nicht in der Gäste-Liste erscheint (FR-50)
**And** der Rollenmatrix-Test deckt die neuen Aktionen ab; alle Aktionen sind POST mit CSRF und Post/Redirect/Get (UX-DR38)

### Story 2.3: Gästeliste aus Excel oder CSV importieren

Als Peter (Administrator),
möchte ich die Gästeliste in drei Schritten mit Vorschau importieren,
damit ich 60–80 Haushalte nicht einzeln erfassen muss und Fehler vor dem Speichern sehe.

**Acceptance Criteria:**

**Given** ich klicke auf „Gäste“ › „Importieren“
**When** Schritt 1 erscheint
**Then** kann ich per Dateiauswahl oder Drag & Drop eine `.xlsx`- oder `.csv`-Datei hochladen (UX-DR25, UX-DR31)
**And** eine unlesbare Datei oder fehlende Spalten führen zu „Diese Datei können wir nicht lesen. Erlaubt sind .xlsx und .csv mit den Spalten Name, Vorname, E-Mail, Rollen, Sprache.“
**And** die Import-Bibliothek wird in dieser Story gewählt und im Code begründet (AR-35)

**Given** eine lesbare Datei mit festen Spalten Name, Vorname, E-Mail, Rollen (kommagetrennt), Sprache
**When** Schritt 2 die Vorschau zeigt
**Then** sehe ich eine Zusammenfassung (übernommen / Fehler / Anzahl pro Sprache) und alle Zeilen; fehlerhafte Zeilen sind markiert mit Grund, z. B. „E-Mail doppelt (Zeile 9)“, „Rolle ‚BRUNCH‘ unbekannt“, „E-Mail fehlt“, „Sprache ungültig“ (FR-26, UX-DR31)
**And** als doppelt gelten sowohl Adressen, die in der App schon existieren, als auch Duplikate innerhalb der Datei
**And** ein Filter „nur Fehler“ ist vorhanden
**And** bis hier wurde nichts gespeichert; ich kann zurück zu Schritt 1 (UX-DR25)

**Given** die Vorschau enthält gültige Zeilen
**When** ich in Schritt 3 „n Gäste übernehmen“ bestätige
**Then** werden nur die gültigen Zeilen als Haushalt plus Konto mit Status „Nicht eingeladen“ angelegt, und ich sehe „70 Gäste importiert, 2 übersprungen.“ (FR-26)
**And** es wird keine Mail versendet
**And** enthält die Vorschau keine gültige Zeile, ist „Übernehmen“ deaktiviert mit „Keine gültigen Zeilen“

**Given** eine zweite Datei mit teilweise bereits importierten Adressen
**When** ich sie importiere
**Then** werden die vorhandenen Adressen erneut als doppelt gemeldet und nicht übernommen (FR-26)
**And** „Vorlage herunterladen“ ist (offen) und kein Kriterium dieser Story

## Epic 3: Einladen & Anmelden: Gäste kommen per Magic Link in ihren Bereich

Peter versendet die Einladungen in Etappen mit Fortschritt, Fehlerliste und Abbrechen. Gäste setzen ihr Passwort, loggen sich ein und sehen eine schlichte Gäste-Seite nur mit ihren Bereichen; dazu Login-Sperre, „Passwort vergessen“ und neue Links. Hier entsteht der ganze Bereich `versand`.

### Story 3.1: Versand-Outbox und persönlicher Link für einen einzelnen Gast

Als Peter (Administrator),
möchte ich einem einzelnen Gast per Klick einen persönlichen Link senden,
damit er sein Passwort setzen kann, und damit jede Mail der App zuverlässig über einen einzigen Weg verschickt wird.

**Acceptance Criteria:**

**Given** der Bereich `versand`
**When** diese Story umgesetzt ist
**Then** gibt es eine Outbox-Tabelle mit Aufträgen (`typ`, `lauf_id`, `prioritaet` EINZEL/MASSE, Status, Empfänger, Sprache, Inhalt) und einen `versand`-Service, über den allein andere Bereiche Mails beauftragen; nur `versand` spricht SMTP (AR-8)
**And** ein Scheduler versendet offene Aufträge, EINZEL vor MASSE; Status `offen → in_versand → gesendet | fehlgeschlagen`; nach dem Versand wird der Mailinhalt geleert (AR-11, AR-12)
**And** ein Auftrag, der beim Start noch `in_versand` ist, wird `fehlgeschlagen` (kein Doppelversand) (AR-12)
**And** die SMTP-Zugangsdaten (Infomaniak) kommen nur aus Env/Secret; lokal und in Tests wird Mailpit verwendet (AR-22)
**And** ein ArchUnit-Test stellt sicher, dass ausserhalb von `versand` niemand JavaMail/SMTP verwendet (AR-2)

**Given** ein Gast mit Status „Nicht eingeladen“ oder „Link offen“
**When** ich im ⋯-Menü „Neuen Link senden“ wähle
**Then** entsteht ein EINZEL-Auftrag, der nur Typ und `konto_id` speichert; das Token erzeugt `zugang` erst beim Versand über den Port `LinkErzeuger` (Port in `versand`, Implementierung in `zugang`) (AR-10)
**And** das Token ist nur als Hash gespeichert, 14 Tage gültig, einmal verwendbar, und ein neuer Link macht alle älteren Links dieses Kontos ungültig (FR-8, AR-16)
**And** ich sehe „Neuer Link an Claire Dubois gesendet.“; schlägt der Versand fehl, erscheint ein Fehler-Alert (UX-DR32)

**Given** ein Gast mit Status „Passwort gesetzt“, der sein Passwort vergessen hat (ergänzt 2026-12-25)
**When** ich im ⋯-Menü „Neuen Link senden“ wähle
**Then** bekommt er sofort die Mail „Neues Passwort setzen“ (wie Story 3.5) in seiner Profilsprache, mit einem Link nach denselben Regeln (14 Tage, einmal verwendbar, ältere ungültig)
**And** sein bisheriges Passwort gilt, bis er über den Link ein neues setzt
**And** gesperrte Gäste bekommen keinen Link, und „Neue Links senden“ (Story 3.8) geht nur an Gäste ohne Passwort

**Given** die Mail wird erzeugt
**When** sie beim Gast ankommt
**Then** ist sie in seiner Profilsprache (DE/FR/IT/EN), enthält Anrede, Einladungssatz, Button „Einladung öffnen“ mit dem Link aus der konfigurierten Basis-URL und den Hinweis „14 Tage gültig, nur einmal verwendbar“, aber keine Orte und keine Passwörter (NFR-4, NFR-7, AR-20, AR-23, UX-DR41)
**And** sie ist schlichtes HTML mit Text-Alternative, Absender „Jana & Claudio“; die Gestaltung ist vorläufig
**And** Logs enthalten weder Token noch E-Mail-Adresse (NFR-14)

**Given** die Gäste-Liste
**When** ein Link versendet wurde
**Then** zeigt die Spalte Einladung „Link offen · n T.“ bzw. nach Ablauf „Link abgelaufen“ (UX-DR21)

### Story 3.2: Passwort über den Magic Link setzen

Als Gast,
möchte ich über den Link in meiner Mail ein Passwort setzen,
damit ich direkt eingeloggt bin und später mit E-Mail und Passwort wiederkomme.

**Acceptance Criteria:**

**Given** ein gültiger, nicht verwendeter Link
**When** ich ihn öffne
**Then** sehe ich die Seite „Passwort setzen“ (`guest-login-card`) mit zwei Passwortfeldern und dem live sichtbaren Hinweis „mindestens 10 Zeichen“ (FR-9, UX-DR10)

**Given** ich gebe zweimal dasselbe Passwort mit mindestens 10 Zeichen ein
**When** ich absende
**Then** wird das Passwort als Hash gespeichert, der Link ist verbraucht, der Einladungsstatus wird „Passwort gesetzt“, und ich bin eingeloggt (FR-9, FR-10, UX-DR21)
**And** ich lande auf der Gäste-Seite `/gast` (vorerst mit Begrüssung und Abmelden; Story 3.3 ergänzt die Bereiche) (FR-10)
**And** zu kurze oder ungleiche Passwörter werden am Feld gemeldet, nichts wird gespeichert

**Given** ein bereits verwendeter oder abgelaufener Link
**When** ich ihn öffne
**Then** sehe ich die Fehlerseite „Dieser Link ist nicht mehr gültig. Meldet euch bei uns – wir schicken euch gerne einen neuen.“ mit „Zur Homepage“, „Neuen Link selbst anfordern“ (ergänzt mit Story 3.5) und Sprachumschalter (FR-11, UX-DR11)
**And** dasselbe gilt für einen Link, der durch einen neueren ungültig wurde (FR-8)

**Given** das Konto ist gesperrt
**When** ich einen sonst gültigen Link öffne
**Then** kann ich kein Passwort setzen und sehe „Euer Konto ist gesperrt. Bitte meldet euch bei uns.“ (FR-7)

**Given** ein Gast hat sein Passwort gesetzt
**When** er sich später über die Login-Seite mit E-Mail und Passwort anmeldet
**Then** landet er auf `/gast` (FR-2); der Admin landet weiterhin auf `/admin`
**And** Gültigkeit und Ablauf werden in UTC gespeichert und in `Europe/Zurich` angezeigt (AR-7)

### Story 3.3: Gäste-Seite mit Bereichen nach Rolle

Als Gast,
möchte ich nach dem Login nur die Bereiche sehen, zu denen ich eingeladen bin,
damit mir nichts angezeigt wird, was nicht für mich bestimmt ist.

**Acceptance Criteria:**

**Given** ich bin als Gast mit den Rollen APERO und WUNSCHLISTE eingeloggt
**When** ich `/gast` öffne
**Then** zeigt die Navigation nur meine Bereiche (Apéro, Wünsche) plus Sprachumschalter und Abmelden, und der Server rendert nur die Sektionen mit Rolle, statt sie bloss zu verstecken (FR-12, UX-DR7)
**And** die Sektionen sind vorerst Gerüste mit Überschrift; Epic 4 bis 7 füllen sie

**Given** ich habe die Rolle HOCHZEIT nicht
**When** ich den Bereich direkt aufrufe (z. B. `/gast/hochzeit` oder den API-Pfad)
**Then** erhalte ich die 403-Seite „Kein Zugriff“ mit Link zur Gäste-Seite (FR-13, UX-DR11)
**And** die Entscheidung trifft ein zentraler Berechtigungs-Service, den Controller, Templates und `@PreAuthorize` im Service gemeinsam nutzen (AR-17)
**And** der Rollenmatrix-Test prüft jeden Bereich für jede Rolle, ohne Rolle und als Admin (NFR-3, S4)

**Given** ich bin als Admin eingeloggt
**When** ich in der Sidebar „Gästeansicht“ wähle
**Then** sehe ich alle Bereiche, und die Gäste-Navigation enthält einen Link „Admin“ zurück (FR-12, UX-DR6)
**And** eine dezente Leiste zeigt „Du siehst die Seite wie ein Gast mit allen Rollen.“; der Admin darf zum Testen auch absenden (Rückmeldung, Reservation), die Einträge hängen an seinem Konto (Entscheid Peter, Party-Review 2026-12-06)

**Given** ein Gast ohne Anlass-Rolle oder ganz ohne Rolle
**When** er `/gast` öffnet
**Then** sieht er eine Begrüssung ohne Bereiche (offen: Inhalt für diesen Fall, EXPERIENCE Offene Frage 13)

**Given** die Navigation
**When** ich auf dem Handy einen Eintrag antippe
**Then** scrollt die Seite zur Sektion, und das mobile Menü schliesst; mit `prefers-reduced-motion` ohne weiches Scrollen (UX-DR7, UX-DR39)
**And** die genaue Navbar-Animation (transparent, ein- und ausblenden) ist vorläufiges Design

### Story 3.4: Login-Sperre nach Fehlversuchen

Als Gast,
möchte ich verständliche Hinweise bekommen, wenn ich mich mehrfach vertippe,
damit ich weiss, wann ich es wieder versuchen kann, und mein Konto vor Durchprobieren geschützt ist.

**Acceptance Criteria:**

**Given** ein Konto mit gesetztem Passwort
**When** der Login 3-mal hintereinander fehlschlägt
**Then** sind weitere Versuche 5 Minuten lang gesperrt, auch mit richtigem Passwort, und ich sehe „Zu viele Versuche. Bitte wartet 5 Minuten und versucht es dann nochmals.“ (FR-4, UX-DR40)
**And** Zähler und Zeitpunkt liegen am Konto in der DB, nicht in der Session (AR-16)

**Given** das Konto hat 5 aufeinanderfolgende Fehlversuche
**When** ich es erneut versuche
**Then** ist das Konto gesperrt, ich sehe „Euer Konto ist gesperrt. Bitte meldet euch bei uns.“, und die Gäste-Liste zeigt „Gesperrt“ (FR-5)
**And** nur die Reaktivierung durch den Admin (Story 2.2) hebt die Sperre auf

**Given** ein Konto mit 1–2 Fehlversuchen
**When** der Login gelingt
**Then** ist der Fehlversuchszähler wieder null (FR-5)

**Given** eine E-Mail-Adresse, die nicht existiert
**When** jemand sich damit anmelden will
**Then** lautet die Meldung gleich wie bei einem falschen Passwort („E-Mail oder Passwort stimmt nicht.“)
**And** die Tests decken die Grenzfälle ab: 3. Versuch, Ablauf nach 5 Minuten, 5. Versuch, Reset nach Erfolg

### Story 3.5: Passwort vergessen

Als Gast,
möchte ich mir einen neuen Link schicken lassen, wenn ich mein Passwort vergessen habe,
damit ich ohne Hilfe des Brautpaars wieder hineinkomme.

**Acceptance Criteria:**

**Given** die Login-Seite
**When** ich „Passwort vergessen?“ wähle und meine E-Mail eingebe
**Then** sehe ich immer „Falls diese Adresse bei uns hinterlegt ist, bekommt ihr gleich eine E-Mail.“, egal ob die Adresse existiert (FR-6)
**And** existiert ein aktives Konto, entsteht ein EINZEL-Auftrag „Passwort vergessen“ mit einem Magic Link nach den Regeln aus FR-8, in der Profilsprache (UX-DR41)

**Given** ich fordere mehrfach kurz hintereinander einen Link an
**When** das Zeitfenster noch läuft
**Then** wird höchstens eine Link-Mail pro Konto und Zeitfenster versendet; die Antwort bleibt dieselbe (AR-13)
**And** das Zeitfenster ist konfigurierbar

**Given** das Konto ist gesperrt
**When** ich „Passwort vergessen“ nutze
**Then** wird keine Mail versendet, die Antwort bleibt neutral, und ein trotzdem vorhandener Link kann nicht eingelöst werden (FR-7)

**Given** ich setze über den neuen Link ein Passwort
**When** ich absende
**Then** bin ich eingeloggt und auf meiner Gäste-Seite; bestehende Daten bleiben unverändert (FR-10)

### Story 3.6: Einladungen in Etappen versenden

Als Peter (Administrator),
möchte ich mit einer Aktion alle noch nicht eingeladenen Gäste einladen, nach Vorschau und Testmail,
damit alle ihren Link in ihrer Sprache bekommen, ohne dass das Mailkontingent überschritten wird.

**Acceptance Criteria:**

**Given** Gäste mit Status „Nicht eingeladen“
**When** ich auf „Gäste“ › „Einladungen senden“ klicke
**Then** sehe ich die Vorschau: Anzahl Empfänger, Etappen und geschätzte Dauer aus den konfigurierten Werten, Mailvorschau pro Sprache mit Empfängerzahl (Link inaktiv) und „Testmail an mich“ (FR-30, UX-DR26, UX-DR32)
**And** „Testmail an mich“ sendet sofort eine Mail in der gewählten Vorschausprache an die Admin-Adresse
**And** ohne Empfänger ist der Primär-Button deaktiviert mit „Alle Gäste sind bereits eingeladen.“

**Given** die Vorschau
**When** ich „70 Einladungen senden“ klicke und den Dialog bestätige
**Then** entsteht ein Massenlauf mit einem MASSE-Auftrag pro Empfänger (nur Typ und `konto_id`); die Tokens entstehen erst beim Versand (AR-10)
**And** solange ein Massenlauf läuft, kann kein zweiter gestartet werden; die Startbuttons sind mit Begründung deaktiviert (AR-8)

**Given** ein laufender Massenlauf
**When** der Scheduler arbeitet
**Then** versendet er in Etappen (Standard 50) mit Pause, zählt die Mails pro Kalendertag (Europe/Zurich) und pausiert beim Tageskontingent (Standard 500) bis zum nächsten Tag; alle drei Werte sind konfigurierbar (NFR-18, AR-9)
**And** EINZEL-Aufträge (z. B. Passwort vergessen) werden auch während eines Massenlaufs vorgezogen (AR-8)
**And** nach einem Neustart setzt der Lauf mit den offenen Aufträgen fort (AR-9)

**Given** der Massenlauf ist gestartet
**When** ich die Fortschrittsansicht öffne
**Then** sehe ich „Etappe x von y“, „n von m gesendet“, Balken, Etappen-Kacheln und „nächste Etappe in m:ss“; die Ansicht aktualisiert sich ohne Neuladen über einen JSON-Endpunkt unter `/api/**` (Intervall offen, ca. 5 s) (UX-DR26, AR-26)
**And** der Hinweis „Du kannst die Seite schliessen, der Versand läuft weiter.“ ist sichtbar; Fortschritt wird mit `aria-live` angesagt (UX-DR39)
**And** nach Abschluss steht „Fertig: 69 von 70 gesendet, 1 fehlgeschlagen.“, und die Einladungsstatus der Gäste sind aktualisiert
**And** die Admin-Übersicht zeigt während des Laufs einen Hinweis mit Link zum Fortschritt

### Story 3.7: Fehlgeschlagene Mails, Abbrechen und erneutes Senden

Als Peter (Administrator),
möchte ich fehlgeschlagene Mails sehen, einen Lauf abbrechen und gezielt an die offenen Empfänger nachsenden,
damit ich Tippfehler und falsche Adressen korrigieren kann, ohne jemandem doppelt zu schreiben.

**Acceptance Criteria:**

**Given** einzelne Mails eines Laufs schlagen fehl
**When** ich den Fortschritt ansehe
**Then** zeigt die Fehlerliste „Fehlgeschlagen (n)“ mit Name, E-Mail und Grund; der Lauf läuft weiter (NFR-18, UX-DR26)
**And** es gibt keinen automatischen Retry (AR-12)

**Given** ein Eintrag in der Fehlerliste
**When** ich „E-Mail korrigieren“ wähle
**Then** öffnet sich die Bearbeitung des Gastes; nach dem Speichern kann ich mit „Erneut senden“ einen EINZEL-Versand an diesen Empfänger auslösen (Status `fehlgeschlagen → offen`) (AR-12)

**Given** ein laufender Massenlauf
**When** ich „Versand abbrechen“ wähle und den Dialog bestätige („Bereits gesendete Mails bleiben gesendet. Die restlichen n Empfänger erhalten nichts.“)
**Then** werden alle offenen Aufträge dieses Laufs `abgebrochen`; andere Läufe und EINZEL-Aufträge sind nicht betroffen (AR-12, UX-DR32)
**And** es gibt kein Pausieren (UX-DR32)
**And** ob die laufende Etappe noch fertig gesendet wird, ist (offen); mindestens werden bereits begonnene Mails nicht doppelt gesendet

**Given** ein abgebrochener oder fehlerbehafteter Lauf
**When** ich „An die offenen n Empfänger senden“ wähle
**Then** öffnet sich eine neue Vorschau nur mit Empfängern, die noch keine erfolgreiche Mail dieses Typs erhalten haben, und nach Bestätigung startet ein neuer Lauf (UX-DR32)

### Story 3.8: Nicht eingelöste Links verfolgen und neue Links gesammelt senden

Als Peter (Administrator),
möchte ich sehen, wer seinen Link noch nicht eingelöst hat, und allen einen neuen Link schicken,
damit möglichst viele Haushalte ihr Passwort setzen (S1).

**Acceptance Criteria:**

**Given** eingeladene Gäste ohne gesetztes Passwort
**When** ich die Gäste-Liste öffne
**Then** gibt es den Filter-Tab „Link offen“ mit Trefferzahl, der auch abgelaufene Links umfasst (FR-31, UX-DR30)
**And** die Status-Chips unterscheiden „Link offen · n T.“ und „Link abgelaufen“ (UX-DR21)

**Given** der Filter „Link offen“ hat Treffer
**When** ich „Neue Links senden“ wähle
**Then** öffnet sich die Versandvorschau „Neue Links“ (wie Story 3.6) mit genau diesen Empfängern und dem Mailtext „Neuer Link“ mit dem Hinweis, dass ältere Links ungültig sind (FR-31, UX-DR41)
**And** nach Bestätigung läuft der Versand als Massenlauf mit Fortschritt und Fehlerliste; jeder neue Link macht ältere Links des Kontos ungültig (FR-8)

**Given** ein einzelner Gast mit offenem Link
**When** ich im ⋯-Menü „Neuen Link senden“ wähle
**Then** gilt das Verhalten aus Story 3.1 (FR-31)

## Epic 4: Homepage & Anlässe: Gäste sehen, was sie erwartet

Öffentliche Homepage mit Namen, Datum und Countdown, ohne Ort. Nach dem Login kommen auf derselben Seite die Kurzvorstellung des Brautpaars und die Info-Karten zu Apéro, Hochzeit und Ferien dazu, in vier Sprachen. „Gäste-Seite“ und `/gast` meinen ab hier diese gemeinsame Seite für eingeloggte Gäste (Entscheid Peter, 2026-12-23).

### Story 4.1: Öffentliche Homepage mit Countdown

Als Besucher ohne Login,
möchte ich auf der Homepage sehen, dass Jana und Claudio heiraten und wann,
damit ich mich einstimmen und von dort einloggen kann, ohne dass Orte öffentlich werden.

**Acceptance Criteria:**

**Given** ich bin nicht eingeloggt
**When** ich die Startseite der App aufrufe (vor Go-live `/produktion/` hinter dem Gate, danach `/`)
**Then** sehe ich die Namen „Jana & Claudio“, das Datum „Samstag, 7. August 2027“ im Format meiner Sprache, einen Countdown und den Button „Anmelden“ (FR-1, UX-DR40)
**And** die Seite, ihr `<title>` und ihre Meta-Angaben enthalten keine Ortsangaben (Trinkhalle, Matten, Interlaken, Hünegg, Toskana); ein Test prüft das für alle vier Sprachen (FR-1)
**And** die Kurzvorstellung des Brautpaars ist ohne Login nicht sichtbar (FR-51)

**Given** ich bin als Gast eingeloggt (Entscheid Peter, 2026-12-23: eine gemeinsame Seite statt Homepage und getrennter Gäste-Seite)
**When** ich die Startseite öffne
**Then** sehe ich oben dieselbe Seite wie ohne Login und darunter nur die Bereiche meiner Rollen, dazu Navigation und „Abmelden“ statt „Anmelden“; ein Konto ohne Rolle sieht statt der Bereiche den Hinweis aus Story 3.3 (FR-12)
**And** der Server liefert die Bereiche nur an berechtigte Konten aus; ohne Login steht im HTML nichts davon (FR-13)
**And** Gäste landen nach Login und Passwort-Setzen auf der Startseite, der Admin weiterhin auf `/admin`
**And** bisherige Adressen funktionieren weiter: `/gast` führt auf die Startseite, `/gast/{bereich}` auf den Bereich darin; ohne Login zuerst zum Login, ohne Rolle 403

**Given** der Countdown
**When** die Seite offen ist
**Then** zählt er Tage, Stunden, Minuten und Sekunden bis zum Ziel in `Europe/Zurich`; am Tag selbst erscheint „Heute ist unser grosser Tag!“, danach „Wir haben Ja gesagt.“ (UX-DR12, AR-7)
**And** das Skript liegt in einer eigenen Datei und bekommt seine Daten über `data-*`-Attribute (CSP ohne Inline-Script) (AR-31)
**And** ohne JavaScript steht das Datum trotzdem lesbar da; bei `prefers-reduced-motion` aktualisiert er nur minütlich (UX-DR39)
**And** die Zielzeit (00:00 wie der Platzhalter oder 14:00 wie V1) ist (offen); sie ist konfigurierbar und steht vorerst auf 00:00

**Given** ein Link auf die Homepage wird geteilt
**When** ein Messenger die Vorschau lädt
**Then** gibt es Open-Graph-Angaben mit Titel und Bild ohne Ortsbezug (offen: welches Foto)

**Given** ein Handy über Mobilfunk
**When** die Homepage lädt
**Then** lädt sie in unter 3 Sekunden: Hero als ein verkleinertes Bild statt Slider, nur benötigte Schriftschnitte (NFR-12, UX-DR8)
**And** messbar gemacht über ein Gewichtsbudget für den ersten Seitenaufruf (Grenze in der Story festgelegt und begründet), das ein Test im Build prüft; vor dem Go-live macht Peter einmal einen Lighthouse-Lauf mit gedrosselter Verbindung von Hand
**And** das Aussehen (Hero, Countdown-Band) ist vorläufiges Design gemäss V1

### Story 4.2: Begrüssung und Kurzvorstellung des Brautpaars

Als eingeloggter Gast,
möchte ich auf der Startseite persönlich begrüsst werden und das Brautpaar kurz kennenlernen,
damit sich die Einladung persönlich anfühlt.

**Acceptance Criteria:**

**Given** ich bin als Gast mit mindestens einer Rolle eingeloggt
**When** ich die Startseite öffne (gemeinsame Seite, Story 4.1)
**Then** zeigt der Hero eine Begrüssung, die Namen, das Datum und den Countdown (gleiche Logik wie Story 4.1) (UX-DR8, UX-DR12)
**And** die persönliche Anrede mit dem Haushaltsnamen ist (offen) und wird vorerst umgesetzt
**And** die Sektion „Brautpaar“ zeigt zwei Porträts mit Rolle, Name und kurzem Text zu Braut und Bräutigam (FR-51, UX-DR13)

**Given** ein eingeloggtes Konto ohne jede Rolle
**When** es die Startseite öffnet
**Then** erscheint die Sektion „Brautpaar“ nicht (FR-51)

**Given** die Texte der Kurzvorstellung
**When** ich die Sprache wechsle
**Then** erscheinen sie in DE, FR, IT oder EN aus den Message-Bundles; die DE-Texte folgen V1 in Schweizer Schreibweise mit „wir“/„ihr“ (AR-23, NFR-15, UX-DR40)
**And** die endgültigen Texte und Fotos liefern Jana und Claudio (offen); bis dahin werden die Texte aus V1 und Platzhalterbilder verwendet
**And** Porträts erhalten die leichte Sepia-Bildbehandlung über das Theme (UX-DR4); die Gestaltung ist vorläufig

### Story 4.3: Info-Karten zu Apéro, Hochzeit und Ferien

Als Gast,
möchte ich zu jedem Anlass, zu dem ich eingeladen bin, Ort, Zeit und die wichtigsten Hinweise sehen,
damit ich weiss, wann ich wo sein muss.

**Acceptance Criteria:**

**Given** ich habe die Rolle APERO
**When** ich die Sektion „Apéro“ öffne
**Then** zeigt eine Info-Karte Datum, Ort (Schloss Hünegg), Adresse, ein kurzes Programm mit Zeiten und wenige Zusatzhinweise gemäss Prototyp V1 (FR-14, UX-DR14)
**And** analog zeigt die Sektion „Hochzeit“ (Rolle HOCHZEIT) die Trinkhalle Matten und die Sektion „Ferien“ (Rolle FERIEN) eine Faktenliste (Zeitraum, Unterkunft, Anreise) zur Toskana (FR-14, UX-DR14)
**And** jede Sektion hat eine Überschrift mit Eyebrow (z. B. „zum Anstossen“, „das Fest“, „danach geht’s weiter“) (UX-DR14, UX-DR40)

**Given** eine Info-Karte
**When** ich „Karte öffnen“ wähle
**Then** öffnet sich ein externer Kartendienst in einem neuen Tab (offen: Google Maps wie V1); auf der Seite selbst wird keine Karte eines Drittanbieters eingebettet (NFR-17)

**Given** die Anlasstexte
**When** ich die Sprache wechsle
**Then** stehen sie in allen vier Sprachen in den Message-Bundles; Datum und Zeiten sind im Format der Sprache mit 24-h-Zeit (FR-14, AR-23, UX-DR40)
**And** die FR/IT/EN-Fassungen der V1-Texte prüft Peter vor dem Go-live (offen)
**And** die Texte sind bewusst knapp; es gibt keine Pflege im Admin-Bereich (FR-14)

**Given** ich habe eine Rolle nicht
**When** die Gäste-Seite gerendert wird
**Then** ist die entsprechende Info-Karte nicht im HTML enthalten (FR-12, FR-13)
**And** der Button „Jetzt antworten“ kommt erst mit Epic 5 dazu
**And** Layout (Foto plus Karte, Zickzack ab `lg`) ist vorläufiges Design; die Karten sind auf dem Handy einspaltig voll nutzbar (NFR-6, UX-DR9)

## Epic 5: Rückmeldung: Gäste sagen zu oder ab, Peter behält den Überblick

Gäste geben ihre Rückmeldung bis zum Anmeldeschluss und ändern sie bei Bedarf, mit Bestätigungsmails. Peter setzt den Anmeldeschluss, sieht die sortierbare Rückmeldungsliste und sendet Reminder.

### Story 5.1: Anmeldeschluss setzen und anzeigen

Als Peter (Administrator),
möchte ich den gemeinsamen Anmeldeschluss für alle drei Anlässe setzen und ändern,
damit die Gäste wissen, bis wann sie antworten müssen, und die App die Frist durchsetzt.

**Acceptance Criteria:**

**Given** die Datenhaltung
**When** diese Story umgesetzt ist
**Then** besitzt `rueckmeldung` den Anmeldeschluss als Einstellung (portable Flyway-Migration, `@Version`); gespeichert wird ein Zeitpunkt in UTC, die Frist gilt bis zum Ende des gewählten Tages in `Europe/Zurich` (AR-5, AR-6, AR-7)
**And** ein Service liefert „Anmeldeschluss vorbei: ja/nein“ und „noch n Tage“; ein Test prüft die Grenze um Mitternacht, auch bei Sommerzeit (AR-7)

**Given** ich öffne als Admin „Einstellungen“
**When** die Karte „Anmeldeschluss“ erscheint
**Then** sehe ich das aktuelle Datum (oder „noch nicht gesetzt“) und „noch n Tage“ und kann ein neues Datum speichern (FR-34, UX-DR37)
**And** liegt das neue Datum in der Vergangenheit, verlangt ein Dialog die Bestätigung „Rückmeldungen werden sofort gesperrt“ (UX-DR37)
**And** eine Flash-Meldung bestätigt das Speichern; die übrigen Karten der Einstellungen kommen mit Epic 8 (offen: Gestaltung der Seite)

**Given** ein Gast mit mindestens einer der Rollen APERO, HOCHZEIT oder FERIEN
**When** er `/gast` öffnet
**Then** zeigt der Hero den Anmeldeschluss gut sichtbar im Datumsformat seiner Sprache (FR-16, UJ-1)
**And** ist noch kein Anmeldeschluss gesetzt, entfällt die Angabe, und die Rückmeldung bleibt offen
**And** der Rollenmatrix-Test deckt die neuen Routen ab (NFR-3)

### Story 5.2: Rückmeldung abgeben und ändern

Als Gast,
möchte ich für alle Anlässe, zu denen ich eingeladen bin, in einem Dialog zu- oder absagen,
damit das Brautpaar weiss, mit wie vielen Personen es rechnen kann.

**Acceptance Criteria:**

**Given** die Datenhaltung
**When** diese Story umgesetzt ist
**Then** besitzt `rueckmeldung` eine Tabelle pro Haushalt (`konto_id`, Personenzahl, Bemerkung, Zeitpunkt) und eine Antwort pro Anlass (Enum `Anlass`, Zu-/Absage); Zugriff auf Konten nur über IDs und den `zugang`-Service (AR-2, AR-3)

**Given** ich habe mindestens eine der Rollen APERO, HOCHZEIT oder FERIEN und noch nicht geantwortet
**When** ich die Sektion „Rückmeldung“ öffne
**Then** zeigt die Karte pro berechtigtem Anlass einen grauen Statusbalken, die Pille „Noch keine Antwort“ und die Wahl „Ja, gerne“ / „Leider nicht“ (FR-16, FR-17, UX-DR16)
**And** Anlässe ohne Rolle erscheinen nicht, auch nicht im HTML (FR-12, FR-17)
**And** ohne eine dieser drei Rollen gibt es keine Sektion „Rückmeldung“, und ein direkter Aufruf führt zur 403-Seite (FR-13)

**Given** ich fülle den Dialog aus
**When** ich „Antwort senden“ tippe
**Then** werden die Antworten pro Anlass, **eine** Personenzahl 1–10 für den Haushalt und die optionale Bemerkung (max. 500 Zeichen, Hinweis „z. B. andere Personenzahl je Anlass, Allergien“) gespeichert, per POST mit CSRF und Post/Redirect/Get (FR-17, UX-DR16, UX-DR38)
**And** ich sehe „Danke! Eure Antwort ist gespeichert.“ und pro Anlass einen grünen bzw. roten Balken; der Button heisst jetzt „Antwort ändern“ (UX-DR16, UX-DR19)
**And** sind alle Anlässe abgesagt, ist die Personenzahl ausgeblendet und wird nicht verlangt (UX-DR16)
**And** ungültige Eingaben (Personenzahl ausserhalb 1–10, Bemerkung zu lang) erscheinen als Fehler am Feld; die Eingaben bleiben erhalten (UX-DR38)
**And** ob Teil-Antworten (nur ein Anlass beantwortet) erlaubt sind, ist (offen); vorerst muss jeder berechtigte Anlass beantwortet sein

**Given** ich habe bereits geantwortet und der Anmeldeschluss ist nicht vorbei
**When** ich „Antwort ändern“ wähle und neu speichere
**Then** wird die Rückmeldung überschrieben, auch von Zu- auf Absage, beliebig oft (FR-18)
**And** gleichzeitige Änderungen aus zwei Browsern führen zu einer verständlichen Konfliktmeldung statt eines stillen Überschreibens (AR-6)

**Given** eine Info-Karte aus Story 4.3
**When** ich „Jetzt antworten“ tippe
**Then** scrollt die Seite zur Sektion „Rückmeldung“ (ohne weiches Scrollen bei `prefers-reduced-motion`) (UX-DR14, UX-DR39)

**Given** der Admin löscht einen Haushalt
**When** das Event `KontoWirdGeloescht` eintrifft
**Then** löscht `rueckmeldung` die Rückmeldung dieses Kontos (AR-2)
**And** sendet der Admin in der Gästeansicht ab, wird die Rückmeldung an seinem Konto gespeichert und funktioniert wie bei einem Gast, inkl. Bestätigungsmails (Story 3.3)
**And** Texte in vier Sprachen, „ihr“-Anrede; die Gestaltung der Karte ist vorläufig (AR-23, UX-DR40)

### Story 5.3: Rückmeldung nach dem Anmeldeschluss sperren

Als Gast,
möchte ich nach dem Anmeldeschluss meine Angaben weiterhin sehen und wissen, wie ich etwas ändern kann,
damit ich nicht vor einem toten Formular stehe.

**Acceptance Criteria:**

**Given** der Anmeldeschluss ist vorbei (Ende des Tages in `Europe/Zurich`)
**When** ich die Sektion „Rückmeldung“ öffne
**Then** sehe ich meine Angaben read-only ohne „Antwort ändern“ und den Hinweis „Meldet euch direkt bei uns“ als `guest-alert` (FR-19, UX-DR16, UX-DR19)
**And** habe ich nie geantwortet, sehe ich „Keine Antwort abgegeben“ mit demselben Hinweis

**Given** der Anmeldeschluss ist vorbei
**When** ein POST auf die Rückmeldung eintrifft (z. B. aus einem offenen Tab)
**Then** lehnt der Service ihn ab, nichts wird gespeichert, und ich sehe den Hinweis statt eines Fehlers (FR-19)
**And** die Prüfung liegt im Service, nicht nur im Template (AD-21)

**Given** Peter verschiebt den Anmeldeschluss in die Zukunft
**When** ich die Seite neu lade
**Then** ist die Rückmeldung wieder änderbar (FR-34)
**And** die Wunschliste ist vom Anmeldeschluss nicht betroffen (FR-22)

### Story 5.4: Bestätigungsmails bei jeder Rückmeldung

Als Gast und als Peter,
möchte ich bei jeder Rückmeldung und jeder Änderung eine kurze Mail erhalten,
damit der Gast eine Bestätigung hat und Peter ohne Nachschauen informiert ist.

**Acceptance Criteria:**

**Given** ein Gast speichert eine Rückmeldung oder ändert sie
**When** die Transaktion erfolgreich ist
**Then** entstehen zwei EINZEL-Aufträge über den `versand`-Service: einer an den Gast in seiner Profilsprache, einer an die Admin-Adresse auf Deutsch (FR-20, AR-8)
**And** die Mails enthalten nur Anlass, Zu-/Absage und Anzahl Personen, keine Bemerkung und keine weiteren Details (FR-20, NFR-4)
**And** die Aufträge werden erst nach dem Commit erzeugt; schlägt das Speichern fehl, geht keine Mail raus

**Given** der Mailversand
**When** eine Bestätigungsmail fehlschlägt
**Then** bleibt die Rückmeldung gespeichert, der Auftrag ist `fehlgeschlagen` und in der Outbox sichtbar; es gibt keinen automatischen Retry (AR-12)
**And** nach dem Versand ist der Mailinhalt geleert (AR-11)
**And** die Mailtexte liegen in vier Sprachen in den Message-Bundles; das Mail-Layout ist vorläufig (AR-23, UX-DR41)

### Story 5.5: Rückmeldungen-Liste für den Admin

Als Peter (Administrator),
möchte ich alle Zu- und Absagen sortiert und gefiltert sehen,
damit ich jederzeit weiss, wer kommt, wie viele Personen es sind und wer noch fehlt.

**Acceptance Criteria:**

**Given** ich öffne „Rückmeldungen“
**When** Rückmeldungen vorhanden sind
**Then** zeigt die Liste die Spalten Name · Vorname · Anlass · Status (Chip „Zusage“ / „Absage“ / „Keine Rückmeldung“) · Pers. · Bemerkung · Datum, eine Zeile pro Haushalt und Anlass (FR-43, UX-DR33, UX-DR21)
**And** Name, Vorname und Anlass sind serverseitig sortierbar, zweiter Klick kehrt um (FR-43, UX-DR20)
**And** die Anlass-Tabs Alle · Apéro · Hochzeit · Ferien und der Status-Filter Alle · Zusage · Absage · Keine Rückmeldung wirken per URL-Parameter, mit Trefferzahl (UX-DR20, UX-DR33)
**And** „Keine Rückmeldung“ listet Haushalte mit der Rolle des Anlasses, aber ohne Antwort (FR-32)

**Given** ein Filter ohne Treffer
**When** die Liste leer ist
**Then** steht „Keine Haushalte in diesem Filter.“ mit „Filter zurücksetzen“; bei „Keine Rückmeldung“ ohne Treffer „Alle Haushalte haben geantwortet.“ (UX-DR29)

**Given** die Gäste-Liste aus Epic 2
**When** ich sie öffne
**Then** zeigt sie die Spalte „Rückmeldung x/y beantwortet“ (y = Anzahl Anlass-Rollen); ein Klick führt auf die Rückmeldungen, gefiltert auf diesen Haushalt (UX-DR30)
**And** `gaeste` holt die Zahlen über den `rueckmeldung`-Service als DTO, nicht über dessen Repository (AR-2)

**Given** die Liste
**When** der Rollenmatrix-Test läuft
**Then** ist `/admin/rueckmeldungen` nur für ADMINISTRATOR erreichbar (NFR-3)
**And** Spaltenbreiten, Chips und Tabellenlayout sind vorläufiges Design

### Story 5.6: Reminder an Gäste ohne Rückmeldung

Als Peter (Administrator),
möchte ich Gäste ohne Rückmeldung einzeln oder gesammelt erinnern und sehen, wann ich das zuletzt getan habe,
damit möglichst alle antworten, ohne dass ich jemanden zu oft anschreibe.

**Acceptance Criteria:**

**Given** die Rückmeldungen-Liste
**When** ich sie ansehe
**Then** zeigt die Spalte „Letzter Reminder“ pro Haushalt das Datum des letzten erfolgreich gesendeten Reminders oder „–“ (FR-32, UX-DR33)
**And** das Datum wird erst gesetzt, wenn der Auftrag `gesendet` ist (offen: so umgesetzt, wie EXPERIENCE annimmt)

**Given** der Filter „Keine Rückmeldung“ hat Treffer
**When** ich „Reminder an alle ohne Rückmeldung“ wähle
**Then** öffnet sich die Versandvorschau (wie Story 3.6) mit genau diesen Haushalten, Etappen, Dauer, Mailvorschau pro Sprache und „Testmail an mich“ (FR-32, UX-DR26, UX-DR32)
**And** nach Bestätigung läuft ein Massenlauf mit Fortschritt, Fehlerliste, Abbrechen und „An die offenen n Empfänger senden“ (Stories 3.6 und 3.7) (AR-8, AR-12)
**And** ohne Empfänger ist der Button deaktiviert mit „Niemand ohne Rückmeldung.“ (UX-DR32)
**And** es gibt keine Obergrenze für Reminder (FR-32)

**Given** eine Zeile ohne Rückmeldung
**When** ich „Reminder senden“ wähle und bestätige
**Then** entsteht ein EINZEL-Auftrag ohne Etappen, und ich sehe „Reminder an Familie Brunner gesendet.“; ein Fehler erscheint direkt als Alert (UX-DR32)

**Given** die Reminder-Mail
**When** der Gast sie erhält
**Then** enthält sie in seiner Profilsprache eine Erinnerung, den Anmeldeschluss und einen Link zur Homepage, keinen Magic Link (UX-DR41)
**And** der Mailtext ist vorläufig und liegt in vier Sprachen in den Message-Bundles (AR-23)
**And** nach dem Anmeldeschluss sind die Reminder-Buttons deaktiviert mit Begründung (offen)

## Epic 6: Wunschliste: Gäste reservieren Geschenke, Peter pflegt die Liste

Peter erfasst Geschenke mit Textbausteinen, automatischem Icon und korrigierbarer DeepL-Übersetzung. Gäste reservieren verbindlich ohne Überbuchung; Peter sieht Reservationen pro Gast und kann sie aufheben.

### Story 6.1: Geschenke erfassen, bearbeiten und löschen mit Übersetzung

Als Peter (Administrator),
möchte ich Geschenke auf Deutsch erfassen und die Übersetzungen in FR, IT und EN vor dem Speichern prüfen,
damit die Wunschliste in allen vier Sprachen korrekt ist, ohne dass ich alles selbst übersetzen muss.

**Acceptance Criteria:**

**Given** die Datenhaltung
**When** diese Story umgesetzt ist
**Then** besitzt `wunschliste` die Tabelle `Geschenk` mit Titel und Text in vier Sprachen, Icon, Anzahl gesamt und dem einzigen Bestandszähler `verfuegbar` mit DB-`CHECK (verfuegbar >= 0)` und `@Version` (AR-6, AR-5)
**And** die Schnittstelle `Uebersetzer` liegt in `common`; der DeepL-Free-Adapter ist austauschbar, der API-Schlüssel kommt nur aus Env/Secret, im Test läuft ein Dummy (AR-24, AR-22)
**And** an DeepL gehen nur die Geschenktexte, keine Personendaten (NFR-5)

**Given** ich öffne als Admin „Wunschliste“ ohne Geschenke
**When** die Seite erscheint
**Then** steht „Noch keine Geschenke. Erfasse das erste.“ mit „+ Geschenk“ (UX-DR29)

**Given** ich klicke „+ Geschenk“
**When** sich das Formular öffnet
**Then** gebe ich Titel, Text auf Deutsch und Anzahl (≥ 1) ein; mit „Übersetzen“ erscheinen FR, IT, EN als bearbeitbare Zeilen mit Chip „auto“, der bei Handkorrektur zu „bearbeitet“ wechselt (FR-36, UX-DR28)
**And** gespeichert wird nur mit allen vier Sprachen; ist DeepL nicht erreichbar, bleiben die Felder leer, und ein Hinweis verlangt die Eingabe von Hand (AR-24, UX-DR28)
**And** der Hinweis „Deutscher Text geändert – neu übersetzen?“ ist (offen)
**And** Titel plus Beschreibung statt nur Text ist (offen); vorerst gibt es beide Felder
**And** das Formular erscheint als Seitenpanel neben der Liste (darunter Offcanvas) mit Rückfrage bei ungespeicherten Änderungen; die Darstellung ist vorläufig (UX-DR24)

**Given** ein bestehendes Geschenk
**When** ich es bearbeite und die Anzahl ändere
**Then** passt der Service `verfuegbar` um die Differenz an; eine Anzahl unter der bereits reservierten Menge wird abgelehnt mit „Bereits 2 reserviert – Anzahl mindestens 2.“ (FR-36, AR-6, UX-DR34)
**And** gleichzeitige Änderungen führen zu einer Konfliktmeldung (AR-6)

**Given** ein Geschenk
**When** ich es lösche
**Then** nennt der Dialog das Geschenk; nach Bestätigung ist es gelöscht (FR-36, UX-DR23)
**And** die Sidebar zeigt die Anzahl Geschenke; der Rollenmatrix-Test deckt die neuen Routen ab (UX-DR5, NFR-3)

### Story 6.2: Textbausteine und automatisches Icon

Als Peter (Administrator),
möchte ich beim Erfassen einen Textbaustein pro Kategorie wählen und ein passendes Icon vorgeschlagen bekommen,
damit die Wunschliste schnell entsteht und einheitlich aussieht.

**Acceptance Criteria:**

**Given** das Geschenk-Formular
**When** ich eine Kategorie wähle (Pillen)
**Then** wird der feste deutsche Textbaustein der Kategorie in den Text eingefügt; ich kann ihn frei anpassen, danach gilt die Übersetzung aus Story 6.1 (FR-37, UX-DR28)
**And** der Baustein überschreibt nur ein leeres oder unverändertes Feld (offen)
**And** die Liste der Kategorien und Bausteine liefert Peter (offen); bis dahin gibt es wenige Platzhalter-Bausteine in einer Konfigurationsdatei, nicht im Code verstreut

**Given** ich gebe einen Titel oder Text ein
**When** ein Wort aus den mehrsprachigen Stichwortlisten vorkommt
**Then** ist das passende Icon aus der festen Auswahl vorausgewählt mit dem Hinweis „Vorgeschlagen wegen Stichwort ‚Kaffee‘“; ohne Treffer gilt das Fallback-Icon „gift“ (FR-38, UX-DR28)
**And** die Zuordnung ist reine Stichwortsuche ohne KI; ein Unit-Test prüft Treffer, Fallback und Gross-/Kleinschreibung (FR-38)
**And** ich kann per Klick ein anderes Icon wählen; die gewählte Auswahl wird gespeichert (FR-38)

**Given** die Icons
**When** sie dargestellt werden
**Then** sind sie eine feste Inline-SVG-Auswahl aus V1, eingefärbt über Theme-Variablen (UX-DR28, AD-21)

### Story 6.3: Wunschliste ansehen und Geschenke verbindlich reservieren

Als Gast mit Rolle WUNSCHLISTE,
möchte ich verfügbare Geschenke sehen, mehrere auswählen und verbindlich reservieren,
damit niemand dasselbe Geschenk doppelt kauft.

**Acceptance Criteria:**

**Given** ich habe die Rolle WUNSCHLISTE
**When** ich die Sektion „Wünsche“ öffne
**Then** sehe ich die verfügbaren Geschenke mit Icon, Titel, Text in meiner Sprache und „noch n verfügbar“; vollständig vergebene erscheinen nicht, und niemand sieht, wer was reserviert hat (FR-21, UX-DR17)
**And** ohne Rolle WUNSCHLISTE gibt es die Sektion nicht, ein direkter Aufruf führt zur 403-Seite (FR-12, FR-13)
**And** sind alle Geschenke vergeben, steht „Alle Wünsche sind vergeben – danke! Das grösste Geschenk ist, dass ihr mit uns feiert.“ (UX-DR17)
**And** die Wunschliste ist unabhängig vom Anmeldeschluss offen (FR-22)

**Given** die Liste
**When** ich Geschenke antippe
**Then** werden sie mit Häkchen ausgewählt bzw. wieder abgewählt; ab einer Auswahl haftet unten eine Leiste „n Geschenke ausgewählt“ mit „Verbindlich reservieren“ (FR-22, UX-DR17)
**And** ohne JavaScript funktioniert die Auswahl als normales Formular (Checkboxen, POST) (UX-DR38)

**Given** eine Auswahl
**When** ich „Verbindlich reservieren“ wähle
**Then** listet ein Bestätigungsdialog die Geschenke und sagt „Danach könnt ihr die Reservation nicht mehr selbst zurücknehmen.“ (UX-DR17)
**And** nach Bestätigung wird pro gewähltem Geschenk ein Stück reserviert und `verfuegbar` um eins reduziert, in einer Transaktion (FR-23, AR-6)

**Given** ein gewähltes Geschenk wurde inzwischen vergeben
**When** ich bestätige
**Then** wird nichts reserviert; der Hinweis „Während ihr ausgewählt habt, wurde ‚Kaffeemaschine‘ vergeben.“ erscheint, und die Auswahl ohne dieses Geschenk bleibt stehen (FR-23, AR-6, UX-DR17)
**And** alles-oder-nichts ist (offen) und wird vorerst so umgesetzt
**And** reserviert der Admin in der Gästeansicht zum Testen, hängt die Reservation an seinem Konto; sie reduziert `verfuegbar` wie jede andere (Story 3.3)

**Given** viele Gäste bestätigen gleichzeitig dasselbe Geschenk
**When** der Paralleltest gegen MariaDB **und** PostgreSQL läuft
**Then** fällt `verfuegbar` nie unter null, und die Summe der Reservationen entspricht genau der Anzahl gesamt minus `verfuegbar` (FR-23, S3, AR-6)
**And** Karten und Auswahlleiste sind vorläufiges Design; Texte in vier Sprachen mit „ihr“-Anrede (UX-DR40)

### Story 6.4: Eigene Reservationen und Bestätigungsmail

Als Gast,
möchte ich meine reservierten Geschenke sehen und eine Bestätigung per Mail erhalten,
damit ich weiss, was ich mitbringe.

**Acceptance Criteria:**

**Given** ich habe Geschenke reserviert
**When** ich die Sektion „Wünsche“ öffne
**Then** zeigt der Bereich „Eure Reservationen“ meine Geschenke mit grünem Rahmen und „✓ Von euch reserviert“ (FR-25, UX-DR17)
**And** es gibt keine Aktion zum Zurücknehmen, nur den Hinweis „Zurücknehmen? Meldet euch bei uns.“ (FR-25)

**Given** eine erfolgreiche Reservation
**When** die Transaktion abgeschlossen ist
**Then** entstehen zwei EINZEL-Aufträge: an den Gast in seiner Profilsprache und an die Admin-Adresse auf Deutsch; sie nennen nur die Geschenke (FR-24, NFR-4, AR-8)
**And** die Aufträge entstehen erst nach dem Commit; ein Mailfehler macht die Reservation nicht rückgängig und ist in der Outbox sichtbar (AR-12)
**And** die Mailtexte liegen in vier Sprachen vor; das Mail-Layout ist vorläufig (AR-23, UX-DR41)

### Story 6.5: Reservationen im Admin sehen und aufheben

Als Peter (Administrator),
möchte ich die ganze Wunschliste mit Reservationsstand sehen, auch pro Gast, und Reservationen aufheben,
damit ich den Überblick habe und Gästen helfen kann, die sich umentschieden haben.

**Acceptance Criteria:**

**Given** ich öffne „Wunschliste“
**When** die Ansicht „Geschenke“ aktiv ist
**Then** zeigt die Liste Icon, Titel, Text, „Reserviert x / y“ und Status „offen“ / „teilweise“ / „vergeben“, offene und vergebene Geschenke (FR-39, UX-DR34, UX-DR21)

**Given** der Umschalter „Pro Gast“
**When** ich ihn wähle
**Then** sehe ich pro Haushalt seine reservierten Geschenke (FR-40, UX-DR34)
**And** die Haushaltsnamen holt `wunschliste` über den `gaeste`-Service als DTO (AR-2)

**Given** eine Reservation
**When** ich „Reservation aufheben“ wähle und den Dialog bestätige („Die Kaffeemaschine wird wieder für alle Gäste sichtbar.“)
**Then** ist die Reservation gelöscht, `verfuegbar` um eins erhöht, und das Geschenk erscheint wieder bei den Gästen (FR-41, AR-6, UX-DR23)
**And** es wird keine Mail versendet (offen)

**Given** der Admin löscht einen Haushalt mit Reservationen
**When** das Event `KontoWirdGeloescht` eintrifft
**Then** hebt `wunschliste` dessen Reservationen auf und erhöht `verfuegbar` entsprechend (AR-2)
**And** der Löschdialog in der Gäste-Liste nennt diese Folge (UX-DR23)
**And** wird ein Geschenk mit Reservationen gelöscht (Story 6.1), warnt der Dialog, dass die Reservationen entfallen, und sie werden mitgelöscht (UX-DR23)
**And** der Rollenmatrix-Test deckt die neuen Routen ab; das Layout der Ansichten ist vorläufig (NFR-3)

## Epic 7: Fotos & Galerie: Gäste schauen Fotos mit Wow-Effekt

Peter lädt Fotos pro Anlass hoch (JPG, PNG, HEIC, verkleinert) und löscht sie; Gäste blättern auf dem Handy per Wischen durch die PhotoSwipe-Galerie. Wird erst nach dem Fest gebraucht (M5), ist aber unabhängig von Epic 8 und 9.

### Story 7.1: Fotos pro Anlass hochladen

Als Peter (Administrator),
möchte ich viele Fotos auf einmal pro Anlass hochladen, auch HEIC vom iPhone,
damit die Gäste nach dem Fest schnell ihre Fotos sehen.

**Acceptance Criteria:**

**Given** die Datenhaltung
**When** diese Story umgesetzt ist
**Then** besitzt `fotos` eine Tabelle mit Metadaten (Anlass, UUID-Dateiname, Breite/Höhe für Kachel und Vollbild, Upload-Zeitpunkt); die Dateien liegen im Volume `/data`, nicht in der DB (AR-14)
**And** temporäre Uploads liegen in `/data/tmp` und werden nach der Verarbeitung entfernt (AR-14)

**Given** ich öffne „Fotos“
**When** die Seite erscheint
**Then** gibt es Tabs Apéro · Hochzeit · Ferien mit Fotozähler und eine Dropzone „Fotos hierher ziehen oder auswählen“ mit Mehrfachauswahl (FR-42, UX-DR35)
**And** ohne Fotos füllt die Dropzone die Fläche mit „Noch keine Fotos für den Apéro.“ (UX-DR29)

**Given** ich wähle mehrere Dateien
**When** der Upload läuft
**Then** zeigt eine Liste pro Datei den Fortschritt; jede Datei ist ein eigener Request (AR-14, UX-DR35)
**And** nur JPG, PNG und HEIC bis 20 MB werden angenommen; andere Dateien werden mit Grund abgelehnt („zu gross“, „Format nicht unterstützt“), die übrigen laufen weiter (FR-42)
**And** das 20-MB-Limit gilt in Spring Multipart und im Tomcat-Connector (kein Proxy davor); `docs/betrieb.md` nennt die Werte (AR-14, AR-33)
**And** die Prüfung erfolgt anhand des Dateiinhalts, nicht nur der Endung

**Given** eine angenommene Datei
**When** sie verarbeitet wird
**Then** entstehen eine verkleinerte Kachel und ein verkleinertes Vollbild, HEIC wird umgewandelt, die Ausrichtung (EXIF-Orientation) ist korrekt, und Breite/Höhe werden gespeichert (AR-15)
**And** die ausgelieferten Versionen enthalten keine EXIF-/GPS-Daten (offen: Vorschlag aus Datenschutzsicht)
**And** die Bildbibliothek wird in dieser Story gewählt und im Code begründet; braucht sie `fontconfig` + `ttf-dejavu`, kommen diese in das Runtime-Image, und der Image-Build bleibt grün (AR-15, AR-27)
**And** ob das Original aufbewahrt wird, ist (offen); vorerst nicht

### Story 7.2: Fotos löschen

Als Peter (Administrator),
möchte ich einzelne Fotos löschen,
damit unpassende oder doppelte Bilder aus der Galerie verschwinden.

**Acceptance Criteria:**

**Given** ein Tab mit Fotos
**When** ich ihn öffne
**Then** sehe ich ein Raster der Vorschaubilder; es gibt keine Sortierung und keine Bildtexte (UX-DR35)

**Given** ein Foto
**When** ich „Löschen“ wähle und den Dialog bestätige
**Then** sind Metadaten und alle Dateien (Kachel, Vollbild) gelöscht, und das Foto erscheint bei den Gästen nicht mehr (FR-42, UX-DR23)
**And** schlägt das Löschen einer Datei fehl, bleibt kein verwaister DB-Eintrag zurück, und der Fehler wird ohne Personendaten geloggt
**And** der Rollenmatrix-Test deckt Upload- und Löschrouten ab (nur ADMINISTRATOR); Aktionen sind POST mit CSRF (NFR-3, UX-DR38)

### Story 7.3: Galerie pro Anlass mit geschützter Auslieferung

Als Gast,
möchte ich in jedem Anlass, zu dem ich eingeladen bin, die Fotos als Übersicht sehen,
damit ich die Erinnerungen an das Fest durchschauen kann.

**Acceptance Criteria:**

**Given** ich habe die Rolle des Anlasses und es gibt Fotos
**When** ich die Sektion öffne
**Then** zeigt die Galerie quadratische Kacheln (lazy, unscharfer Platzhalter in fester 1:1-Box, kein Layoutsprung): 2 Spalten auf dem Handy, 3 ab 768 px, 4 ab 992 px (FR-15, UX-DR15)
**And** gibt es keine Fotos, ist der Galerie-Block ausgeblendet (offen)
**And** eine grössere erste Kachel ab `md` ist (offen) und vorläufiges Design

**Given** eine Bilddatei
**When** sie angefordert wird
**Then** liefert sie nur der `fotos`-Controller nach Rollenprüfung über den zentralen Berechtigungs-Service aus, mit `Cache-Control: private`; es gibt keinen Resource-Handler auf `/data` (AR-14, AR-17)
**And** ohne Rolle des Anlasses, anonym oder mit erratener UUID erhält man 403 bzw. 404; der Rollenmatrix-Test prüft das (FR-13, NFR-3)
**And** Bilder haben den Alt-Text „Foto n von m – Apéro“ (UX-DR39)

### Story 7.4: Vollbild und Wischen mit PhotoSwipe

Als Gast,
möchte ich ein Foto antippen und im Vollbild durch die Fotos wischen,
damit die Galerie auf dem Handy einen Wow-Effekt hat.

**Acceptance Criteria:**

**Given** die Galerie eines Anlasses
**When** ich eine Kachel antippe
**Then** öffnet PhotoSwipe v5 das Vollbild mit Zoom aus der Kachel; ich kann wischen (nur innerhalb dieses Anlasses), per Pinch zoomen und per Ziehen schliessen; ein Zähler zeigt „n / m“ (FR-15, UX-DR15)
**And** der PhotoSwipe-Kern wird erst beim ersten Tippen nachgeladen; er ist selbst ausgeliefert und läuft ohne Inline-Script unter der CSP, Daten kommen über `data-*`-Attribute (UX-DR15, AR-31, NFR-17)
**And** ohne JavaScript öffnet ein Tippen das Vollbild als normalen Link (UX-DR38)

**Given** das Vollbild
**When** ich es mit Tastatur oder Screenreader bediene
**Then** ist es ein Dialog (`role="dialog"`, `aria-modal`) mit Fokusfalle und Fokus-Rückgabe; Pfeiltasten blättern, Esc schliesst (UX-DR39)
**And** bei `prefers-reduced-motion` gibt es keine Zoom-Animation (UX-DR39)
**And** Download- und Teilen-Buttons gibt es nicht (offen); die Gestaltung von Kacheln und Lightbox ist vorläufig

## Epic 8: Übersicht & Go-live: Peter sieht auf einen Blick, was zu tun ist, und schaltet live

Dashboard mit Kennzahlen pro Anlass und „Was ist zu tun?“, Testdaten-Reset, Let's-Encrypt-Zertifikat per ACME, Umstellung auf Go-live (Kontextpfad `/`, Gate aus, 301 von `/produktion`) und Betriebsdokumentation für Release und Rollback.

### Story 8.1: Admin-Übersicht mit Kennzahlen

Als Peter (Administrator),
möchte ich nach dem Login auf einen Blick sehen, wie viele zugesagt, abgesagt oder noch nicht geantwortet haben und wie die Wunschliste steht,
damit ich nicht jede Liste einzeln öffnen muss.

**Acceptance Criteria:**

**Given** ich öffne `/admin`
**When** Daten vorhanden sind
**Then** zeigt pro Anlass (Apéro · Hochzeit · Ferien) eine Kachel die Zusagen als Hauptzahl in Personen sowie einen gestapelten Balken in Haushalten (Zusage / Absage / offen) mit Legende (FR-44, UX-DR27)
**And** eine Kachel Wunschliste zeigt reservierte von gesamt Geschenken; eine Kennzahl zeigt die nicht eingelösten Links (FR-44)
**And** der Untertitel nennt den Anmeldeschluss und „noch n Tage“ (FR-44, FR-34)
**And** die ganze Kachel verlinkt auf die Rückmeldungen mit vorgewähltem Anlass bzw. auf die Wunschliste (offen) (UX-DR27)

**Given** der Bereich `dashboard`
**When** er die Zahlen ermittelt
**Then** holt er sie nur über die Services von `rueckmeldung`, `wunschliste` und `gaeste`/`zugang` als DTOs und besitzt keine eigenen Tabellen (AR-2)
**And** ein Test prüft die Zahlen mit einem festen Datenbestand (z. B. Haushalt mit 3 Personen zählt 3 Personen, aber 1 Haushalt)

**Given** noch keine Gäste
**When** ich die Übersicht öffne
**Then** zeigen die Kacheln 0 und einen Hinweis mit Link zu „Gäste“ statt leerer Balken (UX-DR29)
**And** Reihenfolge, Farben und Balkendarstellung sind vorläufiges Design; die Farben kommen aus Theme-Variablen (AD-21)

### Story 8.2: „Was ist zu tun?“ mit Direktaktionen

Als Peter (Administrator),
möchte ich auf der Übersicht die anstehenden Aufgaben mit einem Klick starten,
damit ich nichts vergesse und schnell handeln kann.

**Acceptance Criteria:**

**Given** die Übersicht
**When** es offene Aufgaben gibt
**Then** listet „Was ist zu tun?“ nur Einträge mit Zahl > 0, z. B. „12 Gäste noch nicht eingeladen“, „14 Haushalte ohne Rückmeldung“, „9 Haushalte haben ihren Link noch nicht eingelöst (3 abgelaufen)“, „2 Mails fehlgeschlagen“ (UX-DR27)
**And** jede Direktaktion öffnet immer zuerst die passende Vorschau (Einladungen senden, Reminder, Neue Links, Fehlerliste), nie direkt einen Versand (UX-DR27, UX-DR32)
**And** gibt es nichts zu tun, steht ein kurzer Satz statt einer leeren Liste (UX-DR29)

**Given** ein laufender Massenlauf
**When** ich die Übersicht öffne
**Then** bleibt der Hinweis mit Link zum Fortschritt aus Story 3.6 sichtbar
**And** die Liste „Letzte Aktivitäten“ ist nicht Teil dieser Story; sie hat keine FR-Grundlage und ist in der Architektur zurückgestellt (UX-DR27, offen)

### Story 8.3: Testdaten zurücksetzen

Als Peter (Administrator),
möchte ich vor dem Go-live alle Testdaten mit einer Aktion löschen,
damit die echten Gäste in einer sauberen App starten und mein Admin-Konto erhalten bleibt.

**Acceptance Criteria:**

**Given** die App läuft im Vorschau-Modus (Gate aktiv)
**When** ich „Einstellungen“ öffne
**Then** gibt es die Karte „Testdaten zurücksetzen“ als Gefahrenzone; sie listet, was gelöscht wird (Gäste, Rückmeldungen, Reservationen, Fotos, Geschenke), und dass das Admin-Konto bleibt (FR-49, UX-DR37)
**And** im Go-live-Modus ist die Karte nicht sichtbar, und die Route lehnt Anfragen ab (FR-49)

**Given** die Karte
**When** ich „ZURÜCKSETZEN“ eintippe und bestätige
**Then** löscht jeder Bereich seine eigenen Daten über seinen Service (z. B. ausgelöst durch ein Event), ohne fremde Tabellen anzufassen; `fotos` löscht zusätzlich alle Dateien in `/data` (FR-49, AR-2, AR-14, AR-36)
**And** auch die Outbox-Aufträge und alle Gast-Konten werden gelöscht; das Admin-Konto aus der Konfiguration und der Anmeldeschluss bleiben (FR-49, FR-50)
**And** auch Test-Rückmeldungen und -Reservationen, die der Admin über die Gästeansicht abgesendet hat, werden gelöscht (Story 3.3)
**And** während eines laufenden Massenlaufs ist das Zurücksetzen gesperrt mit Begründung
**And** ein Integrationstest gegen beide Datenbanken prüft, dass danach nur noch das Admin-Konto existiert und `/data` leer ist

**Given** die Karte „Status“ in den Einstellungen
**When** ich sie ansehe
**Then** zeigt sie read-only „Vorschau-Modus aktiv“ bzw. „Go-live“ und ob das Versand-Konto erreichbar ist; einen Go-live-Schalter gibt es nicht (FR-48, UX-DR37)
**And** die Gestaltung der Einstellungen ist vorläufig

### Story 8.4: Let's-Encrypt-Zertifikat per ACME in der App

Als Peter (Betreiber),
möchte ich, dass die App ihr Let's-Encrypt-Zertifikat selbst holt und erneuert,
damit die NAS ohne Handarbeit per HTTPS erreichbar bleibt (NFR-1).

**Hinweis:** Router-Port 80 zeigt heute auf einen bestehenden Apache-Server. Zu Beginn der Story wird entschieden, wie die Challenge die App erreicht: Port 80 direkt auf einen ACME-Port der App, Weiterleitung von `/.well-known/acme-challenge/` durch den Apache an die App, oder DNS-01. Bis dahin liegt das Zertifikat von Hand in `/data/tls/` (Story 1.5).

**Acceptance Criteria:**

**Given** ACME ist per Env aktiv, Domain und Kontakt-E-Mail sind konfiguriert, und der gewählte Challenge-Weg ist eingerichtet
**When** die App startet und kein gültiges Zertifikat in `/data/tls/` liegt
**Then** legt sie einen ACME-Kontoschlüssel in `/data/tls/` an (einmalig, wiederverwendet), besteht die Challenge und schreibt `fullchain.pem` und `privkey.pem` nach `/data/tls/`
**And** der HTTPS-Port übernimmt das neue Zertifikat ohne Neustart (Reload aus Story 1.5)
**And** bei HTTP-01 beantwortet der ACME-Port der App nur `/.well-known/acme-challenge/**`; alles andere leitet er per 301 auf die HTTPS-Adresse um

**Given** ein Zertifikat läuft in weniger als 30 Tagen ab
**When** die tägliche Prüfung läuft
**Then** erneuert die App es; schlägt das fehl, bleibt das alte Zertifikat aktiv, ein WARN-Log nennt Grund und Ablaufdatum, und die App versucht es später erneut
**And** unter 14 Tagen Restlaufzeit schreibt die App bei jeder Prüfung ein WARN-Log

**Given** die Konfiguration
**When** ich teste
**Then** kann ich den Let's-Encrypt-Staging-Server per Env wählen; ACME ist lokal und in Tests standardmässig aus
**And** ein Test tauscht die PEM-Dateien im Ordner und prüft, dass der HTTPS-Port danach das neue Zertifikat zeigt
**And** Logs enthalten keine privaten Schlüssel
**And** `docs/betrieb.md` beschreibt den gewählten Challenge-Weg (Router bzw. Apache bzw. DNS), Env-Werte, Staging-Test und was bei einem Fehler zu tun ist

### Story 8.5: Go-live per Umkonfiguration

Als Peter (Betreiber),
möchte ich die App ohne Code-Änderung von der Vorschau unter `/produktion` auf `/` umschalten,
damit alle Besucher die Homepage sehen und alte Links weiter funktionieren.

**Acceptance Criteria:**

**Given** die Konfiguration Go-live (Kontextpfad `/`, Gate aus)
**When** die App startet
**Then** erscheint unter `/` die Homepage der App statt des Platzhalters ohne Vorschau-Login, Login und Rollen funktionieren unverändert (FR-48, FR-47)
**And** Aufrufe von `/produktion/**` werden mit 301 auf denselben Pfad ohne Präfix umgeleitet, inkl. Query-String (AR-20)
**And** Magic Links und Mail-Links verwenden die konfigurierte Basis-URL ohne Präfix (AR-20)
**And** ein Test startet die App im Go-live-Modus und prüft Homepage, 301 und Login

**Given** die Betriebsanleitung `docs/betrieb.md`
**When** ich den Go-live durchführe
**Then** beschreibt sie Schritt für Schritt: Testdaten zurücksetzen, DB-Dump, Env umstellen (Kontextpfad `/`, Gate aus, HSTS an), Platzhalter-Container stoppen, Router-Freigabe 8085 schliessen, Prüfliste danach unter `https://janaundclaudio.andreses.ch:8086` (FR-48, AR-32)
**And** HSTS ist erst nach dem Stoppen des Platzhalters aktiv; ein Test prüft, dass der HSTS-Header nur mit dem Go-live-Schalter gesendet wird (NFR-16)
**And** sie beschreibt den Rückweg auf die Vorschau sowie Release und Rollback (vorheriges Image plus Restore, Flyway nur vorwärts) (AR-32)
**And** sie beschreibt die tägliche Sicherung von MariaDB und `/data` über die Synology (NFR-11, AR-32)
**And** sie beschreibt die manuelle Löschung von App, Datenbank und `/data` spätestens 6 Monate nach dem Fest (NFR-5, M6)

## Epic 9: Rundmail: Peter schreibt allen Gästen ausgewählter Rollen

Peter schreibt einen deutschen Text, lässt ihn übersetzen, korrigiert ihn und versendet ihn in Etappen in der Sprache jedes Gastes; der Text wird nicht gespeichert. Wird erst nach dem Fest gebraucht (M5).

### Story 9.1: Rundmail verfassen, übersetzen und prüfen

Als Peter (Administrator),
möchte ich Betreff und Text auf Deutsch schreiben, übersetzen lassen und die Fassungen pro Sprache prüfen,
damit jeder Gast eine korrekte Mail in seiner Sprache bekommt.

**Acceptance Criteria:**

**Given** ich öffne „Rundmail“
**When** die Seite erscheint
**Then** wähle ich die Empfänger über Rollen-Pillen APERO · HOCHZEIT · FERIEN · WUNSCHLISTE (Mehrfachwahl = Vereinigung, jeder Haushalt nur einmal) mit Live-Zähler „34 Haushalte“ (FR-33, UX-DR36)
**And** gesperrte Konten erhalten keine Rundmail (offen)
**And** im Kopf steht „Der Text wird nicht gespeichert.“, beim Text der Hinweis „Bitte keine Personendaten in den Text – er geht an den Übersetzungsdienst“ (FR-33, NFR-5, UX-DR36)

**Given** Betreff und Text auf Deutsch
**When** ich „Übersetzen“ wähle
**Then** erscheinen über den `Uebersetzer` aus Epic 6 je eine Übersetzungszeile für Betreff und Text in FR, IT, EN mit Chip „auto“ / „bearbeitet“ (FR-33, AR-24, UX-DR28)
**And** ist DeepL nicht erreichbar, bleiben die Felder leer mit dem Hinweis zur Handeingabe; senden lässt sich erst mit allen vier Sprachen (AR-24)
**And** dass auch der Betreff übersetzt wird, ist (offen) und wird vorerst so umgesetzt

**Given** alle vier Fassungen
**When** ich die Vorschau ansehe
**Then** schalten Sprach-Pillen mit Empfängerzahl die Mailvorschau um; „Testmail an mich“ sendet sofort die gewählte Sprache an die Admin-Adresse (UX-DR26, UX-DR32)

**Given** der Text
**When** ich zwischen den Schritten wechsle
**Then** wird er nur im Formular mitgeführt (POST), nicht in der DB, nicht in der Session über den Request hinaus und nicht im Log (FR-33, AR-11, NFR-14)
**And** verlasse ich die Seite mit eingegebenem Text, fragt der Browser nach (UX-DR36)
**And** der Rollenmatrix-Test deckt die Routen ab; das Layout ist vorläufig (NFR-3)

### Story 9.2: Rundmail in Etappen versenden

Als Peter (Administrator),
möchte ich die Rundmail mit einer Aktion an alle gewählten Haushalte senden,
damit alle Gäste zum Beispiel erfahren, dass die Fotos online sind.

**Acceptance Criteria:**

**Given** die geprüfte Rundmail
**When** ich „Rundmail an 34 Haushalte senden“ wähle und den Dialog bestätige
**Then** entsteht ein Massenlauf mit einem MASSE-Auftrag pro Empfänger, der die fertige Mail in der Sprache des Gastes enthält; der Rundmail-Text selbst wird nirgends sonst gespeichert (FR-33, AR-11, AR-8)
**And** läuft bereits ein anderer Massenlauf, ist der Button mit Begründung deaktiviert (AR-8)

**Given** der Lauf
**When** der Scheduler versendet
**Then** gelten Etappen, Tageskontingent, Fortschrittsansicht, Fehlerliste und Abbrechen aus Stories 3.6 und 3.7 (NFR-18, AR-9, AR-12, UX-DR32)
**And** nach dem Versand ist der Mailinhalt jedes Auftrags geleert (AR-11)
**And** bei abgebrochenen Aufträgen wird der Inhalt ebenfalls geleert; „Erneut senden“ ist nur für fehlgeschlagene Aufträge möglich, solange ihr Inhalt noch vorhanden ist (offen: wie lange der Inhalt fehlgeschlagener Aufträge bleibt)
**And** nach Abschluss steht „Fertig: 33 von 34 gesendet, 1 fehlgeschlagen.“, und das Formular ist leer
**And** ein Test prüft, dass nach Abschluss des Laufs kein Rundmail-Text mehr in der Datenbank steht, ausser in fehlgeschlagenen Aufträgen
