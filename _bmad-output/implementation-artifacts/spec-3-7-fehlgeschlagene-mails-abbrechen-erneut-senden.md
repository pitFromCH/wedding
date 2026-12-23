---
title: 'Story 3.7: Fehlgeschlagene Mails, Abbrechen und erneutes Senden'
type: 'feature'
created: '2026-12-23'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '9f6bc194d41a11e5dc6cb579baf6e17badb9485d'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Peter sieht nach einem Massenlauf nur, wie viele Mails fehlgeschlagen sind, nicht welche und warum. Einen gestarteten Lauf kann er nicht stoppen.

**Approach:** Die Fortschrittsseite bekommt eine Fehlerliste mit „E-Mail korrigieren“ und „Erneut senden“, einen Knopf „Versand abbrechen“ mit Bestätigungsseite und nach dem Lauf „An die offenen n Empfänger senden“, das zur bestehenden Vorschau führt.

**Entscheide (Planung):**
- Bestätigung für „Versand abbrechen“ auf einer eigenen Seite ohne JavaScript, Fokus auf „Zurück“ (wie in 3.6 von Peter entschieden). „Erneut senden“ sendet sofort ohne Rückfrage, wie „Neuen Link senden“.
- Gründe stehen in verständlichem Deutsch: Adresse vom Mailserver abgelehnt, Mailserver nicht erreichbar, Anmeldung am Mailserver fehlgeschlagen, Gast gesperrt, hat schon ein Passwort, schon eingeladen, durch Neustart unterbrochen, sonst „Die Mail konnte nicht gesendet werden“. Nie der Originaltext des Servers, er kann die Adresse enthalten.
- „Erneut senden“ gibt es nur für nicht gesperrte Gäste mit Status „Nicht eingeladen“. Ist der Gast gelöscht, steht „Gelöschter Gast“ ohne Aktionen.
- „E-Mail korrigieren“ öffnet das bestehende Formular; nach dem Speichern geht es zurück zum Fortschritt.
- Ein erneuter Versand zählt weiter zum selben Lauf: Bei Erfolg verschwindet der Eintrag, und die Zahlen stimmen („70 von 70 gesendet“).
- Die Liste gilt für den angezeigten Lauf. Einzelne Mails ausserhalb eines Laufs erscheinen nicht.
- Abbrechen wirkt sofort (Peter): Nur die gerade begonnene Mail geht noch hinaus, auch mitten in einer Etappe.
- „Offene n Empfänger“ (Peter) sind alle nicht gesperrten Gäste mit Status „Nicht eingeladen“, auch seit dem Start neu erfasste; dieselbe Auswahl und Vorschau wie „Einladungen senden“.

## Boundaries & Constraints

**Always:**
- Abbrechen setzt nur offene MASSE-Aufträge dieses Laufs auf `ABGEBROCHEN`; EINZEL-Aufträge und andere Läufe bleiben. Begonnene Mails werden fertig gesendet, nie doppelt. Danach darf ein neuer Lauf starten.
- `FEHLGESCHLAGEN → OFFEN` nur durch „Erneut senden“, als EINZEL, höchstens einmal bei Doppelklick. Kein automatischer Retry.
- Erneutes Senden verändert Etappe, Pause und Reihenfolge eines laufenden Laufs nicht.
- Wer schon eine Einladung bekommen hat, bekommt auf keinem dieser Wege eine zweite.
- Neue Fehler erscheinen ohne Neuladen in der Liste; der Tastaturfokus geht dabei nicht verloren.
- Nur ADMINISTRATOR. Aktionen per POST mit CSRF und Post/Redirect/Get. CSP unverändert. Logs ohne Namen und Adressen.
- Ergebnis nach Abbruch: „Abgebrochen: 30 von 70 gesendet.“ (mit Zahl der Fehlgeschlagenen, falls es welche gibt); nicht fertige Etappen-Kacheln „abgebrochen“.

