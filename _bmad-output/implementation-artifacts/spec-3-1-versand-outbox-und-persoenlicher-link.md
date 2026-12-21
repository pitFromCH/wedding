---
title: 'Story 3.1: Versand-Outbox und persönlicher Link für einen einzelnen Gast'
type: 'feature'
created: '2026-12-21'
status: 'ready-for-dev'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Die App kann noch keine Mails versenden. Peter kann einen erfassten Gast nicht einladen. Der Bereich `versand` besteht nur aus leeren Paketen, und `Einladungsstatus` kennt nur `NICHT_EINGELADEN`.

**Approach:** Wir bauen den Bereich `versand` auf: eine Outbox (Aufträge in der DB), einen Service als einzigen Weg für Mails, einen Scheduler und SMTP über Spring Mail. Lokal und in Tests läuft er gegen Mailpit. Im ⋯-Menü der Gäste-Liste kommt „Neuen Link senden“ dazu. Das erzeugt einen EINZEL-Auftrag und versendet ihn sofort im selben Request, damit der Flash den echten Ausgang zeigt. Das Token erzeugt `zugang` erst beim Versand über den Port `LinkErzeuger`. Die Spalte Einladung zeigt den berechneten Status.

**Entscheide (Planung):**
- Kein Bestätigungsschritt, das Menü sendet direkt per POST. Nur bei Status „Nicht eingeladen“, „Link offen“ oder „Link abgelaufen“, nie bei gesperrten Gästen.
- Die Link-Adresse ist `{APP_BASIS_URL}{Kontextpfad}/link/{token}`. Einlösen folgt in Story 3.2, bis dahin führt der Link auf die 404-Seite.
- Der Status wird aus `zugang` berechnet und nicht mehr in `haushalt.einladungsstatus` gepflegt.

## Boundaries & Constraints

**Always:**
- Outbox-Tabelle mit den Feldern `typ`, `lauf_id`, `prioritaet` (EINZEL/MASSE), Status, Empfänger, Sprache und Inhalt. Status `OFFEN → IN_VERSAND → GESENDET | FEHLGESCHLAGEN`. Ein Auftrag geht nur dann auf `IN_VERSAND`, wenn er noch `OFFEN` ist, nie doppelt. Beim Start werden alle `IN_VERSAND`-Aufträge zu `FEHLGESCHLAGEN`. Nach `GESENDET` wird der Inhalt geleert. Es gibt keinen automatischen Retry.
- Der Scheduler versendet offene Aufträge, EINZEL vor MASSE und dann nach Erstellungszeit. Das Intervall ist konfigurierbar.
- Ein Magic-Link-Auftrag speichert kein Token und keinen Link, nur Typ, `konto_id` und den Vornamen für die Anrede. Adresse und Sprache liefert `zugang` beim Versand über `LinkErzeuger`, zusammen mit dem Token. Das Token ist zufällig mit mindestens 256 Bit, gespeichert nur als SHA-256-Hash, 14 Tage gültig und einmal verwendbar. Ein neuer Link macht alle älteren dieses Kontos ungültig.
- Schlägt SMTP fehl, gibt es kein neues Token, die älteren Links bleiben gültig und der Auftrag wird `FEHLGESCHLAGEN`.
- Die Mail ist in der Profilsprache (DE/FR/IT/EN). Absender ist „Jana & Claudio“ mit der konfigurierten Adresse. Inhalt: Anrede mit Vorname, Einladungssatz, Button „Einladung öffnen“ und der Hinweis „14 Tage gültig, nur einmal verwendbar“. Sie wird als HTML mit Text-Alternative versendet, ohne externe Bilder, ohne Orte und ohne Passwörter. Alle Texte kommen aus Message-Keys.
- Die SMTP-Zugangsdaten, die Absenderadresse und die Basis-URL kommen nur aus Env oder Secret.
- Logs enthalten weder Token noch E-Mail-Adresse.
- Nur `versand` verwendet JavaMail bzw. Spring Mail, ArchUnit prüft das. Abhängigkeiten nur `zugang → versand` und `gaeste → versand`, `versand` hängt von keinem anderen Bereich ab.

