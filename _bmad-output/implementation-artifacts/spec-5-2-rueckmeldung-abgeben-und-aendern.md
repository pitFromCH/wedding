---
title: 'Story 5.2: Rückmeldung abgeben und ändern'
type: 'feature'
created: '2026-12-25'
status: 'done'
baseline_commit: 'be09eeaf9b13a778b0bfe32f88603e4f72de20d8'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-5-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Gäste sehen Anlässe und Anmeldeschluss, können aber nicht antworten. Peter weiss nicht, mit wie vielen Personen er rechnen kann.

**Approach:** Die Startseite bekommt für eingeladene Gäste die Sektion „Rückmeldung“: Zu- oder Absage pro Anlass, eine Personenzahl und eine Bemerkung für den Haushalt. Die Antwort wird pro Konto gespeichert und lässt sich beliebig oft ändern.

## Boundaries & Constraints

**Always:**
- Nur die Anlässe der eigenen Rollen stehen im HTML und werden gespeichert (Admin: alle drei). Geprüft wird auch am Service; das Konto kommt aus der Anmeldung, nie aus der Anfrage.
- Jeder berechtigte Anlass muss beantwortet sein. Personenzahl 1–10, nur nötig bei mindestens einer Zusage; sonst wird keine gespeichert.
- Nach dem Speichern bleibt das Formular offen und ausgefüllt; nur der Knopf heisst neu „Antwort ändern“ (Entscheid Peter, 2026-12-25).
- Die Personenzahl ist am Anfang leer mit „Bitte wählen“, nie vorbelegt (Entscheid Peter, 2026-12-25).
- Speichern ersetzt die ganze Antwort. Bei gleichzeitigen Änderungen wird nichts still überschrieben.
- Funktioniert ohne JavaScript, POST mit CSRF und Redirect. Texte in vier Sprachen, „ihr“-Anrede.
- Status nie nur über Farbe; Tippziele ≥ 44 px. Einfache Darstellung, das Design ändert noch.
- Wird ein Haushalt gelöscht, verschwindet seine Rückmeldung in derselben Transaktion.

**Never:**
- Keine Sperre und kein Hinweis nach dem Anmeldeschluss (5.3): Bis dahin nimmt die App auch später noch Antworten an. Keine Mails und kein Text, der eine ankündigt (5.4). Keine Admin-Liste (5.5).
- Keine Personenzahl pro Anlass, keine Teil-Antworten, kein Zurückziehen einer Antwort.
- Keine Namen, Bemerkungen oder Antworten in Logs.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Noch keine Antwort | APERO + HOCHZEIT | zwei Zeilen, grau, „Noch keine Antwort“, Knopf „Antwort senden“; nichts von Ferien im HTML | – |
| Zusage | alles gewählt, 2 Personen | gespeichert, zurück zur Sektion, „Danke! Eure Antwort ist gespeichert.“, grün/rot mit „Zugesagt“/„Abgesagt“, Knopf „Antwort ändern“ | – |
| Alles abgesagt | Personenzahl leer oder gesetzt | gespeichert ohne Personenzahl; Feld ausgeblendet | – |
| Ändern | Zu- auf Absage und zurück | überschrieben | – |
| Ungültig | Anlass offen, Personen 0/11/leer/„abc“, Bemerkung > 500 | nichts gespeichert | Fehler am Feld in der Sektion, Eingaben bleiben |
| Zwei Browser | veraltete Version oder zwei Erstantworten | nichts überschrieben | Meldung „inzwischen geändert“, die Sektion zeigt den gespeicherten Stand |
| Doppelt gesendet | Inhalt gleich wie gespeichert | wie Erfolg, nichts geschrieben | – |
| Neue Rolle | Antwort vorhanden, FERIEN kommt dazu | Ferien „Noch keine Antwort“, Rest bleibt | – |
| Nur WUNSCHLISTE oder ohne Rolle | Seite bzw. `GET`/`POST /gast/rueckmeldung` | keine Sektion, kein Navigationspunkt, kein „Jetzt antworten“ | 403 |
| Fremder Anlass im POST | Rolle fehlt | wird nicht gespeichert | – |
| Admin | Gästeansicht | wie ein Gast mit allen Rollen, an seinem Konto | – |

</frozen-after-approval>