**Never:**
- Kein Pausieren, kein Rückgängig. Kein Auswerten von Rückläufern (Bounces) aus dem Postfach.
- „Neue Links“ gesammelt senden (3.8), Reminder, Rundmail.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Fehler im Lauf | 1 von 70 abgelehnt | „Fehlgeschlagen (1)“ mit Name, E-Mail, Grund; Lauf geht weiter | – |
| Keine Fehler | Lauf ohne Fehler | keine Liste | – |
| Adresse korrigiert | gespeichert | zurück zum Fortschritt, Liste zeigt die neue Adresse | Formularfehler wie bisher |
| Erneut senden | Gast uneingeladen | Mail sofort an die aktuelle Adresse, Eintrag weg, Zahlen angepasst | – |
| Erneut fehlgeschlagen | SMTP-Fehler | Eintrag bleibt mit neuem Grund | Fehler-Alert |
| Erneut senden veraltet | Gast inzwischen eingeladen, gesperrt, mit Passwort oder gelöscht | keine Mail | Fehler-Alert mit Grund |
| Doppelklick | zwei gleichzeitige POST | eine Mail | – |
| Erneut senden in der Pause | Lauf wartet | Mail geht hinaus, Pause und Etappe unverändert | – |
| Abbrechen | 30 gesendet, 40 offen | Rückfrage mit „40 Empfänger“, danach keine weitere Mail, „Abgebrochen: 30 von 70 gesendet.“ | – |
| Abbrechen in Pause oder bei erreichtem Kontingent | Lauf wartet | wie oben, sofort | – |
| Abbrechen zu spät | Lauf inzwischen fertig | nichts geändert | Hinweis „Der Versand ist schon fertig.“ |
| Abbrechen eines alten Laufs | Bestätigung offen, inzwischen läuft ein neuer | der neue Lauf bleibt unberührt | Hinweis |
| Neustart nach Abbruch | App startet neu | abgebrochene Aufträge bleiben abgebrochen | – |
| Offene Empfänger | Lauf abgebrochen oder mit Fehlern, n > 0 | Knopf „An die offenen n Empfänger senden“ öffnet die Vorschau mit denselben n | – |
| Niemand mehr offen | alle eingeladen | Knopf fehlt | – |

</frozen-after-approval>

## Code Map

- `versand/service/LaufSteuerung.java` -- `naechsterAuftrag` leitet die Etappe aus der Zahl GESENDET + FEHLGESCHLAGEN ab. Falle: Ein erneut gesendeter Auftrag ist kurz OFFEN/IN_VERSAND, die Zahl sinkt, und eine Pause würde übersprungen. `offeneIdsImLauf` filtert die Priorität nicht. Abbrechen und Scheduler ändern `MailLauf` gleichzeitig (`@Version`): kein Fehler für Peter, kein hängender Lauf.
- `versand/repository/{AuftragStatus,MailAuftrag,MailAuftragRepository,MailLauf}` -- neu `ABGEBROCHEN` (Spalte VARCHAR(20)); „abgebrochen“ ergibt sich aus den Aufträgen, keine Migration nötig. Anrede beim Abbruch leeren. Zustandswechsel als bedingtes UPDATE wie `beanspruche`.
- `versand/service/Versand.java` -- `grund(...)` liefert heute Klassennamen; `sendeSofort` für den erneuten Versand. `nachricht` leitet „keine zweite Einladung“ (`nurOhneBisherigenLink`) aus MASSE ab: Für Aufträge eines Laufs muss das auch als EINZEL gelten.
- `versand/service/{Massenversand,Fortschritt}.java`, `versand/web/*`, `templates/versand/fortschritt.html`, `static/js/versand-fortschritt.js` -- Seite, JSON und Skript erweitern. Skript ohne `innerHTML` aus JSON-Texten.
- `versand` kennt weder Namen noch Adressen und darf `gaeste` nicht importieren: Port in `versand` nach dem Muster `LinkErzeuger`, Implementierung in `gaeste` (Name, Adresse, Haushalt-ID, ob einladbar, Zahl der Offenen). Andere Lauftypen folgen (3.8, 5, 9).
- `gaeste/service/Einladungen.java` -- `auswahl()` ist die eine Quelle für „einladbar“; `gaeste/web/EinladungenController` Vorschau unverändert nutzen.
- `gaeste/web/GaesteController.java`, `templates/gaeste/formular.html` -- Rücksprung als feste Kennung, nie eine URL aus dem Request; „Abbrechen“ im Formular ebenso, bleibt über Formularfehler erhalten.
- `templates/gaeste/bestaetigung.html`, `einladungen-bestaetigung.html`, `static/css/admin.css` -- Muster und Tokens. Texte in `admin.properties`.
- `docs/betrieb.md` -- „Release einspielen“ und Restore kennen Aufträge in OFFEN/IN_VERSAND.
- Tests: `versand/MassenversandIT` (beide DBs, stellbare Uhr), `gaeste/EinladungenSeitenIT`, `common/RollenmatrixIT`, `testbasis/`.