**Never:**
- Kein Einlösen des Links, keine Passwort-Seite und keine Massenläufe, Etappen oder Kontingente (Stories 3.2 und 3.6).
- Kein Filter-Tab „Link offen“ und keine Änderung, wie Gesperrte im Tab „Nicht eingeladen“ gezählt werden.
- Klartext-Token nie in der DB, im Auftrag oder in Logs.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Einladen | Gast Claire Dubois, FR, nicht eingeladen; „Neuen Link senden“ | Mail in Mailpit (FR, Vorname, Link mit Basis-URL); Flash „Neuer Link an Claire Dubois gesendet.“; Spalte „Link offen · 14 T.“ | – |
| Neuer Link | Link offen; erneut senden | Neue Mail; der alte Token-Hash ist ungültig, nur der neue gültig | – |
| SMTP down | SMTP nicht erreichbar | Fehler-Alert; Auftrag `FEHLGESCHLAGEN`; kein neues Token; ein alter Link bleibt gültig | Fehler geloggt ohne Adresse und Token |
| Abgelaufen | Link vor 15 Tagen erzeugt | Spalte „Link abgelaufen“; Menüpunkt vorhanden | – |
| Gesperrt | Gast gesperrt | Kein Menüpunkt; ein direkter POST sendet nichts und meldet einen Fehler | Fehler-Alert |
| Neustart | Auftrag hängt in `IN_VERSAND` | Nach dem Start `FEHLGESCHLAGEN`, nicht versendet | – |
| Scheduler | `OFFEN`-Aufträge MASSE und EINZEL | EINZEL zuerst gesendet, beide danach `GESENDET` mit leerem Inhalt | – |

</frozen-after-approval>

## Code Map

- `versand/**` -- heute nur `package-info.java`, hier entsteht alles Neue (`repository`: Entity `MailAuftrag` und Repository; `service`: `Versand`, `LinkErzeuger`, Mail-Rendering, Scheduler). `ArchitekturTest.fachbereicheEntsprechenDenPaketen` verlangt pro Bereich mindestens eine Klasse.
- `zugang/repository/Konto.java` -- `passwortHash` ist nullable (null heisst kein Passwort gesetzt), dazu `gesperrt`, `sprache` und `email`. Nicht ändern. Neue Entity mit eigener Tabelle in `zugang/repository`.
- `zugang/service/KontoVerwaltung.java` -- Muster für den Service (DTO `KontoAnsicht`, `fuer(Collection<Long>)` l.147). Hier kommen Link-Status-Abfragen dazu. Die Implementierung von `LinkErzeuger` liegt in `zugang/service`.
- `gaeste/repository/Einladungsstatus.java` + `Haushalt.einladungsstatus` -- das Enum bekommt `LINK_OFFEN`, `LINK_ABGELAUFEN` und `PASSWORT_GESETZT`. Die Spalte bleibt bestehen, wird aber nicht mehr gepflegt.
- `gaeste/service/GaesteVerwaltung.java` -- `liste` (l.170), `angezeigterStatus` (l.231) und `ansicht` (l.243) berechnen den Status aus `zugang`. Neu ist `neuenLinkSenden(id)` → `versand`. Diese Methode liefert den Ausgang und den Namen.
- `gaeste/service/GastAnsicht.java` -- `einladung` (String) bekommt die Resttage für „n T.“.
- `gaeste/web/GaesteController.java` -- neu ist `POST /{id:[0-9]+}/link`, Flash nach dem Muster `ausfuehren` (l.179). Neues Flash-Attribut `fehler`.
- `templates/gaeste/liste.html` -- Fehler-Alert neben dem `meldung`-Alert (l.20); Statuszelle (l.90-95); ⋯-Menü (l.97-115) mit einem POST-Formular inklusive CSRF.
- `admin.properties` -- Keys für Status-Chips (l.57), den Menüpunkt (l.88) und die Meldungen (l.94), nur auf DE.
- `messages*.properties` (4 Sprachen) -- Keys für die Mail. `BundleTest` prüft, dass alle Sprachen dieselben Keys haben. Texte in DE nach dem Mockup: Betreff „Wir heiraten – eure persönliche Einladung“, „Liebe/r {Vorname}“, „Wir freuen uns riesig, euch zu unserer Hochzeit einzuladen! …“, „Herzlich, Jana & Claudio“.
- `templates/mail/` (neu) -- Thymeleaf-Vorlagen für HTML und Text, ohne festen Text.
- `db/migration/V5__versand_und_links.sql` -- Regeln aus `V1`: Sequenzen, BIGINT, TIMESTAMP in UTC, Enums als VARCHAR, Constraints `pk_/uk_/fk_`, portabel für MariaDB und PostgreSQL.
- `pom.xml` -- `spring-boot-starter-mail` neu. Für Tests `axllent/mailpit:v1.34` als `GenericContainer` (Testcontainers ist schon vorhanden).
- `application.yaml` -- `spring.mail.*` aus `SMTP_HOST/PORT/USERNAME/PASSWORD`, dazu `SMTP_AUTH` und `SMTP_STARTTLS` (beide Standard false) und Timeouts. Neu `app.basis-url: ${APP_BASIS_URL:http://127.0.0.1:8086}`, `app.mail.absender: ${MAIL_ABSENDER:hochzeit@localhost}` und `app.versand.intervall`. `.env.example` und `deploy/nas/compose.yaml` um die Keys ergänzen.
- `ArchitekturTest.java` -- neue Regel: `jakarta.mail..` und `org.springframework.mail..` nur aus `..versand..`, mit Fixture unter `archfixture`.
- `testbasis/Testdaten.leereGaeste` -- zuerst Outbox und Links löschen (Reihenfolge der FKs). Neu ist `testbasis/MailpitKontext`.
- `RollenmatrixIT.ROUTEN` (l.83-118) -- die neue Route als `ADMINISTRATOR_SCHREIBEND`.
- `GaesteSeitenIT` (919 Zeilen) -- nicht erweitern. Neue Seitentests kommen in eine eigene Klasse.

