---
title: 'Story 3.6: Einladungen in Etappen versenden'
type: 'feature'
created: '2026-12-23'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: 'd1b71163f7a49ad7d4d4e6db4e1b2f812e6efe99'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Peter kann Einladungen heute nur einzeln über „Neuen Link senden“ verschicken. Für rund 70 Haushalte braucht es eine Aktion, die das Mailkontingent einhält und zeigt, wie weit der Versand ist.

**Approach:** Unter „Gäste“ › „Einladungen senden“ sieht Peter eine Vorschau, kann sich eine Testmail schicken und startet nach einer Bestätigung einen Massenlauf. Der bestehende Scheduler versendet ihn in Etappen; eine Fortschrittsseite aktualisiert sich selbst.

**Entscheide (Planung):**
- Vorgaben: Etappe 50 Mails, Pause 1 Minute, Tageskontingent 500 Mails; alle drei per Env änderbar, ungültige Werte brechen den Start ab. Ein Lauf behält die Etappengrösse, mit der er gestartet wurde.
- Zum Tageskontingent zählen alle heute (Europe/Zurich) gesendeten Mails, auch einzelne und Testmails. Angehalten wird nur der Massenlauf; einzelne Mails gehen immer hinaus.
- Dauer in der Vorschau: Pausen zwischen den Etappen plus 1 Sekunde pro Mail, auf Minuten aufgerundet; reicht das Kontingent heute nicht, steht dort, dass der Rest an den Folgetagen hinausgeht.
- „Testmail an mich“ geht an die Adresse des eingeloggten Admins, mit dem Vornamen des Beispielempfängers. Es entsteht dafür nie ein echter Link.
- Die Fortschrittsseite zeigt den laufenden, sonst den letzten Lauf. Sie gehört zu `versand`, damit spätere Massenmails sie mitbenutzen.
- Gesperrte Gäste (Peter) bekommen keine Einladung; die Vorschau nennt ihre Zahl. Der Filter „Nicht eingeladen“ zählt sie weiterhin mit.
- Bestätigung (Peter) auf einer eigenen Seite ohne JavaScript wie beim Sperren und Löschen, nicht als Dialog; Fokus auf „Abbrechen“.
- Mailvorschau (Peter) als einfache Karte mit Absender, Betreff und Text, Knopf ohne Link; das echte Aussehen zeigt die Testmail.
- Der Knopf in der Testmail (Peter) führt auf die Homepage.
- Solange das Vorschau-Gate an ist (Peter), warnen Vorschau und Bestätigung deutlich, dass Gäste mit ihrem Link noch nicht hineinkommen; der Start bleibt möglich.

## Boundaries & Constraints

**Always:**
- Empfänger sind genau die nicht gesperrten Gäste mit Status „Nicht eingeladen“ beim Start. Ein MASSE-Auftrag pro Empfänger; Token, Adresse und Sprache entstehen erst beim Versand.
- Höchstens ein Massenlauf gleichzeitig, auch bei zwei gleichzeitigen Klicks. Lauf und Aufträge entstehen ganz oder gar nicht.
- EINZEL vor MASSE, auch mitten in einer Etappe und während Pause oder Kontingentstopp.
- Pause, Etappe und Kontingent überstehen einen Neustart. Keine Mail geht doppelt hinaus, kein automatischer Retry.
- Vorschau, Start, Testmail, Fortschritt und API nur für ADMINISTRATOR. Admin-Texte nur DE, Mailvorschau in vier Sprachen.
- Kein Inline-Script und kein Inline-Style; die CSP bleibt unverändert. Logs nur mit IDs und Zahlen.

