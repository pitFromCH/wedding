---
title: 'Story 3.8: Nicht eingelöste Links verfolgen und neue Links gesammelt senden'
type: 'feature'
created: '2026-12-23'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: 'd73fef815a45367e66e8e4371306b17028ce192a'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Peter sieht in der Gäste-Liste nicht auf einen Blick, wer seinen Link noch nicht eingelöst hat, und kann neue Links nur einzeln senden.

**Approach:** Die Gäste-Liste bekommt den Tab „Link offen“ mit dem Knopf „Neue Links senden“. Er führt zur Vorschau „Neue Links senden“ mit eigenem Mailtext und startet einen Massenlauf mit Fortschritt, Fehlerliste, Abbrechen und erneutem Senden wie in 3.6 und 3.7.

**Entscheide (Planung):**
- Tab „Link offen“ steht zwischen „Nicht eingeladen“ und „Gesperrt“ und zählt offene und abgelaufene Links. Gesperrte zählen mit, wie bei „Nicht eingeladen“; sie bekommen aber keine Mail, die Vorschau nennt ihre Zahl.
- „Neue Links senden“ steht nur im Tab „Link offen“ und nur, wenn er Treffer hat. Die Suche schränkt die Empfänger nicht ein.
- Empfänger sind alle nicht gesperrten Gäste mit offenem oder abgelaufenem Link ohne Passwort.
- Vorschau, Testmail, Bestätigungsseite, Warnung zum Vorschau-Passwort und Startprüfung wie bei den Einladungen. Es läuft höchstens ein Massenlauf, egal welcher Art.
- Wer nach dem Start des Laufs schon einen neuen Link bekommen hat (einzeln oder über „Passwort vergessen“), bekommt keinen zweiten; er steht in der Fehlerliste mit dem Grund „Gast hat inzwischen schon einen neuen Link“.
- „An die offenen n Empfänger senden“ meint hier nur die nicht erreichten Empfänger dieses Laufs (abgebrochen oder fehlgeschlagen, weiterhin berechtigt, ohne neueren Link), sonst bekämen die anderen gleich noch einen Link.
- Auch wer erst vor Kurzem einen Link bekam, ist dabei (Peter). Die Vorschau nennt die Zahl der Empfänger, deren neuester Link in den letzten 3 Tagen (72 Stunden) erstellt wurde.
- Einzelnes „Neuen Link senden“ (Peter): Wer schon einmal einen Link bekam, erhält den Text „Neuer Link“; die erste Mail bleibt die Einladung.
- Mailtext „Neuer Link“ in vier Sprachen; Anrede, Knopf und Gruss wie in der Einladung. Deutsch:
  - Betreff: „Euer neuer Link zu unserer Hochzeit“
  - Text: „Hier ist ein neuer persönlicher Link für euch. Damit setzt ihr euer Passwort und findet alle Infos zu unserer Hochzeit:“
  - Hinweis: „Der Link ist 14 Tage gültig und nur einmal verwendbar. Ältere Links sind nicht mehr gültig.“

## Boundaries & Constraints

**Always:**
- Ältere Links werden erst mit der erfolgreich gesendeten Mail ungültig; schlägt sie fehl, gelten sie weiter.
- Pro Lauf bekommt niemand zwei Mails, auch nicht durch „Erneut senden“, Doppelklick oder Neustart.
- Einladungsläufe verhalten sich unverändert: nie eine zweite Einladung.
- Titel, Knöpfe, Meldungen und Links der Fortschrittsseite passen zur Art des Laufs („Versand der neuen Links“).
- Nur ADMINISTRATOR, POST mit CSRF und Post/Redirect/Get, CSP unverändert. Logs ohne Namen, Adressen und Tokens.

