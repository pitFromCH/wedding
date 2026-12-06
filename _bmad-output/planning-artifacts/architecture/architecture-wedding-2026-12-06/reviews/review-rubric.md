# Review – Rubric Walker (Good-Spine-Checkliste)

- **Spine:** `../ARCHITECTURE-SPINE.md` (draft, initiative, 2026-12-06)
- **Grundlage:** `.claude/skills/bmad-architecture/references/reviewer-gate.md`, `.memlog.md`, PRD prd-wedding-2026-11-29
- **Modus:** Validate – Spine nicht verändert

## Verdikt

Solider, knapper Spine, der die meisten echten Divergenzpunkte festlegt; vor der Übergabe an Epics/Stories müssen aber ein Widerspruch in der Build-Pipeline (AD-16/AD-3), der unklare Besitz des zentralen Gast/Konto-Modells (AD-2) und das Inhaltsmodell der Outbox (AD-5 vs. AD-7) geklärt werden.

## Checkliste

| Kriterium | Ergebnis |
| --- | --- |
| Echte Divergenzpunkte für die Ebene darunter festgelegt | Grösstenteils ja. Lücken: Besitz Gast/Konto und Fremdreferenzen (F2), Outbox-Inhaltsmodell (F3), URL-Schema der Rollenbereiche (F6), Layout-/Theming-Mechanik (NFR-8, F9) |
| Jede Rule durchsetzbar und verhindert ihre Divergenz | Meist ja (ArchUnit, Testcontainers, `@Version`, Env-Schalter). Schwach: AD-16 (nicht ausführbar, F1), AD-7 "zusätzlich in den Services" (kein Mechanismus, F6), AD-13 (keine Java-Typen/JDBC-Zeitzone, F8), AD-19 "health nur intern" (kein Mechanismus, F4) |
| Nichts unter Deferred lässt zwei Units divergieren | Ja, mit einer Einschränkung: Bildverarbeitung betrifft F3 (Galerie) und F8 (Upload) – beides im Bereich `fotos`, also vertretbar, wenn die F8-Story vor der Galerie-Story liegt. Coverage-Tool "beim Aufsetzen" ok |
| Genannte Technik aktuell | Spring Boot 4.1.x / Java 25 geprüft. Zu prüfen: JUnit-Version unter Boot-4-BOM (F7); `alpine:3.x` ist kein gültiger Tag (F7); MariaDB-Minor nicht fixiert |
| Brownfield ratifiziert | Greenfield; Platzhalter-nginx und Synology-Bestand korrekt übernommen |
| Spec-Abdeckung | F1–F10 gemappt. Nicht oder kaum adressiert: NFR-8 (Theming), NFR-12 (nur deferred), NFR-6, FR-52 (unkritisch) |
| Dimensionen der Altitude entschieden/deferred/offen | Deployment, Infra, Build, Secrets, Backup: entschieden. Lücken im Betriebs-Envelope: Upgrade/Rollback-Ablauf, Log-Rotation, tmpfs-/Upload-Grössen vs. Memory-Limit (F5) |
| Seed minimal | Ja, weitgehend. Kleinere Begründungsprosa in Rules (F10) |

## Findings

### F1 – HIGH – AD-16 / AD-3 / Seed "Build und Auslieferung": Testcontainers im Docker-Build-Stage nicht ausführbar; Build-Werkzeug fehlt

AD-16 und das Build-Diagramm lassen die Tests (inkl. Testcontainers gegen MariaDB und PostgreSQL) in der Build-Stage des Dockerfiles laufen. Innerhalb von `docker build`/`buildx` gibt es keinen Docker-Socket; Testcontainers startet dort nicht. Die erste Story, die das umsetzt, muss die Rule brechen oder umgehen – und jeder löst es anders (DinD, Tests überspringen, Tests nur lokal). Zudem ist das Build-Werkzeug (Maven oder Gradle) nirgends festgelegt, obwohl Quellbaum, Build-Skript und Coverage-Gate davon abhängen.

**Fix:** AD-16 umformulieren: "Das Build-Skript führt zuerst `./mvnw verify` (bzw. Gradle-Äquivalent) auf dem Host aus – JUnit, Testcontainers gegen beide DBs, ArchUnit, Coverage-Gate; nur bei Erfolg folgt `docker buildx build`. Die Dockerfile-Build-Stage paketiert nur (Tests übersprungen) und baut die jlink-Runtime." Build-Werkzeug inkl. Wrapper in den Stack aufnehmen; Seed-Diagramm anpassen. AD-18 klarstellen: `docker compose up --build` läuft ohne Tests (nur lokal).

### F2 – HIGH – AD-2 / AD-1 / Paradigma: Besitz von Gast/Konto/Rollen und Fremdreferenzen nicht festgelegt