## Tasks & Acceptance

**Execution:**
- [ ] `pom.xml`, `application.yaml`, `.env.example`, `deploy/nas/compose.yaml` -- Mail-Starter und Konfiguration -- AR-22.
- [ ] `db/migration/V5__versand_und_links.sql` -- Tabellen für Outbox (`mail_auftrag`) und Magic Links (`magic_link`: `konto_id`-FK, eindeutiger `token_hash`, `erstellt_am`, `gueltig_bis`, `eingeloest_am`, `ungueltig`) -- Datenbasis.
- [ ] `versand/**` -- Entity, Repository, Service `Versand` (Auftrag anlegen, sofort versenden), Port `LinkErzeuger`, Rendering (Thymeleaf, MessageSource nach Sprache), Scheduler mit `@EnableScheduling` und Aufräumen beim Start -- Kern.
- [ ] `zugang/**` -- Entity und Repository für Magic Links, `LinkErzeuger`-Implementierung, Link-Status pro Konto -- AR-10, AR-16.
- [ ] `gaeste/**`, `liste.html`, `admin.properties`, `messages*.properties`, `templates/mail/*` -- Status berechnen, Menüpunkt, POST-Route, Flash mit Erfolg und Fehler, Mailtexte in 4 Sprachen.
- [ ] `ArchitekturTest` + Fixture, `RollenmatrixIT`, `Testdaten`, `MailpitKontext` -- Absicherung.
- [ ] Tests: Service-IT gegen MariaDB und PostgreSQL (Outbox-Übergänge, Reihenfolge, Aufräumen beim Neustart, Token-Hash, Ersetzen, Fehlerpfad mit nicht erreichbarem SMTP oder einem Stub-`JavaMailSender`). Seiten-IT über echtes HTTP mit Mailpit (`/api/v1/messages`): Mail in FR mit Link, Flash und Spalte. Unit-Tests für die Resttage „n T.“.

**Acceptance Criteria:**
- Given eine versendete Mail, when ich sie in Mailpit ansehe, then hat sie HTML und Text-Teil, Absender „Jana & Claudio“, einen Link auf `{Basis-URL}/produktion/link/…` und keine externen Bilder.
- Given die Logs eines Versands, then erscheinen weder Token noch Empfänger-Adresse darin.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests grün, JaCoCo liegt bei mindestens 80 % und ArchUnit ist grün, inklusive der neuen Mail-Regel.

## Implementation Notes

## Spec Change Log

## Review Triage Log

## Design Notes

Sofortversand ohne Rennen gegen den Scheduler. `Versand.sendeSofort(auftragId)` und der Scheduler nutzen denselben Ablauf:

1. **Auftrag beanspruchen:** in einer eigenen Transaktion `UPDATE … SET status='IN_VERSAND' WHERE id=? AND status='OFFEN'`. Kommt 0 zurück, hat jemand anderes den Auftrag schon.
2. **Token erzeugen und senden:** in einer zweiten Transaktion das Token erzeugen (ältere Links ungültig machen), SMTP senden und den Auftrag auf `GESENDET` setzen, Inhalt leer.
3. **Bei Fehler:** Wirft SMTP eine Exception, rollt die zweite Transaktion zurück. Damit gibt es kein neues Token, und die alten Links bleiben gültig. Eine dritte Transaktion setzt den Auftrag auf `FEHLGESCHLAGEN`.

`LinkErzeuger` liegt in `versand` und kennt nur `konto_id`. Er liefert Token und Ablaufzeit, oder einen Fehler, wenn das Konto gesperrt oder gelöscht ist. Er liefert dazu die aktuelle Adresse und die Sprache des Kontos. Den Vornamen für die Anrede trägt `gaeste` beim Anlegen ein, weil nur `gaeste` den Namen kennt. Der Vorname wird mit dem Inhalt nach dem Versand geleert.

Resttage für „n T.“ = `ceil((gueltig_bis − jetzt) / 1 Tag)`, also 14 direkt nach dem Senden.

## Verification

**Commands:**
- `./mvnw clean verify` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- `docker compose up --build -d`, einem Gast „Neuen Link senden“, Mail unter `http://127.0.0.1:8025` prüfen (Sprache, Absender, Link), Spalte „Link offen · 14 T.“.
