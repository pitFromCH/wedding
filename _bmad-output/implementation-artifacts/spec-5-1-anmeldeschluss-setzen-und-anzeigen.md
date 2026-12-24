---
title: 'Story 5.1: Anmeldeschluss setzen und anzeigen'
type: 'feature'
created: '2026-12-24'
status: 'done'
baseline_commit: 'b55e6b78b17d2a01456b45dd25d092bbdfc55d2c'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-5-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Es gibt keinen Anmeldeschluss. Gäste wissen nicht, bis wann sie antworten müssen, und die folgenden Storys (Rückmeldung, Sperre, Reminder) haben keine Frist, auf die sie sich stützen können.

**Approach:** Peter setzt auf der Seite „Einstellungen“ ein gemeinsames Datum für alle drei Anlässe. Ein Service in `rueckmeldung` berechnet daraus „vorbei“ und „noch n Tage“. Eingeladene Gäste sehen das Datum oben auf der Startseite in ihrer Sprache.

## Boundaries & Constraints

**Always:**
- Die Frist gilt bis zum Ende des gewählten Tages in `Europe/Zurich`; gespeichert wird ein Zeitpunkt in UTC.
- „Vorbei“ und „noch n Tage“ werden nur an einer Stelle berechnet, mit der injizierten `Clock`.
- Setzen darf nur ADMINISTRATOR, geprüft auch am Service. Das Datum sehen nur Konten mit APERO, HOCHZEIT oder FERIEN (Admin eingeschlossen); sonst steht es nicht im HTML.
- Portable Flyway-Migration, `@Version`; bei gleichzeitiger Änderung wird nichts still überschrieben.
- Funktioniert ohne JavaScript, POST mit CSRF. Einfache Darstellung, das Design ändert noch.

**Never:**
- Kein Rückmeldeformular (5.2), keine Sperre oder Hinweistexte nach der Frist (5.3), keine weiteren Karten in „Einstellungen“ (Epic 8), keine Anzeige auf der Admin-Übersicht (Epic 8).
- Ein gesetztes Datum lässt sich ändern, aber nicht wieder entfernen.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Noch nicht gesetzt | frische DB | Admin: „noch nicht gesetzt“; Gast: keine Angabe; nicht vorbei | – |
| Setzen | künftiges Datum | gespeichert, Redirect, Flash; Karte zeigt Datum und „noch n Tage“ | – |
| Letzter Tag | heute = Anmeldeschluss | „heute ist der letzte Tag“, nicht vorbei bis 24:00 Zürich | – |
| Mitternacht | 23:59:59 / 00:00:00 Zürich, Sommer- und Winterzeit | offen / vorbei | – |
| Datum vergangen | gestern oder früher | Bestätigungsseite „Rückmeldungen werden sofort gesperrt“; erst nach Bestätigung gespeichert | Abbrechen ändert nichts |
| Ungültig | leer, kein Datum, ausserhalb des erlaubten Bereichs | nichts gespeichert | Fehler am Feld, Eingabe bleibt |
| Zwei Browser | veraltete Version | nichts überschrieben | Konfliktmeldung |
| Gast mit Anlass-Rolle | Datum gesetzt, auch vergangen | Datum oben auf der Startseite im Format der Sprache | – |
| Nur WUNSCHLISTE, ohne Rolle, ohne Login | Datum gesetzt | keine Angabe | – |

</frozen-after-approval>

## Code Map