`gaeste` hält "Haushalte, Rollen, Import", `zugang` "Login, Magic Link, Sperre". Laut PRD ist der Gast (Haushalt) gleichzeitig das Konto mit E-Mail, Rollen, Sprache, Passwort, Sperre. Welcher Bereich besitzt die Tabelle mit E-Mail/Rollen/Passwort-Hash, ist offen – genau die Entity, die fast jede Story anfasst. Ebenso offen: Dürfen Entities fremder Bereiche per `@ManyToOne` referenziert werden (verstösst gegen "kein Zugriff auf fremde Entities") oder nur per ID? Dürfen DB-Fremdschlüssel bereichsübergreifend existieren? Wer löscht beim Löschen eines Gastes (FR-27) bzw. beim Testdaten-Reset (FR-49) Rückmeldungen, Reservationen, Tokens, Outbox-Zeilen? Ohne Richtung entstehen Zyklen (`gaeste` -> `rueckmeldung` -> `gaeste`).

**Fix:** In AD-2 ergänzen: (a) `gaeste` besitzt Gast/Haushalt inkl. E-Mail, Sprache, Rollen; `zugang` besitzt Passwort-Hash, Token-Hashes, Fehlversuche/Sperre, referenziert per `gastId`. (b) Fremde Entities nur per ID-Feld referenzieren, keine JPA-Assoziation über Bereichsgrenzen; DB-FKs erlaubt. (c) Feste Abhängigkeitsrichtung: `gaeste` ist Basis, hängt von keinem anderen Fachbereich ab (ausser `versand`); bereichsübergreifende Löschung über ein Spring-`ApplicationEvent` (z.B. `GastGeloescht`), auf das jeder Bereich für seine Tabellen reagiert. (d) ArchUnit: `slices().matching("..(*)..").should().beFreeOfCycles()`.

### F3 – HIGH – AD-5 vs. AD-7: Inhaltsmodell der Outbox offen; Klartext-Token in der DB; Doppelversand nach Absturz

AD-5 sagt nur für die Rundmail, dass die Outbox die fertige Mail hält. Für Einladung, Reminder, Bestätigungen ist offen, ob die Outbox gerenderte Mails oder Template-Key + Parameter speichert – zwei Stories werden das verschieden machen. Speichert die Einladung die fertige Mail, liegt der Magic-Link-Token im Klartext in der Outbox, bis die Etappe läuft (bei 10/min und 150 Gästen ca. 15 min) und danach dauerhaft – Widerspruch zu AD-7 "nur gehasht". Zudem: Gültigkeit des Links (FR-8) würde ab Erzeugung statt ab Versand laufen. Und: Absturz zwischen SMTP-Send und Statuswechsel auf `gesendet` führt nach Neustart zu erneutem Versand – AD-5 behauptet, das zu verhindern, die Zustandsmaschine tut es nicht.

**Fix:** In AD-5 festlegen: "Die Outbox speichert Empfänger, Sprache und gerenderten Betreff/Text zum Zeitpunkt der Auftragserzeugung; nach `gesendet`/`abgebrochen` wird der Text geleert. Magic-Link-Mails speichern statt des Tokens nur den Auftragstyp + `gastId`; der Token wird erst beim Versand durch `zugang` erzeugt (nur Hash persistiert) und in den Text eingesetzt; Gültigkeit läuft ab Versand." Für den Doppelversand entweder Zustand `in_versand` einführen (beim Neustart -> `fehlgeschlagen`, Admin entscheidet) oder explizit "at-least-once" akzeptieren und den Prevents-Satz anpassen. Ausserdem: `versand`-Service läuft in der Transaktion des Aufrufers (Auftrag atomar mit der fachlichen Änderung).

### F4 – MEDIUM – AD-19 / AD-6 / AD-8 / AD-14: Sicherheitsregeln ohne Mechanismus

- `/actuator/health` "nur intern": Der DSM-Proxy leitet die ganze Domain an die App; ohne separaten Management-Port ist der Endpunkt öffentlich. **Fix:** `management.server.port` (z.B. 8081) im Container, nicht publiziert; Healthcheck spricht diesen Port.
- AD-6: Nicht festgelegt, dass Fotos nur über einen rollengeprüften Controller ausgeliefert werden. Ein Static-Resource-Mapping auf `/data` würde S4 brechen. **Fix:** Rule ergänzen: "Dateien aus `/data` nur über Controller in `fotos` mit Rollenprüfung pro Anlass; kein Resource-Handler auf `/data`; Dateinamen serverseitig generiert (UUID), nie aus dem Upload."
- AD-8: Schlüssel für das signierte Vorschau-Cookie fehlt in der Secret-Liste von AD-14; wird er beim Start erzeugt, verfällt das 30-Tage-Cookie (FR-46) bei jedem Neustart. **Fix:** Signierschlüssel als Secret in AD-14 aufnehmen.