## Code Map

- `db/migration/V3__gaeste.sql`, `V2__konto.sql` (`konto_rolle`) -- Muster für Sequenz, FK und Kindtabelle; nächste Migration ist V10.
- `rueckmeldung/{repository,service}` -- Muster `Anmeldeschluss*`: Entity, Versionsvergleich, Flush mit Konfliktausnahme. `AnmeldeschlussVerwaltung.stand()` für den Hinweissatz.
- `zugang/repository/Konto.java` -- Muster `@ElementCollection` mit Enum. `common/KontoBenutzer` und `gaeste/service/EigenerHaushalt` -- Konto-ID aus dem `SecurityContext`.
- `common/Berechtigung.hatAnlass()` -- um die Liste der eigenen `common/Anlass` ergänzen. Achtung: `inhalte/service/Anlass` ist ein anderer Typ (Karteninhalt).
- `gaeste/service/KontoWirdGeloescht.java` -- `rueckmeldung` darf nicht von `gaeste` abhängen (5.5 braucht die Gegenrichtung, ArchUnit verbietet Zyklen).
- `inhalte/web/StartController`, `inhalte/service/GastSeite` -- Modell der Startseite. `GET /gast/{bereich}` bleibt; die genauere Route `/gast/rueckmeldung` geht vor.
- `dashboard/web/{EinstellungenController,AnmeldeschlussFormular}` -- Muster: Formular mit Textfeldern, `BindingResult`, Flash.
- `templates/start.html`, `common/fragmente.html` (`gast-navigation`), `static/css/guest.css` (`.gast-formular__*`, `.gast-info`), `theme-guest.css`. `js/gast-navigation.js` erkennt neue Anker selbst.
- Weiches Scrollen gibt es nirgends; `prefers-reduced-motion` ist damit erfüllt.
- Tests: `common/RollenmatrixIT` (Kategorie `BEREICH` passt für beide Routen), `inhalte/GastSeitenIT`, `inhalte/StartseiteBrowserIT` (`SEKTIONEN`, Navigation einzeilig bei 1200 px), `gaeste/GaesteVerwaltungIT`, `testbasis/Testdaten.leereGaeste` (neue Tabellen zuerst leeren, auch fürs Admin-Konto), DB-Paare wie `Anmeldeschluss{MariaDb,Postgres}IT`.

## Tasks & Acceptance

**Execution:**
- [x] `V10__rueckmeldung.sql` -- `rueckmeldung` (`konto_id` eindeutig mit FK, `personen`, `bemerkung`, `geaendert_am`, `version`) und `rueckmeldung_antwort` (Anlass, Zusage; PK aus beiden Schlüsseln).
- [x] `common/Berechtigung.java` -- eigene Anlässe in Enum-Reihenfolge.
- [x] `KontoWirdGeloescht` -- nach `zugang/service` verschieben; `GaesteVerwaltung` veröffentlicht es weiterhin.
- [x] `rueckmeldung/repository`, `rueckmeldung/service` -- Entity und Service: eigene Antwort lesen, speichern mit Version, Listener löscht beim Ereignis.
- [x] `inhalte/web` -- Controller und Formular für `/gast/rueckmeldung`: `POST` leitet immer auf `/#rueckmeldung` um, Fehler und Eingaben per Flash; `GET` leitet dorthin (Ziel nach erneutem Login).
- [x] `start.html`, `fragmente.html`, `guest.css`, `messages*.properties` -- Sektion nach Ferien und vor Wünsche, Navigationspunkt, „Jetzt antworten“ in den drei Info-Karten.
- [x] Tests -- Matrix; Service auf MariaDB und PostgreSQL, Löschen, Rollenmatrix, vier Sprachen, Browser: Ausblenden der Personenzahl, Navigation, Handy.
- [x] `EXPERIENCE.md` -- Annahme „Teil-Antworten erlaubt“ berichtigen; Eintrag zur Navigation in `deferred-work.md` als erledigt vermerken.