**Never:**
- Fehlerliste, Abbrechen und erneutes Senden (Story 3.7), „Neue Links“ gesammelt (3.8). Kein Pausieren, kein geplanter Versand.
- „Neuen Link senden“ und „Passwort vergessen“ verhalten sich unverändert.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Vorschau | 70 Empfänger | „70 Empfänger“, „2 Etappen à 50“, Dauer, Mail je Sprache mit Empfängerzahl, Knopf „70 Einladungen senden“ | – |
| Ein Empfänger | 1 | Texte in der Einzahl, 1 Etappe | – |
| Keine Empfänger | alle eingeladen | Knopf deaktiviert, „Alle Gäste sind bereits eingeladen.“ | – |
| Nur Gesperrte übrig | 2 gesperrt, sonst alle eingeladen | wie „Keine Empfänger“, dazu „2 gesperrte Gäste sind nicht dabei“ | – |
| Vorschau-Gate an | Vorschau und Bestätigung | Warnung sichtbar, Start möglich; Gate aus: keine Warnung | – |
| Start | bestätigt | Lauf mit einem Auftrag pro Empfänger, weiter zum Fortschritt | – |
| Anzahl geändert | Gast seit der Vorschau dazugekommen oder weggefallen | kein Start, neue Vorschau mit Hinweis | Fehler-Alert |
| Lauf aktiv | Vorschau oder zweiter Start | Knopf deaktiviert mit Begründung und Link zum Fortschritt; POST startet nichts | Fehler-Alert |
| Etappe fertig | 50 von 70 verarbeitet | Pause, danach die restlichen 20 | – |
| Kontingent erreicht | 500 Mails heute | Lauf wartet bis 00:00 Europe/Zurich, Fortschritt sagt es | – |
| Einzelmail | während Lauf oder Pause | geht als Nächstes hinaus | – |
| Neustart | mitten im Lauf | offene Aufträge laufen weiter, Pause bleibt | Auftrag in Versand wird `FEHLGESCHLAGEN` |
| Gast inzwischen gesperrt, gelöscht oder mit Passwort | vor seiner Mail | keine Mail, Lauf geht weiter | zählt als fehlgeschlagen |
| Mail schlägt fehl | SMTP-Fehler | zählt als verarbeitet, Gast bleibt „Nicht eingeladen“ | nächster Lauf nimmt ihn wieder auf |
| Fertig | 69 gesendet, 1 fehlgeschlagen | „Fertig: 69 von 70 gesendet, 1 fehlgeschlagen.“, kein Nachladen mehr | – |
| Testmail schlägt fehl | SMTP-Fehler | Vorschau bleibt | Fehler-Alert |
| Session abgelaufen | Fortschrittsseite offen | Seite lädt neu und führt zum Login | – |

</frozen-after-approval>

## Code Map

- `versand/service/Versand.java` -- `sendeOffene` wählt jeden Auftrag einzeln über `offeneIds` (EINZEL zuerst) und ruft `versende`; hier kommen Etappe, Pause und Kontingent dazu. `sende` kennt nur Mails mit Link; die Testmail braucht einen Weg ohne `LinkErzeuger`. `sendeSofort` für die Testmail nutzen. `LAUF_GROESSE` darf Etappen nicht verfälschen.
- `versand/repository/MailAuftrag.java` -- `magicLink(..., Prioritaet, laufId, ...)` nimmt MASSE und Lauf schon an; Spalten `empfaenger`, `sprache`, `anrede` für die Testmail vorhanden (Adresse nach dem Versand leeren). `MailTyp` ist VARCHAR(30).
- `versand/service/MailVorlagen.java`, `VersandEigenschaften.Takt`, `VersandScheduler` -- Texte `mail.link.*`, Konfiguration mit Prüfung wie beim Zeitfenster; `raeumeNachNeustartAuf` bleibt.
- `db/migration/V5__versand_und_links.sql` -- `lauf_id` ohne Tabelle; neu `V7` für den Lauf (Typ, Start, Anzahl, Etappengrösse, frühester Start der nächsten Etappe, Ende), portabel nach den Regeln in `V1__basis.sql`.
- `gaeste/service/GaesteVerwaltung.java` -- `liste`, `linkStaende` für die Empfänger; Vorname aus `Haushalt`, Sprache aus `KontoAnsicht`. Neue Klasse statt weiterem Ausbau. `gaeste/web/GaesteController` als Muster (Flash, PRG); Route `/admin/gaeste/einladungen`.
- `dashboard/web/AdminSeitenController.java`, `templates/admin/platzhalter.html` -- Hinweis auf der Übersicht; `dashboard → versand` ist erlaubt.
- `common/SicherheitsKonfiguration.java` -- `/api/**` ist nur `authenticated()`: Admin-Prüfung per `@PreAuthorize` im Service. Der Scheduler läuft ohne Anmeldung. `common/VorschauEigenschaften.aktiv()`, `common/HochzeitsZiel.ZONE`.
- `templates/gaeste/{liste,bestaetigung}.html`, `static/js/gast-navigation.js`, `static/css/admin.css` -- Kopf-Aktionen, Bestätigung, JS-Stil, Tokens.
- ArchUnit: `versand` importiert keinen Fachbereich, `web` nicht `repository`.
- Tests: `common/RollenmatrixIT` (Routen), `KontextpfadPruefung`, `versand/VersandIT` (beide DBs), `testbasis/{UhrKontext,Mailpit,Testdaten}`, `VersandEigenschaftenTest`.

## Tasks & Acceptance