## Tasks & Acceptance

**Execution:**
- [x] `versand/repository/`, `versand/service/` -- Status, Abbrechen, erneutes Senden, Gründe, Port, Fortschritt -- Regeln.
- [x] `gaeste/service/`, `gaeste/web/`, `templates/gaeste/formular.html` -- Port-Implementierung, Rücksprung aus dem Formular -- Gästedaten.
- [x] `versand/web/`, `templates/versand/`, `static/`, `admin.properties` -- Fehlerliste, Bestätigung, Knöpfe, Ergebnis -- Oberfläche.
- [x] Tests -- alle Matrix-Zeilen; Abbrechen gegen laufenden Scheduler, Doppelklick und Pause gegen MariaDB und PostgreSQL; Rollenmatrix.

**Acceptance Criteria:**
- Given eine fehlgeschlagene Mail, when Peter die Adresse korrigiert und „Erneut senden“ klickt, then kommt die Einladung an der neuen Adresse an, und der Gast zeigt „Link offen · 14 T.“.
- Given ein abgebrochener Lauf, when Peter über „An die offenen n Empfänger senden“ einen neuen Lauf startet, then bekommt niemand eine zweite Einladung.
- Given ein Gast ohne Admin-Rolle, when er eine der neuen Aktionen aufruft, then erhält er 403.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests, ArchUnit und JaCoCo (≥ 80 %) grün.

## Implementation Notes

- Fortschritt eines Laufs zählt Aufträge, die an der Reihe waren (GESENDET, FEHLGESCHLAGEN oder EINZEL). Die Zahl sinkt beim erneuten Senden nie, darum bleiben Etappe und Pause.
- Takt und Abbrechen sperren den Lauf (`FOR UPDATE`) und laufen nacheinander. Abbrechen übergeht gesperrte Zeilen (`SKIP LOCKED`), sonst wartete es auf MariaDB auf das Ende der laufenden SMTP-Übertragung.
- Ist beim Abbrechen gerade eine Mail unterwegs, endet der Lauf erst danach (Zwischenzustand „Der Versand wird abgebrochen“); bis dahin startet kein neuer Lauf.
- `Versand` sendet eine Mail nach der andern (faire Sperre in der App). Damit ist auch der in 3.6 akzeptierte Rest (zwei genau gleichzeitige Einladungen an denselben Gast) behoben. „Erneut senden“, „Neuen Link senden“ und Testmail warten höchstens `app.versand.warten` auf andere Mails (Sperre und Ausgang zusammen); danach melden sie „noch unterwegs“ (`Ausgang.OFFEN`), und der Scheduler sendet die Mail.
- Port `EinladungsEmpfaenger` (versand), Implementierung `Einladbare` (gaeste), die auch `Einladungen` nutzt. Gründe: `Fehlergrund`; bricht die Verbindung erst beim Senden ab, steht wie beim Neustart dabei, dass die Mail vielleicht trotzdem ankam.
- „Erneut senden“ für einen Auftrag, der im laufenden Lauf noch an die Reihe kommt, sendet nichts (Hinweis).
- Restore in `betrieb.md`: ab 3.7 setzt der Befehl offene Aufträge auf `ABGEBROCHEN`, für ältere Images auf `FEHLGESCHLAGEN`.
- `LaufSteuerung.neuerLauf`: MariaDB meldet gleichzeitige Starts selten als Deadlock (Test aus 3.6 schlug einmal fehl); gilt jetzt auch als „läuft schon“.
- Verifikation: `./mvnw clean verify -DforkCount=3` am 2026-12-23, 668 Tests (nach dem Review), 0 Fehler, 0 übersprungen. Skript und Seiten in Chrome (1200 und 360 px) gegen eine eigene Compose-Umgebung mit Mailpit geprüft, vor den Korrekturen aus dem Review (danach nur die Etappen-Kacheln); Browser-Check durch Peter am 2026-12-23 bestanden.