**Acceptance Criteria:**
- Given eine Info-Karte, when ein Gast „Jetzt antworten“ tippt, then steht die Sektion „Rückmeldung“ sichtbar unter der Navigation.
- Given der Admin auf Französisch bei 1200 px, when er die Startseite öffnet, then steht die Navigation auf einer Zeile.
- Given ein Handy mit 390 px, when ein Gast in einer der vier Sprachen antwortet, then gibt es kein seitliches Scrollen.
- Given ein Fehler beim Löschen des Haushalts, when die Transaktion zurückrollt, then bleibt die Rückmeldung bestehen.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests, ArchUnit und JaCoCo ≥ 80 % grün.

## Implementation Notes

- Navigation bei 1200 px als Admin gemessen, freier Platz neben der Marke: DE 55 px, FR 25 px, IT 93 px, EN 139 px. Die kurzen Namen genügen, Abstände und Umbruchpunkt sind unverändert.
- Doppelklick: Scheitert das Schreiben an einer gleichzeitigen Anfrage, vergleicht der Service in einer neuen Transaktion; gleicher Inhalt gilt als Erfolg, sonst Konflikt.
- Ziel nach erneutem Login: Das Formular steht auf `/`, der `Referer` führte bisher nicht zurück. `AbgelaufenesFormular` merkt sich darum bei Formularen der Startseite die eigene Adresse unter `/gast` (gilt auch für spätere Gästeformulare; sie brauchen dort ein `GET`).
- Nach einem Fehler bleibt die Version der gesehenen Seite im Formular, damit der nächste Versuch nichts Ungesehenes überschreibt.
- Nach dem Anmeldeschluss nennt der Hinweissatz kein Datum mehr; Antworten werden weiterhin angenommen (5.3).
- Für Story 5.4: `RueckmeldungVerwaltung.speichern()` nie innerhalb einer Transaktion aufrufen; der Vergleich nach einem Konflikt braucht eine neue.

## Spec Change Log

## Review Triage Log