**Never:**
- Kein automatisches Nachsenden, kein Reminder, keine Auswahl einzelner Empfänger.
- Keine Kennzahl auf der Übersicht (Epic 8).

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Tab | 3 offen, 2 abgelaufen, 1 davon gesperrt, 4 mit Passwort | „Link offen 5“; Chips „Link offen · n T.“, „Link abgelaufen“, „Gesperrt“ | – |
| Tab leer | niemand offen | Zahl 0, kein Knopf | – |
| Vorschau | wie oben | 4 Empfänger, „1 gesperrter Gast ist nicht dabei.“, Text „Neuer Link“ je Sprache | – |
| Frische Links | 2 der 4 Empfänger haben einen Link von gestern | Hinweis „2 Empfänger haben in den letzten 3 Tagen schon einen Link bekommen.“, alle 4 bleiben dabei | – |
| Einzeln, erste Mail | „Nicht eingeladen“, ⋯-Menü | Einladungstext | wie 3.1 |
| Einzeln, weitere Mail | Link offen oder abgelaufen, ⋯-Menü | Text „Neuer Link“ | wie 3.1 |
| Niemand übrig | Vorschau direkt aufgerufen | Knopf deaktiviert, „Alle eingeladenen Gäste haben ihr Passwort gesetzt.“, falls nur Gesperrte übrig sind mit deren Zahl | – |
| Testmail | Sprache FR | Mail „Neuer Link“ FR an den Admin, Knopf führt zur Homepage | wie 3.6 |
| Senden | bestätigt | Massenlauf; neuer Link funktioniert, alter nicht; Chip „Link offen · 14 T.“ | – |
| Empfänger geändert | jemand setzt zwischen Vorschau und Start sein Passwort | nichts gestartet | Fehler-Alert, neue Vorschau |
| Lauf aktiv | Einladungslauf läuft | kein Start | Hinweis wie 3.6 |
| Passwort während des Laufs gesetzt | Auftrag noch offen | keine Mail | Fehlerliste „Gast hat schon ein Passwort“ |
| Neuer Link während des Laufs | einzeln gesendet | keine zweite Mail, Link bleibt gültig | Fehlerliste mit Grund |
| SMTP-Fehler | Adresse abgelehnt | alter Link gilt weiter | Fehlerliste, „Erneut senden“ sendet „Neuer Link“ |
| Abbrechen und nachsenden | 2 von 5 gesendet | „An die offenen 3 Empfänger senden“, Vorschau mit genau diesen 3 | – |
| Nachsenden veraltet | inzwischen startete ein anderer Lauf oder die Kennung ist unbekannt | keine falschen Empfänger | Hinweis, normale Vorschau |

</frozen-after-approval>

## Code Map

- `gaeste/service/{GaesteFilter,GaesteListe,GaesteVerwaltung}.java`, `templates/gaeste/liste.html`, `gaeste/web/ListenLinks.java` -- Tab und Knopf.
- `gaeste/service/{Einladbare,Einladungen,EinladungsVorschau}.java`, `gaeste/web/EinladungenController.java`, `templates/gaeste/einladungen*.html` -- Ablauf für beide Arten gemeinsam nutzen, nicht kopieren (Reminder und Rundmail folgen). Bestehende Adressen der Einladungen bleiben.
- `versand/repository/{LaufTyp,MailTyp}.java` -- neue Arten; Spalten sind VARCHAR(30), keine Migration nötig.
- `versand/service/Versand.java` `nachricht` -- leitet „nie eine zweite Einladung“ heute aus `laufId != null` ab: braucht die Unterscheidung nach Art. Testmail braucht ebenfalls die Art.
- `versand/service/LinkErzeuger.java`, `zugang/service/MagicLinks.java`, `zugang/repository/MagicLinkRepository.java` -- Sperre „kein Link seit Start des Laufs“. Falle: `TIMESTAMP` auf MariaDB hat Sekundengenauigkeit, ein Link aus derselben Sekunde vor dem Start darf nicht als neuer gelten und einer danach muss gelten. Prüfung in derselben Transaktion wie die Erzeugung.
- `versand/service/{Massenversand,LaufSteuerung,EinladungsEmpfaenger,Fehlergrund,Fortschritt}.java` -- `empfaenger(LaufTyp)` und `switch` ohne `default`; eigener Port für neue Links. `ErneutErgebnis` und Fehlerliste nutzen dessen Hindernis.
- `versand/web/*`, `templates/versand/fortschritt.html` -- „offene“-Link zeigt heute fest auf `/admin/gaeste/einladungen`, Texte „Einladung an … gesendet“ sind fest.
- `versand/service/MailVorlagen.java`, `templates/mail/magic-link.{html,txt}`, `messages*.properties`, `admin.properties` -- Texte.
- `docs/betrieb.md` -- Abschnitte zu Neustart und Restore nennen nur Einladungen.
- Tests: `versand/MassenversandIT` (beide DBs), `versand/VersandAktionenSeitenIT`, `gaeste/EinladungenSeitenIT`, `gaeste/GaesteSeitenIT`, `common/RollenmatrixIT`, `versand/web/FortschrittTexteTest`.