**Execution:**
- [x] `db/migration/V7__*.sql`, `versand/repository/` -- Lauf und Abfragen (Zahlen je Status, heute gesendet) -- Datenbasis.
- [x] `versand/service/`, `application.yaml`, `.env.example`, `compose.yaml`, `deploy/nas/compose.yaml`, `docs/betrieb.md` -- Lauf starten, Etappen, Pause, Kontingent, Testmail, Fortschritt, Konfiguration -- Versand.
- [x] `gaeste/service/`, `gaeste/web/`, `templates/gaeste/`, `messages.properties` -- Empfänger, Vorschau, Bestätigung, Start, Knopf in der Liste -- Auslösen.
- [x] `versand/web/`, `templates/versand/`, `static/js/`, `static/css/admin.css` -- Fortschrittsseite und JSON unter `/api/versand/**`, Abfrage alle 5 s, `aria-live` nur bei Änderungen, nicht jede Sekunde -- Fortschritt.
- [x] `dashboard/web/`, `templates/admin/` -- Hinweis mit Link während des Laufs -- Übersicht.
- [x] Tests -- Etappen, Pause, Kontingent samt Tageswechsel, Neustart und parallele Starts gegen MariaDB und PostgreSQL mit stellbarer Uhr; HTTP-ITs über alle Matrix-Zeilen mit Mailpit; Rollenmatrix.

**Acceptance Criteria:**
- Given ein laufender Massenlauf, when Peter die Fortschrittsseite offen lässt, then sieht er ohne Neuladen „Etappe x von y“, „n von m gesendet“, Balken, Etappen-Kacheln, „nächste Etappe in m:ss“ und den Hinweis, dass er die Seite schliessen darf.
- Given ein laufender Massenlauf, when Peter die Admin-Übersicht öffnet, then führt ein Hinweis zum Fortschritt; nach dem Ende ist er weg.
- Given ein abgeschlossener Lauf, when Peter die Gäste-Liste öffnet, then zeigen alle erfolgreich Eingeladenen „Link offen · 14 T.“.
- Given ein Gast ohne Admin-Rolle, when er Seite oder API aufruft, then erhält er 403.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests, ArchUnit und JaCoCo (≥ 80 %) grün.

## Implementation Notes

- `V7__massenlauf.sql` (`mail_lauf`): zusätzlich `etappe` (freigegebene Etappe, damit eine Pause einen Absturz übersteht) und `aktiv` (TRUE oder NULL mit eindeutigem Schlüssel: die Datenbank lässt nur einen laufenden Lauf zu).
- `LaufSteuerung` entscheidet vor jeder MASSE-Mail neu über Etappe, Pause und Kontingent; `LAUF_GROESSE` entfällt. MASSE-Aufträge ohne Lauf werden nicht mehr versendet.
- „Anzahl geändert“ vergleicht einen Hash der Empfänger, erkennt also auch einen Tausch bei gleicher Anzahl.
- Admin-Texte stehen in `admin.properties`. Das Polling-Skript ist nur im Browser geprüft (kein JS-Testsetup).
- Nach dem Review: Bekommt ein Gast während des Laufs einzeln einen Link, erhält er keine zweite Einladung; der Auftrag zählt als fehlgeschlagen („Schon eingeladen“). Genau gleichzeitig ausgelöst, könnten beide Mails hinausgehen (akzeptiert).
- Verifikation: `./mvnw clean verify -DforkCount=3` am 2026-12-23, 593 Tests, 0 Fehler, 0 übersprungen. Browser-Check durch Peter am 2026-12-23 bestanden.

## Spec Change Log

## Review Triage Log

