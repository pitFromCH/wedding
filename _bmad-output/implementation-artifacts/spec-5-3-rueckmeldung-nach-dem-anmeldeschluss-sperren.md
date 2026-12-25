---
title: 'Story 5.3: Rückmeldung nach dem Anmeldeschluss sperren'
type: 'feature'
created: '2026-12-25'
status: 'done'
baseline_commit: '892c806300840f0f5439eeb1ead5672f7d496f82'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-5-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Nach dem Anmeldeschluss nimmt die App weiterhin Antworten an. Peter kann sich auf die Zahlen nicht verlassen, und Gäste erfahren nicht, wie sie noch etwas ändern können.

**Approach:** Ist die Frist vorbei, lehnt der Service jede Antwort ab. Die Sektion „Rückmeldung“ zeigt statt des Formulars die gespeicherten Angaben als Text und den Hinweis, sich direkt beim Brautpaar zu melden. Verschiebt Peter die Frist in die Zukunft, ist das Formular wieder da.

## Boundaries & Constraints

**Always:**
- Die Sperre liegt im Service und nutzt die bestehende Fristberechnung (`AnmeldeschlussVerwaltung.stand()`). Sie wird vor der Prüfung der Eingaben und bei jedem Speichern frisch geprüft.
- Nicht gesetzter Anmeldeschluss heisst offen.
- Gesperrt stehen weder Formular noch Knopf oder Eingabefelder im HTML. Zu sehen sind pro eigenem Anlass Name, Statusbalken und Pille, dazu Personenzahl und Bemerkung, sofern vorhanden.
- Hinweis: „Die Anmeldung ist geschlossen. Möchtet ihr etwas ändern? Meldet euch direkt bei uns.“, in vier Sprachen, „ihr“-Anrede.
- Gilt auch für den Admin in der Gästeansicht. Sektion und Navigationspunkt bleiben, ebenso die Angabe des Anmeldeschlusses im Hero.

- „Jetzt antworten“ in den Info-Karten ist nach der Frist ausgeblendet (Entscheid Peter, 2026-12-25).
- Nach einem zu späten Absenden steht im Hinweis einmalig zusätzlich „Eure letzte Eingabe wurde nicht gespeichert.“ (Entscheid Peter, 2026-12-25).

**Never:**
- Keine Ausnahme, mit der der Admin für Gäste antwortet. Keine Mails (5.4), keine Admin-Liste (5.5), keine Änderung an der Wunschliste.
- Keine Telefonnummern oder E-Mail-Adressen im Hinweis. Keine Datenbankmigration.
- Keine Bemerkungen oder Antworten in Logs.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Letzter Tag | 23:59:59 Zürich | Formular offen, Speichern geht | – |
| Frist vorbei, beantwortet | ab 00:00 Zürich, APERO ja, HOCHZEIT nein, 2 Personen, Bemerkung | „Zugesagt“/„Abgesagt“, 2 Personen, Bemerkung mit Zeilenumbrüchen und escaped, Hinweis | – |
| Alles abgesagt | Frist vorbei | keine Personenzahl | – |
| Nie geantwortet | Frist vorbei | „Keine Antwort abgegeben“ und derselbe Hinweis | – |
| Neue Rolle | Frist vorbei, FERIEN kam nach der Antwort dazu | Ferien „Keine Antwort abgegeben“, Rest bleibt | – |
| Später POST | offener Tab, gültige, ungültige oder veraltete Eingaben | nichts gespeichert, Redirect zur Sektion, Hinweis mit Zusatz (nach dem Neuladen ohne); keine Feldfehler, keine Konfliktmeldung | keine Fehlerseite |
| Frist verschoben | neues Datum in der Zukunft | nach dem Neuladen Formular mit gespeichertem Stand, Speichern geht | – |
| Nur WUNSCHLISTE | Frist vorbei | unverändert: keine Sektion, POST 403 | 403 |

</frozen-after-approval>

## Code Map

- `rueckmeldung/service/RueckmeldungVerwaltung.speichern()` -- Sperre als Erstes, vor `pruefe()`. `AnmeldeschlussVerwaltung` liegt im selben Paket und verlangt dieselbe Berechtigung.
- `rueckmeldung/service/RueckmeldungKonfliktException` -- Muster für die neue Ausnahme.
- `inhalte/web/RueckmeldungController` -- Redirect mit Flash. Achtung: Eine kaputte `version` wird heute vor dem Service als Konflikt behandelt.
- `inhalte/web/StartController` -- `anmeldeschlussVorbei` ist schon im Modell; ohne Datum `null`.
- `templates/start.html` ab Zeile 145 (Sektion), 127 und 138 („Jetzt antworten“). Status und Statusbalken: `.gast-antwort*` in `static/css/guest.css`.
- `guest-alert` laut `DESIGN.md`: Papierfläche, 1 px gestrichelter Akzentrahmen; `.gast-meldung` ist die Variante für Erfolg und Fehler.
- `messages*.properties` -- `rueckmeldung.*`; `BundleTest` verlangt gleiche Schlüssel in allen Sprachen.
- Tests: `inhalte/RueckmeldungSeitenIT` (`hinweisMitAnmeldeschlussNurBisDahin` erwartet heute noch Annahme nach der Frist), `rueckmeldung/RueckmeldungIT` (beide DBs), `testbasis/UhrKontext`, `Testdaten.ohneAnmeldeschluss`, `inhalte/StartseiteBrowserIT`.

## Tasks & Acceptance