| Prüfer | Fund | Urteil | Weg | Beleg |
|---|---|---|---|---|
| Randfall | Erstantwort während des Löschens: Fremdschlüssel lehnt ab, Admin sieht Fehlerseite | low | reject | Stimmt (`GaesteController` fängt nur „nicht gefunden“), aber sehr selten; alles rollt zurück, ein zweiter Versuch gelingt. Eine Sperre wäre zusätzliche Logik. |
| Randfall | Änderung während des Löschens: Versionskonflikt, Admin sieht Fehlerseite | low | reject | Wie oben. |
| Randfall | Konto während des Speicherns gelöscht: Gast sieht Konflikt | low | reject | Selten; mit dem Löschen endet seine Session ohnehin. |
| Randfall | Deadlock oder Timeout als Konflikt gemeldet | low | reject | Selten; gespeichert ist nichts, und die Seite zeigt den richtigen Stand. Ein neuer Versuch wäre zusätzliche Logik. |
| Randfall | Personenzahl bleibt, wenn der einzige zugesagte Anlass wegfällt | low | patch | Widerspricht dem Vertrag von `RueckmeldungStand`; eine Bedingung genügt. |
| Randfall | Login mit einem anderen Konto ohne Anlass-Rolle führt auf 403 | low | reject | Nur bei Kontowechsel nach abgelaufener Session; über „Zur Homepage“ geht es weiter. |
| Randfall | Zweites „Jetzt antworten“ markiert am Seitenende den falschen Punkt | low | patch | Ohne neuen Hash kein `hashchange`; der bestehende Listener reagiert nur im Menü. |
| Blind | Löschen während einer Antwort endet in Fehlerseite | low | reject | Gleiche Ursache wie die beiden ersten Zeilen. |
| Blind | Jede Integritätsverletzung gilt als Konflikt | low | reject | Alle Werte sind vorher geprüft; übrig bleiben die Erstantwort und das gelöschte Konto. |
| Blind | `speichern()` erzwingt keine eigene Transaktion | low | reject | Kein Aufrufer in einer Transaktion; Hinweis für Story 5.4 in den Implementation Notes. |
| Blind | Zugriffsprüfung über `rueckmeldungAnker()` versteckt | low | reject | Gleiches Muster wie `anker(bereich)`; `RollenmatrixIT` prüft 403 für GET und POST. |
| Blind | Grenzen 10 und 500 doppelt | low | reject | Feste Werte aus dem PRD, auch in der Datenbank; das Angebot im Feld prüft neu ein Test. |
| Blind | Nach der Frist steht „jederzeit ändern“ | low | reject | Bis Story 5.3 stimmt das; der eingefrorene Teil schliesst einen Hinweis hier aus. |
| Blind | „Jetzt antworten“ auch nach der Antwort, gleiche Linknamen | low | reject | Der Text steht so in der Story; alle drei Links haben dasselbe Ziel. |
| Blind | Allergien ohne Datenschutzhinweis | medium | defer | Die Seite „Datenschutz“ ist noch ein Platzhalter seit Epic 1; vor dem ersten echten Versand nötig. |
| Blind | Testantwort des Admins zählt als echte | low | reject | Story 5.5 listet Haushalte, der Admin hat keinen; Testdaten setzt Epic 8 zurück. |
| Blind | Fehler für Screenreader schwach | low | reject | Fehler stehen als Text am Feld und sind über `aria-describedby` verbunden; gleiches Muster wie die übrigen Formulare. |
| Blind | Eingaben gehen beim Sprachwechsel verloren | low | reject | Gilt für alle Formulare der App seit Story 1.3; in `EXPERIENCE.md` nur eine Annahme. |
| Blind | Konfliktmeldung nennt die verworfene Eingabe nicht | medium | patch | Wer eine lange Bemerkung schreibt, verliert sie ohne Hinweis. |
| Blind | Konflikttext in FR/IT/EN ungeprüft | false | reject | `BundleTest` prüft gleiche Schlüssel, leere Werte und Schlüssel aus Templates in allen Sprachen. |
| Blind | Tests zur Gleichzeitigkeit hängen an 1,5 s | low | reject | Falsche Fehler gibt es nicht; eine Prüfung über Datenbanksperren wäre je Datenbank anders. |
| Blind | Navigation nur mit 25 px Reserve | low | reject | Schriften werden selbst ausgeliefert, ein Browser-Test prüft die Zeile; die Zahl steht neu im Epic-Kontext. |
| Blind | Planungsdokumente widersprechen sich | low | patch | `epic-5-context.md` und `EXPERIENCE.md` nachgeführt; der Sprint-Status folgt laut Ablauf nach dem Review. |
| Blind | Falscher Kommentar, überlange Zeilen | low | patch | Das Feld bleibt sichtbar, solange ein Anlass offen ist. |
| Testlücke | Entfernen von NUL ungeprüft | medium | patch | Ohne die Zeile bräche PostgreSQL ab, und kein Test fiele. |
| Testlücke | Angebotene Personenzahlen ungeprüft | medium | patch | Eine kürzere Liste bliebe unbemerkt. |
| Testlücke | Test hängt am echten Datum (ab 08.08.2027 rot) | low | reject | Erst nach der Hochzeit. |
| Testlücke | Löschen und Speichern gleichzeitig | low | reject | Gleiche Ursache wie die ersten Zeilen. |
| Testlücke | Personenzahl ohne Zusage | low | patch | Gleiche Ursache wie oben. |
| Testlücke | `EXPERIENCE.md` Frage 6 überholt | low | patch | Admin antwortet wie ein Gast mit allen Rollen. |

## Design Notes

- Fehler laufen über Redirect und Flash statt über eine direkte Antwort: Der Browser springt so zur Sektion statt an den Seitenanfang, und der Sprachumschalter behält eine gültige Adresse.
- Beim Konflikt zeigt die Sektion den gespeicherten Stand mit dessen Version, nicht die verworfenen Eingaben. So überschreibt ein zweiter Klick nie etwas, das der Gast nicht gesehen hat.
- Personenzahl nur mit CSS ausblenden: `form:not(:has([value=…]:checked, [type=radio]:indeterminate))`. Der Server verlässt sich nicht darauf.
- Bemerkung: `\r\n` vor dem Zählen zu `\n`, damit die Grenze mit `maxlength` übereinstimmt; leer wird zu `null`.
- Navigation: zuerst kurze Namen (FR „Réponse“, IT „Risposta“, EN „RSVP“), dann engere Abstände, erst zuletzt ein höherer Umbruchpunkt.

## Verification

**Commands:**
- `./mvnw clean verify -DforkCount=3` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- `docker compose up --build -d`: als Gast zu- und absagen, ändern, Fehler auslösen, in zwei Browsern speichern; als Admin antworten; Haushalt mit Antwort löschen.