- `src/main/resources/db/migration/` -- nächste Migration ist V9; Regeln in `V1__basis.sql`.
- `rueckmeldung/{repository,service}` -- heute nur `package-info`; darf nur von `common` abhängen (Zyklen, siehe Kontext).
- `gaeste/repository/Haushalt.java`, `gaeste/service/GaesteVerwaltung.aendern` -- Muster für Entity, `@Version`-Vergleich und Konfliktausnahme.
- `dashboard/web/AdminSeitenController.java` -- `GET /admin/einstellungen` ist ein Platzhalter und zieht in einen eigenen Controller in `dashboard/web` um (die Seite sammelt später Karten mehrerer Bereiche).
- `common/Berechtigung.java` -- einzige Stelle für Rollen; hier die Prüfung „hat eine Anlass-Rolle“ über `common/Anlass` ergänzen, 5.2 nutzt sie wieder.
- `common/HochzeitsZiel.java` -- `ZONE`, `tag()`; `common/Sprache.datumsformat()` für die Anzeige.
- `inhalte/web/StartController.java`, `templates/start.html` -- Startteil unter dem Countdown; `.gast-notiz` ist bei niedrigen Fenstern ausgeblendet, das Datum darf es nicht sein.
- `templates/gaeste/formular.html`, `bestaetigung.html` -- Muster für Feldfehler und Bestätigungsseite ohne JavaScript, Fokus auf „Abbrechen“.
- `admin.properties` (nur Deutsch), `messages*.properties` (vier Sprachen).
- Tests: `common/RollenmatrixIT` (alle Routen), `common/LoginIT.sidebarOeffnetJedeSeiteMitAktivemEintrag` (erwartet Leertext auch für „Einstellungen“), `inhalte/GastSeitenIT`, `inhalte/StartseiteBrowserIT` (Startteil passt ins Fenster), `testbasis/UhrKontext`, `testbasis/Testdaten`, DB-Paare wie `GaesteVerwaltung{MariaDb,Postgres}IT`.

## Tasks & Acceptance

**Execution:**
- [x] `V9__anmeldeschluss.sql` -- Tabelle `anmeldeschluss` mit genau einer Zeile, von der Migration angelegt, Zeitpunkt leer.
- [x] `rueckmeldung/repository`, `rueckmeldung/service` -- Entity und Service: Stand lesen (Datum, vorbei, Tage, Version), setzen mit Version.
- [x] `common/Berechtigung.java` -- Prüfung auf mindestens eine Anlass-Rolle.
- [x] `dashboard/web`, `templates/admin/` -- Seite „Einstellungen“ mit Karte „Anmeldeschluss“ und Bestätigungsseite.
- [x] `StartController`, `start.html`, `messages*.properties` -- „Anmeldeschluss: <Datum>“ im Startteil.
- [x] Tests -- Matrix; Service-Grenzen als Unit-Test mit gestellter Uhr, Speichern auf MariaDB und PostgreSQL, Rollenmatrix, Anzeige in vier Sprachen.

**Acceptance Criteria:**
- Given ein gesetztes Datum, when ein Gast die Sprache wechselt, then stehen Beschriftung und Datum in dieser Sprache.
- Given ein Gast, when er die neuen Admin-Routen aufruft oder den Service zum Setzen nutzt, then wird er abgewiesen und nichts geändert.
- Given ein Handy mit 390 px, when ein Gast die Startseite öffnet, then ist das Datum ohne seitliches Scrollen sichtbar.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests, ArchUnit und JaCoCo ≥ 80 % grün.

## Implementation Notes

- `AnmeldeschlussVerwaltung.stand()` verlangt ein angemeldetes Konto mit Anlass-Rolle. Hintergrundläufe (Reminder, Story 5.6) brauchen einen eigenen Leseweg.
- `Berechtigung.hatAnlass()` ist für die Rückmeldung in Story 5.2 gedacht.

## Spec Change Log

## Review Triage Log