**Execution:**
- [x] `rueckmeldung/service` -- Ausnahme `RueckmeldungGeschlossenException`; `speichern()` wirft sie nach der Frist vor jeder anderen Prüfung.
- [x] `inhalte/web/RueckmeldungController.java` -- Ausnahme als Redirect zur Sektion; auch bei kaputter Version zählt zuerst die Frist.
- [x] `start.html`, `guest.css` -- gesperrte Ansicht mit Hinweis, „Jetzt antworten“ nur bei offener Frist; Fehler- und Konfliktmeldungen erscheinen dort nicht.
- [x] `messages*.properties` -- Texte in vier Sprachen.
- [x] Tests -- Matrix: Service auf MariaDB und PostgreSQL inkl. Grenze um Mitternacht, Seite, vier Sprachen, Handy im Browser; veralteten Test anpassen.
- [x] `EXPERIENCE.md` -- Zustand „nach Anmeldeschluss“ um „Keine Antwort abgegeben“ und die Entscheide ergänzen.

**Acceptance Criteria:**
- Given ein offenes Formular im Browser, when die Frist abläuft und der Gast absendet, then sieht er seine gespeicherten Angaben und den Hinweis mit Zusatz, und die Datenbank ist unverändert.
- Given ein Handy mit 390 px, when die Sektion in einer der vier Sprachen gesperrt ist, then gibt es kein seitliches Scrollen, auch bei einem langen Wort in der Bemerkung.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests, ArchUnit und JaCoCo ≥ 80 % grün.

## Implementation Notes

- Jeder Fehlschlag im Controller setzt den Flash-Wert `rueckmeldungNichtGespeichert`; gezeigt wird er nur in der gesperrten Ansicht. So stimmt der Hinweis auch, wenn die Frist zwischen Absenden und Anzeige abläuft.
- Wer kurz vor Mitternacht speichert, sieht danach „Danke!“ über der gesperrten Ansicht. Das ist gewollt.
- Für Story 5.4: Nach der Frist wirft `speichern()` immer, auch bei unverändertem Inhalt; es entsteht also keine Mail.

## Spec Change Log

## Review Triage Log

| Prüfer | Fund | Urteil | Weg | Beleg |
|---|---|---|---|---|
| Testlücke | „Nicht gespeichert“ ungeprüft, wenn die Frist zwischen abgelehntem POST und Anzeige abläuft | medium | patch | Alle Tests setzen die Frist vor dem POST; ohne die Flash-Werte bei Fehler und Konflikt fiele kein Test. |
| Testlücke | Frist zwischen POST und Anzeige verschoben: Formular ohne Meldung | low | reject | Stimmt, aber nur in den Millisekunden zwischen POST und Redirect; eine weitere Meldung wäre zusätzliche Logik. |
| Blind | Gleicher Fall: Eingabe ohne Meldung verloren | low | reject | Wie oben. |
| Blind | Fristprüfung nicht in der Schreib-Transaktion | low | reject | Fenster von Millisekunden; die Antwort ging vor Fristende ein. Ganz schliessen liesse es sich nur mit einer Sperre. |
| Blind | „Nicht gespeichert“ bei gleichem Inhalt | low | reject | Nur bei erneutem Absenden nach der Frist; die Angaben stehen direkt darunter. |
| Blind | Zu spät getippte Bemerkung geht verloren | low | reject | Entscheid Peter: Hinweis mit Zusatz. Der Text wäre eine neue Anzeige. |
| Blind | Regel „Frist zuerst“ auf Controller und Template verteilt | low | reject | Verhalten stimmt und ist für die kaputte Version geprüft; der neue Test sichert auch die übrigen Zweige. |
| Blind | „Danke“ über der gesperrten Ansicht ungeprüft | low | patch | Verhalten richtig; ein Fall im selben neuen Test. |
| Blind | `pre-line` fasst Leerzeichen zusammen | low | patch | Widerspricht dem Kommentar; ein Wort. |
| Blind | `role="alert"` beim Laden unzuverlässig | low | reject | Gleiches Muster wie alle Meldungen der App; der Hinweis steht als Text direkt unter dem Titel. |
| Blind | Zu späte Antworten nicht im Log | low | reject | Nicht verlangt; der Gast sieht den Hinweis. |
| Blind | Statuslogik im Template doppelt | low | reject | Zwei kurze Stellen im selben Abschnitt mit anderem Markup; ein Fragment mit Parametern wäre nicht einfacher. |
| Blind | Sprint-Status und Spec verschieden | false | reject | Der Sprint-Status folgt laut Ablauf erst nach dem Review. |
| Blind | Spec fehlt im Diff | false | reject | Absichtlich ausgelassen, damit dieser Prüfer sie nicht sieht; sie gehört in den Commit. |
| Randfall | Frist zwischen POST und Anzeige verschoben | low | reject | Wie oben. |
| Randfall | Frist läuft zwischen Prüfung und Schreiben ab | low | reject | Wie oben. |
| Randfall | Session abgelaufen: nach dem Login fehlt der Zusatz | low | reject | Stimmt, der POST erreicht den Service nicht. Verhalten seit 5.2; der Gast sieht den Hinweis und seine gespeicherten Angaben. |

## Verification

**Commands:**
- `./mvnw clean verify -DforkCount=3` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- `docker compose up --build -d`: als Gast antworten, als Admin die Frist in die Vergangenheit setzen, im offenen Tab absenden, Seite ansehen; Frist wieder in die Zukunft setzen und ändern.