## Tasks & Acceptance

**Execution:**
- [x] `gaeste/`, `templates/gaeste/` -- Tab, Knopf, gemeinsamer Ablauf für Vorschau und Start -- Oberfläche.
- [x] `versand/`, `zugang/` -- Arten, Sperre gegen doppelte Links, Port, Fortschritt je Art, Nachsenden -- Regeln.
- [x] `templates/mail/`, `messages*.properties`, `admin.properties`, `docs/betrieb.md` -- Texte DE/FR/IT/EN.
- [x] Tests -- alle Matrix-Zeilen; Sperre und Nachsenden gegen MariaDB und PostgreSQL; Rollenmatrix.

**Acceptance Criteria:**
- Given Gäste mit offenem und abgelaufenem Link, when Peter neue Links sendet und ein Gast seinen neuen Link öffnet, then kann er sein Passwort setzen, und der alte Link zeigt „Link nicht mehr gültig“.
- Given ein abgebrochener Lauf „Neue Links“, when Peter nachsendet, then hat am Ende jeder Empfänger genau eine Mail bekommen.
- Given ein Gast ohne Admin-Rolle, when er eine der neuen Adressen aufruft, then erhält er 403.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests, ArchUnit und JaCoCo (≥ 80 %) grün.

## Implementation Notes

- Doch eine Migration (V8): `mail_lauf.letzter_link` merkt sich die höchste `magic_link`-ID beim Start. Die Sperre vergleicht IDs statt Zeiten, weil MariaDB nur Sekunden speichert.
- Der Stand der Vorschau umfasst bei neuen Links auch den neuesten Link jedes Empfängers und den neuesten Lauf: Eine alte Bestätigung startet nichts mehr.
- Ältere Versionen (vor 3.8) können Läufe und Testmails dieser Art nicht lesen, siehe `docs/betrieb.md`.
- Verifikation: `./mvnw clean verify -DforkCount=3` am 2026-12-23 nach dem Review, 707 Tests (259 + 448), 0 Fehler, 0 übersprungen, JaCoCo erfüllt. Browser-Check durch Peter am 2026-12-23 bestanden.

## Spec Change Log

## Review Triage Log

Durchgang 1 (3 Reviewer und eigene Durchsicht). B = Blind, E = Edge Case, V = Verification Gap.