| Prüfer | Fund | Urteil | Weg | Beleg |
|---|---|---|---|---|
| Eigene | Erlaubter Bereich beginnt am 01.01.2026 statt ein Jahr vor der Hochzeit | medium | patch | Peter hat „höchstens ein Jahr davor“ freigegeben; die Design Notes waren unscharf und sind präzisiert. |
| Blind | EN „Please reply by:“ passt nach Ablauf nicht | low | patch | Das Datum bleibt laut Matrix sichtbar; eine neutrale Beschriftung wie in den anderen Sprachen genügt. |
| Blind | Konfliktseite ohne Weg zurück | low | patch | Jedes weitere Speichern scheitert, die Meldung nennt die Seite nur im Text. Ein Link genügt. |
| Blind | POST-Adresse ohne GET | medium | patch | Nachgeprüft: `AbgelaufenesFormular` merkt sich den Referer; nach dem Login folgt ein GET und damit 405. |
| Randfall | POST-Adresse ohne GET nach abgelaufener Session | medium | patch | Gleiche Ursache wie oben. |
| Blind | `bestaetigt=abc` scheitert ohne Meldung | low | reject | Nur mit manipulierter Anfrage; gespeichert wird nichts. |
| Randfall | `bestaetigt=abc` scheitert ohne Meldung | low | reject | Gleiche Ursache wie oben. |
| Blind | Bestätigungstext auch, wenn die Frist schon vorbei ist | low | reject | Selten und harmlos; ein eigener Text wäre ein zusätzlicher Zweig. |
| Blind | Screenreader hört das Datum der Bestätigung nicht | low | patch | `aria-describedby` nennt nur die Folgen. |
| Blind | `stand()` ohne Login nicht aufrufbar | low | reject | Heute ruft es nur die Weboberfläche auf. Story 5.6 braucht einen eigenen Leseweg, siehe Implementation Notes. |
| Blind | Log vor dem Commit, ohne alten Wert | low | reject | Gleiches Muster wie in `GaesteVerwaltung`; der Flush davor meldet Konflikte. |
| Blind | Vergangenes Datum nicht gegen echte DB geprüft | false | reject | `EinstellungenSeitenIT` läuft auf MariaDB und prüft, dass ohne Bestätigung nichts geändert ist. |
| Blind | Unit-Test ohne Versionierung | low | reject | Die Versionierung prüft `AnmeldeschlussIT` auf beiden Datenbanken. |
| Blind | Browser-Test setzt erst danach zurück | low | patch | `setzen(…, 0, …)` braucht Version 0; Reste anderer Tests im selben Container würden stören. |
| Blind | Zurücksetzen nicht im gemeinsamen Aufräumen | low | reject | Einige Tests leeren die Gäste nach dem Setzen und würden das Datum verlieren. |
| Blind | Browser-Test ohne langen Namen, Admin und 320 px | low | reject | Drei Fenstergrössen in vier Sprachen genügen; das Aussehen ist vorläufig. |
| Blind | Status verschieden, Notizen leer | false | reject | So sieht der Ablauf es vor: Der Sprint-Status folgt nach dem Review. |
| Blind | Überlange Kommentarzeilen | low | patch | `Berechtigung`, `AdminSeitenController`. |
| Randfall | Doppelklick auf Speichern meldet einen Konflikt | low | reject | Selten; gespeichert ist das richtige Datum, und die Seite zeigt es an. Eine Ausnahme bräuchte zusätzliche Logik. |
| Testlücke | Ausgangszustand der Migration wird vor der Prüfung überschrieben | medium | patch | Ein falscher Startwert in V9 bliebe unbemerkt. |
| Testlücke | Version im Formular nach Konflikt oder Fehler ungeprüft | medium | patch | Mit der aktuellen Version würde ein zweiter Klick die fremde Änderung überschreiben. |
| Testlücke | Erfolgsmeldung nie im HTML geprüft | medium | patch | Geprüft ist nur das Flash-Attribut. |

## Design Notes

- Gespeichert wird der Beginn des Folgetages in Zürich (exklusives Ende): `vorbei = !jetzt.isBefore(ende)`. 31.05.2027 ergibt `2027-05-31T22:00:00Z`. „Noch n Tage“ zählt Kalendertage in Zürich.
- Erlaubt sind Daten von genau einem Jahr vor der Hochzeit (07.08.2026) bis zum Hochzeitstag (`HochzeitsZiel.tag()`). Das fängt Tippfehler ab und hält den Wert im Bereich von `TIMESTAMP` in MariaDB (bis 2038).
- Die Bestätigung prüft der Server beim Speichern nochmals; ein vergangenes Datum ohne Bestätigung wird nie gespeichert.

## Verification

**Commands:**
- `./mvnw clean verify -DforkCount=3` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- `docker compose up --build -d`: Datum setzen, ändern, vergangenes Datum bestätigen und abbrechen; als Gast in vier Sprachen ansehen.