## Spec Change Log

## Review Triage Log

Durchgang 1 (3 Reviewer und eigene Durchsicht):

| Befund | Quelle | Entscheid |
|---|---|---|
| Erneut senden mit der ID eines noch offenen MASSE-Auftrags umgeht Etappe, Pause und Kontingent | Edge | patch |
| Ausgang nach Ablauf der Wartezeit noch offen, gemeldet wird „nicht gesendet“ | Blind, Edge | patch |
| Sperre `reihe` ohne Zeitgrenze für HTTP-Anfragen | Blind, Edge | patch |
| Verbindungsabbruch während des Sendens gilt als „nicht erreichbar“, die Mail kann aber angekommen sein | Blind | patch |
| „Versand abbrechen“ sichtbar, obwohl nur noch die letzte Mail unterwegs ist | Blind, Edge | patch |
| Rückfrage (GET) nennt einen abgebrochenen Lauf „schon fertig“ | alle, eigen | patch |
| Hinweis bei neuem Lauf nennt den abgebrochenen alten „schon fertig“ | Blind | patch |
| „An die offenen n Empfänger senden“ auch nach fehlerfreiem Lauf (Matrix: nur abgebrochen oder mit Fehlern) | eigen | patch |
| Abgebrochene Kacheln rot statt grau durchgestrichen (DESIGN.md) | eigen | patch |
| Rollback auf ein Image vor 3.7 kennt `ABGEBROCHEN` nicht; Wirkung auf EINZEL nicht erwähnt; Satzbezug beim Neustart | Blind | patch |
| Test: Abbrechen lässt erneut freigegebenen EINZEL-Auftrag desselben Laufs stehen | Gap | patch |
| Test: aus Enums gebaute Textschlüssel | Gap | patch |
| Test: Anker des Skripts auf der Seite | Gap | patch |
| Test: Rücksprung bei vergebener E-Mail und Konflikt | Gap | patch |
| Überlange Zeilen | Blind | patch |
| Automatische Tests für die Fehlerliste im Skript | Blind, Gap | defer (Eintrag aus 3.6 ergänzt) |
| Keine Erfolgsmeldung nach Abbruch | Blind | reject: Ergebnis steht als Hauptzeile auf der Seite |
| Erneutes Senden unterwegs nicht sichtbar | Blind | reject: Sekunden; der offene Ausgang wird neu gemeldet |
| Fehlerliste nur für den neuesten Lauf | Blind | reject: so entschieden |
| Abfrage alle 5 s enthält die ganze Fehlerliste | Blind | reject: kleine Datenmenge, nur Admin |

## Verification

**Commands:**
- `./mvnw clean verify -DforkCount=3` -- expected: BUILD SUCCESS, 0 Fehler, 0 übersprungen (gleiche Tests wie seriell, in 3 parallelen JVMs). Nie zwei Maven-Läufe gleichzeitig im selben Arbeitsordner; während der Arbeit nur betroffene Klassen.

**Manual checks:**
- `docker compose up --build -d` mit kleiner Etappe: Lauf abbrechen, Fehlerliste (Skript) und erneutes Senden in schmalem und breitem Fenster.