### F5 – MEDIUM – Betriebs-Envelope: Upgrade/Rollback, Upload-Grössen vs. Memory, Log-Rotation

- Kein Ablauf für Release-Wechsel: Flyway migriert beim Start (implizit), Migrationen sind vorwärts-only, ein Rollback per altem tar scheitert nach einer Schemaänderung. **Fix:** In AD-17/AD-19: "Flyway migriert beim App-Start; vor jedem `docker load` eines neuen Releases manueller DB-Dump (bzw. Synology-Snapshot); Rollback = vorheriges Image + Restore." Alternativ als offene Frage.
- FR-42: mehrere Fotos à 20 MB in einem Request; Multipart-Puffer landen im tmpfs `/tmp`, das gegen das Container-Memory (Annahme 512 MB, offene Frage 2) zählt. **Fix:** `spring.servlet.multipart.max-file-size`/`max-request-size` und tmpfs-Grösse festlegen bzw. Multipart-Location nach `/data/tmp` legen; mit offener Frage 2 verknüpfen.
- Logs nur stdout, aber keine Rotation: Docker `json-file` wächst auf der NAS unbegrenzt. **Fix:** `logging: driver json-file, options max-size/max-file` in der Compose-Definition für die NAS.

### F6 – MEDIUM – AD-7: URL-Schema und Service-Prüfung nicht festgelegt

"Rollen zentral per URL-Bereich" setzt ein URL-Schema voraus, das nirgends steht; jede Story wird eigene Präfixe wählen, und die zentrale Security-Konfiguration driftet. "Zusätzlich in den Services" hat keinen Mechanismus. **Fix:** Konventions-Zeile ergänzen, z.B. `/admin/**` -> ADMINISTRATOR, `/apero/**`, `/hochzeit/**`, `/ferien/**` -> jeweilige Rolle, `/wunschliste/**` -> WUNSCHLISTE, `/rueckmeldung/**` -> eine Anlass-Rolle, öffentlich nur `/`, `/login`, `/link/**`, Impressum/Datenschutz; Service-Prüfung per `@EnableMethodSecurity` + `@PreAuthorize` auf öffentlichen Service-Methoden.

### F7 – LOW – Stack: Versionsangaben prüfen

- Spring Boot 4.x verwaltet JUnit Jupiter 6.x (und Testcontainers 2.x) im BOM; "JUnit 5 (gemäss Spring-Boot-BOM)" ist vermutlich widersprüchlich. **Fix:** "JUnit Jupiter gemäss Spring-Boot-4.1-BOM" ohne Major oder korrekt 6.
- `alpine:3.x` ist kein existierender Tag; gemeint ist `alpine:3`. Analog Hauptlinien-Fixierung explizit als Tag schreiben.
- MariaDB "10": den tatsächlichen Minor der NAS (z.B. 10.11) festhalten und denselben im Testcontainer verwenden; Flyway braucht unter Boot 4 `flyway-mysql` für MariaDB.

### F8 – LOW – AD-13: Rule nicht technisch verankert

**Fix:** "Zeitpunkte als `Instant` (Spalte `TIMESTAMP`), `hibernate.jdbc.time_zone=UTC`; Anmeldeschluss als `LocalDate`, endet 23:59:59 `Europe/Zurich`." Sonst entscheiden Stories unterschiedlich zwischen `LocalDateTime`, `Instant` und Datums-Semantik.

### F9 – LOW – NFR-8 / DESIGN.md: Layout- und Theming-Mechanik nicht festgelegt

Zwei UI-Stacks (Bootstrap Gäste, Tabler Admin) und mehrere Designrunden verlangen eine feste Stelle für Design-Tokens und einen Layout-Mechanismus (Thymeleaf-Fragmente vs. Layout-Dialect). **Fix:** Konvention: "Zwei Basis-Layouts in `common` (`layout/gast`, `layout/admin`) per Thymeleaf-Fragmenten; Farben/Schriften nur als CSS-Custom-Properties in einer Theme-Datei; keine Inline-Styles in Templates."

### F10 – LOW – Seed-Minimalität / Frontmatter

- Begründungsprosa in Rules: AD-9 "damit vor Go-live versandte Links … weiter funktionieren", AD-10 "bewusst nicht stateless", Deferred M6 "keine Architektur-Unterstützung nötig" – kürzbar.
- `binds` im Frontmatter enthält NFR-4, NFR-13 nicht, obwohl AD-2/AD-5/AD-16 sie binden. Ergänzen.
- AD-12: Wer stösst bei Status `ausstehend` die Nachübersetzung an, und was gilt bei der Rundmail (nicht gespeichert) bei Dienstausfall? Einen Satz ergänzen (z.B. "Admin löst Neuübersetzung manuell aus; Rundmail kann bei Ausfall nicht versendet werden").
