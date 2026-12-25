# Epic 5 Context: Rückmeldung: Gäste sagen zu oder ab, Peter behält den Überblick

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Gäste sagen bis zum gemeinsamen Anmeldeschluss für jeden Anlass zu oder ab, zu dem sie eingeladen sind, und ändern ihre Antwort bei Bedarf selbst. Gast und Admin erhalten dazu eine kurze Mail. Peter setzt den Anmeldeschluss, sieht jederzeit, wer mit wie vielen Personen kommt und wer noch fehlt, und erinnert gezielt. Ziel: mindestens 80 % der Haushalte antworten über die App, ohne dass jemand zu oft angeschrieben wird.

## Stories

- Story 5.1: Anmeldeschluss setzen und anzeigen
- Story 5.2: Rückmeldung abgeben und ändern
- Story 5.3: Rückmeldung nach dem Anmeldeschluss sperren
- Story 5.4: Bestätigungsmails bei jeder Rückmeldung
- Story 5.5: Rückmeldungen-Liste für den Admin
- Story 5.6: Reminder an Gäste ohne Rückmeldung

## Requirements & Constraints

- **Anmeldeschluss:** ein Datum für alle drei Anlässe, im Admin änderbar (Planwert 31.05.2027). Gültig bis Ende des Tages in `Europe/Zurich`. Nicht gesetzt: Angabe entfällt, Rückmeldung bleibt offen. Einmal gesetzt, lässt er sich ändern, aber nicht entfernen; erlaubt ist ein Jahr vor der Hochzeit bis zum Hochzeitstag. Wird er in die Zukunft verschoben, ist die Rückmeldung wieder änderbar. Die Wunschliste ist davon unabhängig.
- **Wer:** Gäste mit mindestens einer der Rollen APERO, HOCHZEIT oder FERIEN sehen Anmeldeschluss und Rückmeldung; nur die Anlässe der eigenen Rollen stehen im HTML. Ohne Anlass-Rolle keine Sektion, direkter Aufruf 403.
- **Was:** Zu-/Absage pro Anlass, **eine** Personenzahl 1–10 pro Haushalt für alle Anlässe (entfällt, wenn alles abgesagt ist), optionale Bemerkung bis 500 Zeichen. Bis zum Anmeldeschluss beliebig oft änderbar.
- **Nach dem Anmeldeschluss:** nur lesen, mit Hinweis, sich direkt beim Brautpaar zu melden. Auch ein verspäteter POST speichert nichts und zeigt den Hinweis statt eines Fehlers.
- **Mails sparsam:** Bestätigung an Gast und Admin nur mit Anlass, Zu-/Absage und Personenzahl, ohne Bemerkung. Reminder mit Anmeldeschluss und Link zur Homepage, kein Magic Link. Keine Orte in Mails.
- **Reminder:** nur von Hand, einzeln oder an alle ohne Antwort, ohne Obergrenze; das Datum des letzten erfolgreich gesendeten Reminders ist pro Haushalt sichtbar.
- **Admin in der Gästeansicht:** darf absenden wie ein Gast mit allen Rollen, inkl. Mails; die Antwort hängt an seinem Konto, das keinen Haushalt hat.
- **Offen, vorläufige Annahme:** Teil-Antworten nicht erlaubt, jeder berechtigte Anlass muss beantwortet sein (UX-Unterlagen nehmen das Gegenteil an, die Story geht vor); Reminder-Buttons nach dem Anmeldeschluss mit Begründung deaktiviert; Gestaltung von Einstellungen, Karte und Mails vorläufig.

## Technical Decisions

- **Bereich `rueckmeldung`** besitzt Anmeldeschluss und Rückmeldungen (eine pro Haushalt über `konto_id`, dazu eine Antwort pro `Anlass`). Fremde Daten nur per ID und DTO über den Service des Besitzers.
- **Abhängigkeiten azyklisch, vor dem Bau klären:** Die Gäste-Liste braucht Antwortzahlen aus `rueckmeldung`; Rückmeldungen-Liste und Reminder brauchen Namen aus `gaeste`. `KontoWirdGeloescht` liegt seit Story 5.2 in `zugang`, damit `rueckmeldung` nicht von `gaeste` abhängt. Direkte Aufrufe in beide Richtungen ergeben einen Zyklus, den ArchUnit ablehnt. Haushaltsdaten gehören `gaeste`, Konto, Rollen und Sprache `zugang`.
- **Löschen:** Die Rückmeldung verschwindet mit dem Haushalt, synchron in derselben Transaktion.
- **Frist zentral im Service (seit 5.1):** `AnmeldeschlussVerwaltung.stand()` liefert „vorbei“ und „noch n Tage“; nirgends sonst nachrechnen. Der Aufruf verlangt ein angemeldetes Konto mit Anlass-Rolle, Hintergrundläufe (Reminder, 5.6) brauchen einen eigenen Leseweg. Die Sperre gilt im Service, nicht nur im Template.
- **Schema:** nur portable Flyway-Migrationen, Zugriff nur über JPA, Tests gegen MariaDB und PostgreSQL. Veränderbare Entities mit `@Version`; ein Konflikt ergibt eine verständliche Meldung, nichts wird still überschrieben.
- **Zugriff:** `/admin/**` nur ADMINISTRATOR; Anlässe nur über den zentralen Berechtigungs-Service (`Berechtigung.hatAnlass()` für „mindestens eine Anlass-Rolle“), Services zusätzlich mit `@PreAuthorize`. Jede neue Route gehört in den Rollenmatrix-Test.
- **Mail nur über `versand`:** Bestätigungen und einzelne Reminder als `EINZEL`, Sammel-Reminder als Massenlauf (`MASSE`, höchstens einer gleichzeitig). Bestätigungen entstehen nur, wenn das Speichern erfolgreich ist; ein Mailfehler lässt die Rückmeldung bestehen. Kein automatischer Retry, Inhalt nach dem Versand geleert.
- **Letzter Reminder:** erst setzen, wenn der Auftrag `gesendet` ist; Rückmeldung aus `versand` gegen die Abhängigkeitsrichtung per `ApplicationEvent` oder über die bestehenden Ports von `versand`.
- **Etappen:** massgeblich sind die konfigurierten Werte (Standard 50 pro Etappe, 500 pro Tag), nicht die 10er-Etappen der UX-Unterlagen.
- **Texte:** Gäste und Gast-Mails in DE/FR/IT/EN, Mails in der Profilsprache; Admin-Seiten und Mail an den Admin auf Deutsch. Alles über Message-Keys, keine Personendaten in Logs.
- **Frontend:** funktioniert ohne JavaScript als Formular-Post mit CSRF und Redirect; CSP `'self'`, keine Inline-Skripte oder -Styles; Gästedesign nur über Theme-Variablen.