| # | Befund | Urteil | Beleg | Weg |
|---|--------|--------|-------|-----|
| B1 | Link zwischen Vorschau und Start bleibt unbemerkt | medium | `Sammelversand.stand` enthält nur Lauf und Konto-IDs; der eben gesendete Link würde ersetzt, ohne dass die Vorschau ihn mitzählte | patch |
| B2, E1 | Link zwischen Auswahl und `letzterLink()` gilt als „vor dem Start“ | medium | Auswahl und `LaufSteuerung.starte` lesen in getrennten Transaktionen; das Schloss gilt nur für Massenstarts | patch |
| B3, V3 | „Dasselbe gilt …“ in `betrieb.md` sagt jetzt das Gegenteil | medium | Der neue Satz steht direkt davor; bei Einladungen wäre „ohne Nachfrage“ falsch | patch |
| B4, E3 | „Alle eingeladenen Gäste haben ihr Passwort gesetzt.“ auch, wenn nur Gesperrte übrig sind | low | Matrix „Niemand übrig“ verlangt genau diesen Text samt Zahl der Gesperrten | reject |
| B5 | Knopf auch, wenn im Tab nur Gesperrte sind | low | Entscheid: Knopf bei Treffern, Gesperrte zählen mit; die Vorschau nennt ihre Zahl | reject |
| B6 | Nachsenden verfällt auch nach einem Einladungslauf | false | Matrix „Nachsenden veraltet“: „ein anderer Lauf“ genügt, Hinweis und normale Vorschau folgen | reject |
| B7 | Gesperrte fallen aus dem Nachsenden | low | Selten; sie bleiben im Tab „Link offen“, der alte Link gilt, einzeln sendbar | reject |
| B8 | „veraltet“ auch bei noch laufendem Lauf | low | Die Oberfläche verlinkt diese Adresse während des Laufs nicht; die Vorschau zeigt den laufenden Versand | reject |
| B9 | Bestätigungsseite wiederholt den Hinweis auf frische Links nicht | low | Entscheid nennt nur die Vorschau; sie steht unmittelbar davor | reject |
| B10 | „erster Link“ gleich „eingeladen“; Meldung sagt nicht, welcher Text | false | Links entstehen ohne Passwort nur über Einladung und Einzelversand; die Meldung „Neuer Link“ gehört zur Aktion und besteht seit 3.1 | reject |
| B11 | Restore-Hinweis nennt die Testmail nicht | medium | `TESTMAIL_NEUER_LINK` ist für ältere Versionen genauso unlesbar | patch |
| B12 | Testmail-Arten doppelt geführt | low | JPQL in `setzeAlle` neben `MailTyp.testmail()`; die nächste Testmail-Art behielte nach einem Neustart Adresse und Namen | patch (Test) |
| B13, V2 | Läufe von vor V8 (`letzter_link` NULL) ungetestet | medium | Kein Test setzt NULL; Code ist heute richtig | patch (Test) |
| B14 | Pfade in `FortschrittTexte` doppelt | low | versand darf gaeste nicht importieren; unbekannte Art fällt im Test auf | reject |
| B15 | Überlange Zeilen | low | Bestätigt in Javadoc und Tests | patch |
| E2, V4 | GET Bestätigung mit `lauf` meldet bei laufendem Versand „veraltet“ | low | Nichts startet; die folgende Vorschau zeigt den laufenden Versand | reject |
| E4 | Hinweis „veraltet“ überdeckt Hinweis zur Testmail | low | Braucht hängende Testmail und gleichzeitig neuen Lauf | reject |
| E5 | Nachsenden während ein „Erneut senden“ noch offen ist | low | Seltenes Zusammentreffen; Gast bleibt im Tab „Link offen“, alter Link gilt | reject |
| E6 | Uhr springt zurück: neuester Link nach Zeit nicht der mit der höchsten ID | low | Nur bei verstellter Serveruhr | reject |
| V1 | `?lauf=` auf den Rückwegen ungetestet | medium | Ginge die Kennung verloren, bekämen alle nochmals Post, und kein Test würde rot | patch (Test) |

Zusammen: 8 behoben, 0 zurückgestellt, 12 verworfen.

## Verification

**Commands:**
- `./mvnw clean verify -DforkCount=3` -- expected: BUILD SUCCESS, 0 Fehler, 0 übersprungen. Nie zwei Maven-Läufe gleichzeitig im selben Arbeitsordner; während der Arbeit nur betroffene Klassen.

**Manual checks:**
- `docker compose up --build -d` mit kleiner Etappe: Tab, Vorschau, Versand, Abbrechen und Nachsenden in schmalem und breitem Fenster.