| Review | Befund | Urteil | Beleg | Weg |
|---|---|---|---|---|
| blind | Gast bekommt während des Laufs einzeln einen Link, danach nochmals die Einladung | medium | `auswahl()` prüft nur beim Start, `MagicLinks.erzeuge` macht den ersten Link ungültig. Wie „inzwischen gesperrt/gelöscht/mit Passwort“ behandelt: keine Mail, zählt als fehlgeschlagen. | patch P1 |
| blind | Hängender Auftrag `IN_VERSAND` blockiert neue Läufe bis zum Neustart | low | Nur wenn die Datenbank genau beim Speichern des Fehlers ausfällt; ein Neustart behebt es. Hinweis in `betrieb.md`. | patch P2 |
| blind | SMTP-Ausfall lässt den ganzen Lauf fehlschlagen | false | So gewollt: Lauf geht weiter, kein automatischer Retry, der nächste Lauf nimmt alle wieder auf. | verworfen |
| blind | Restore eines Dumps mit offenem Lauf verschickt Einladungen doppelt | medium | Offene Aufträge im Dump versendet der Scheduler nach dem Start erneut; `betrieb.md` sagt nichts dazu. | patch P2 |
| blind | Scheduler-Verdrahtung ungetestet | medium | Alle ITs rufen `sendeOffene()` von Hand; in 3.1 für 3.6 vorgemerkt. | patch P3 |
| blind | Polling-Skript ohne Test, Fehler verschluckt, `fetch` ohne Zeitlimit | medium | Kein JS-Testsetup; Zeitlimit und Trennung der Fehler wären Zusatzlogik ohne gezeigten Fall. | defer; Markup P4 |
| blind | „Alle Gäste sind bereits eingeladen.“ stimmt bei Gesperrten nicht | false | Von Peter freigegeben (Matrix „Nur Gesperrte übrig“), die Zahl der Gesperrten steht daneben. | verworfen |
| blind | Dauer ohne Kontingent-Wartezeit | low | Erst ab 500 Mails; Hinweis auf Folgetage steht direkt darunter, so spezifiziert. | verworfen |
| blind | Bestätigung wiederholt Etappen, Dauer und Gesperrte nicht | low | Die Vorschau davor zeigt alles. | verworfen |
| blind | Fehlgeschlagene Testmail behält Adresse und Vornamen | medium | `fehlgeschlagen()` leert nichts, kein Retry braucht die Daten. | patch P5 |
| blind | Testmail nicht als Test erkennbar | low | Geht nur an den Admin, der sie gerade ausgelöst hat; soll das echte Aussehen zeigen. | verworfen |
| blind | Unklarer Ausgang der Testmail gilt als fehlgeschlagen | low | Nur bei SMTP über 30 s; gleiches Muster wie „Neuen Link senden“. | verworfen |
| blind | Jeder Integritätsfehler gilt als „Lauf aktiv“ | low | Ursache geht verloren; eine Logzeile genügt. | patch P6 |
| blind | Kein Index für die Kontingentabfrage | low | Wenige hundert Aufträge, wie in 3.5. | verworfen |
| blind | Screenreader-Ansage alle 5 s | low | UX-DR39 verlangt die Ansage des Fortschritts; `polite`, nur bei Änderung. | verworfen |
| blind | Kein nächster Schritt nach Fehlern | low | Link zur Gästeliste vorhanden, Fehlerliste und Nachsenden sind Story 3.7. | verworfen |
| blind | Javadoc in `Versand` nicht umbrochen | low | Zeilen weit über der üblichen Breite. | patch P7 |
| edge | Zweite Einladung nach Einzelversand | medium | wie oben | patch P1 |
| edge | `IN_VERSAND` ohne Neustart | low | wie oben | patch P2 |
| edge | SMTP-Ausfall | false | wie oben | verworfen |
| edge | Testmail behält Personendaten | medium | wie oben | patch P5 |
| edge | MariaDB schneidet Sekundenbruchteile der Pause ab | low | Pause höchstens 1 s kürzer. | verworfen |
| edge | Kein vollständiger `switch` über `MailTyp` mehr | medium | Reminder (5) und Rundmail (9) verschickten ohne Anpassung still die Einladung samt Token. | patch P8 |
| gap | Scheduler-Verdrahtung | medium | vorgeprüft | patch P3 |
| gap | Fortschrittsseite: Skript und Markup | medium | vorgeprüft; Skript zusammen mit dem Browser-Testsetup (4.1), Markup jetzt | defer; P4 |
| gap | Env-Schalter bis zur Eigenschaft ungeprüft | medium | vorgeprüft; ein Tippfehler liesse still 500 stehen | patch P9 |
| gap | Kontingent genau am Etappenende ungetestet | medium | vorgeprüft; mit den Vorgaben (500 = 10 × 50) der Normalfall | patch P10 |
| gap | Testmail behält Personendaten | medium | wie oben | patch P5 |

## Verification

**Commands:**
- `./mvnw clean verify` -- expected: BUILD SUCCESS, 0 Fehler, 0 übersprungen
- Schneller, gleiche Tests: `./mvnw clean verify -DforkCount=3` (Testklassen in 3 parallelen JVMs mit eigenen Containern; seriell rund 4 Minuten). Nie zwei Maven-Läufe gleichzeitig im selben Arbeitsordner. Während der Arbeit nur betroffene Klassen mit `-Dtest=…`/`-Dit.test=…`, am Schluss alles.

**Manual checks:**
- `docker compose up --build -d`; Vorschau, Testmail und ein Lauf mit kleiner Etappe (Env) in Mailpit; Fortschritt in schmalem und breitem Fenster.