## UX & Interaction Patterns

- **Ort:** Seit Epic 4 sind Homepage und Gäste-Seite **eine gemeinsame Seite**; „`/gast`“ in älteren Texten meint diese für eingeloggte Gäste. Der Anmeldeschluss steht gut sichtbar im Hero (Format der Sprache), die Rückmeldung ist eine eigene Sektion nach Ferien und vor Wunschliste, mit Navigationseintrag. „Jetzt antworten“ in den Info-Karten scrollt dorthin, ohne weiches Scrollen bei `prefers-reduced-motion`.
- **Navigation:** „Rückmeldung“ passt bei 1200 px auf eine Zeile (Story 5.2); beim Admin auf Französisch bleiben nur noch rund 25 px frei, ein weiterer Punkt passt dort nicht mehr.
- **Rückmeldekarte:** pro Anlass Statusbalken plus Pille (grau „Noch keine Antwort“, grün „Zugesagt“, rot „Abgesagt“), Wahl „Ja, gerne“ / „Leider nicht“, Personenzahl, Bemerkung mit Hinweis „z. B. andere Personenzahl je Anlass, Allergien“, „Antwort senden“. Danach „Danke! Eure Antwort ist gespeichert.“ und „Antwort ändern“. Fehler am Feld, Eingaben bleiben erhalten.
- **Nach der Frist (seit 5.3):** Angaben als Text, Hinweis „Meldet euch direkt bei uns“ als `guest-alert`; ohne Antwort „Keine Antwort abgegeben“. „Jetzt antworten“ in den Info-Karten entfällt. Nach einem zu späten Absenden einmalig „Eure letzte Eingabe wurde nicht gespeichert.“
- **Einstellungen:** Karte „Anmeldeschluss“ mit Datum, „noch n Tage“ und Speichern; ein Datum in der Vergangenheit verlangt eine Bestätigung. Weitere Karten folgen in Epic 8.
- **Rückmeldungen (Admin):** eine Zeile pro Haushalt und Anlass, auch ohne Antwort; Anlass-Tabs, Status-Filter und Sortierung (Name, Vorname, Anlass) serverseitig per URL-Parameter, mit Trefferzahl. Leere Werte „–“, eigener Leertext mit „Filter zurücksetzen“ bzw. „Alle Haushalte haben geantwortet.“ Die Gäste-Liste zeigt „x/y beantwortet“ mit Link auf den Haushalt.
- **Reminder:** Sammelversand mit demselben Ablauf wie die Einladungen (Vorschau, Testmail, Bestätigung, Fortschritt, Fehlerliste, Abbrechen, offene erneut senden); Einzelversand mit Bestätigung und direkter Meldung. Ohne Empfänger deaktiviert mit „Niemand ohne Rückmeldung.“
- **Ton und Barrierefreiheit:** Gäste „ihr“ (FR „vous“, IT „voi“), Schweizer Schreibweise. WCAG 2.2 AA: Status nie nur über Farbe, Labels, `aria-sort`, sichtbarer Fokus, Tippziele ≥ 44 px.

## Cross-Story Dependencies

- 5.1 bis 5.3 sind umgesetzt. 5.1 liefert die Frist für 5.2, 5.3 und 5.6; 5.2 das Datenmodell für 5.3 bis 5.6; 5.5 Liste und Filter „Keine Rückmeldung“ für 5.6.
- Baut auf Epic 2 (Gäste-Liste, Löschen), Epic 3 (Berechtigungs-Service, Outbox, Massenversand mit Fortschritt) und Epic 4 (gemeinsame Seite, Info-Karten, Browser-Tests) auf.
- Offen aus der Epic-3-Retro: vor Epic 5 `MassenversandIT` aufteilen und gemeinsame Testhelfer herauslösen; doppeltes Mail-Layout spätestens mit 5.4 angehen; fehlgeschlagene Einzelmails im Admin anzeigen, spätestens mit Story 8.2, betrifft auch Bestätigungen und einzelne Reminder.
- Epic 8 nutzt Antworten und Anmeldeschluss für Kennzahlen und „Was ist zu tun?“ und setzt Rückmeldungen als Testdaten zurück; die Einstellungsseite wird dort erweitert.
