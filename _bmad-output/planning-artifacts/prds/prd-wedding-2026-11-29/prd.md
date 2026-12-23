---
title: "PRD – Hochzeits-App Jana & Claudio"
status: final
created: 2026-11-29
updated: 2026-12-13
---

# PRD – Hochzeits-App Jana & Claudio

## Vision

Jana und Claudio heiraten am Samstag, 7. August 2027 in der Trinkhalle Matten bei Interlaken; der Apéro findet im Schloss Hünegg statt, anschliessend folgen gemeinsame Ferien in der Toskana. Statt Einladungskarten, Chat-Gruppen und Excel-Listen erhalten die Gäste eine eigene, professionell wirkende **Webapplikation**: Sie sehen genau die Anlässe, zu denen sie eingeladen sind, geben ihre Rückmeldung (Zu- oder Absage), reservieren Geschenke von der Wunschliste und schauen Fotos an. Der Administrator behält über ein Dashboard den Überblick.

Die Grundidee steht fest; die grafische Gestaltung wird nach den Wünschen des Brautpaars noch mehrfach angepasst.

**Umfang:** ca. 120 Personen am Apéro, 80 an der Hochzeit, 35 in den Ferien; ein Konto pro Haushalt; ein Administrator.

## Glossar

| Begriff | Bedeutung |
|---|---|
| **Gast / Haushalt** | Ein Paar, eine Familie oder eine Einzelperson mit **einem** Konto und **einer** E-Mail-Adresse. In den FRs meint „Gast“ immer den Haushalt. |
| **Konto** | Zugang eines Gastes: E-Mail, Passwort, Rollen, Sprache. |
| **Rolle** | Berechtigung für einen Bereich: ADMINISTRATOR, APERO, HOCHZEIT, FERIEN, WUNSCHLISTE; kumulierbar. |
| **Login / Logout** | Ein- und Ausloggen in die App. |
| **Rückmeldung (Zu-/Absage)** | Teilnahme-Entscheid des Gastes pro Anlass, inkl. Anzahl Personen und Bemerkung. |
| **Anmeldeschluss** | Vom Administrator gesetztes Datum, bis zu dem Rückmeldungen möglich sind; gilt für alle drei Anlässe. |
| **Magic Link** | Persönlicher, einmal verwendbarer Link per E-Mail zum Setzen des Passworts. |
| **Reservation** | Verbindlich bestätigte Auswahl eines Geschenks von der Wunschliste. |

## Erfolgskriterien

| # | Kriterium | Ziel |
|---|---|---|
| S1 | Anteil Haushalte, die bis zum Anmeldeschluss ihr Passwort gesetzt haben | ≥ 80 % |
| S2 | Anteil Haushalte, die ihre Rückmeldung über die App gegeben haben | ≥ 80 % |
| S3 | Doppelt bzw. über den Bestand hinaus reservierte Geschenke | 0 |
| S4 | Fälle, in denen ein Gast Inhalte ohne entsprechende Rolle sieht | 0 |
| S5 | Ausfälle von Login, Rückmeldung, Wunschliste oder Admin im Monat vor dem Anmeldeschluss; Ausfall = Funktion länger als 15 Minuten nicht nutzbar | < 3 |

**Gegenmetrik:** Hohe Quoten bei S1/S2 dürfen nicht durch übermässige Reminder erkauft werden; Reminder werden bewusst manuell ausgelöst und das Datum des letzten Reminders ist pro Gast sichtbar (FR-32).

## Meilensteine

Planungsannahmen; das Hochzeitsdatum ist fix, alle anderen Daten sind verschiebbar. Der Anmeldeschluss ist in der App vom Administrator konfigurierbar (FR-34).

| Meilenstein | Termin | Muss fertig sein |
|---|---|---|
| M1 Go-live | bis 31.01.2027 | F1–F7, F9, F10 (alles ausser Foto-Upload nach dem Fest) |
| M2 Einladungen versendet | Februar 2027 | Import, Versand in Etappen, E-Mail-Versand getestet |
| M3 Anmeldeschluss | 31.05.2027 (konfigurierbar) | Dashboard, Reminder |
| M4 Hochzeit | Samstag, 07.08.2027 | – |
| M5 Fotos & Rundmail | nach dem Fest | F8 Fotos, Rundmail |
| M6 Datenlöschung | spätestens Februar 2028 | manuelle Löschung von Applikation und Datenbank |

## Abgrenzung (nicht in dieser Version)

- Rätoromanisch – gestrichen; die App unterstützt DE, FR, IT und EN
- Fotos durch Gäste hochladen – evtl. später
- Gästebuch – evtl. später
- Sitzplan, Menüwahl, Zahlungen – nicht vorgesehen
- Native Mobile-App – nicht vorgesehen (nur Webapplikation)
- Pflege der Inhaltstexte im Admin-Bereich – Texte sind fest in der App hinterlegt
- Zweiter Faktor (TOTP) für den Administrator – später
- Export der Rückmeldungen – nicht benötigt
- Gesamtlöschung aller Gästedaten nach dem Fest – erfolgt manuell durch Löschen von Applikation und Datenbank; einzelne Gäste und Geschenke kann der Administrator weiterhin löschen
- Kostenpflichtige externe Dienste – KI-/Übersetzungsdienste nur mit kostenlosen Konten

## User Journeys

### UJ-1 – Vreni folgt der Einladung

**Vreni** (Tante, kommt mit ihrem Mann; eingeladen zu Apéro und Hochzeit, sieht die Wunschliste) erhält vom Brautpaar eine E-Mail mit einem persönlichen Magic Link in ihrer Sprache. Das Konto gilt für den ganzen Haushalt; ihr Profil inkl. Rollen ist bereits erfasst.

1. Vreni klickt auf den Link (gültig 14 Tage, nur einmal verwendbar) und setzt ihr Passwort.
2. Sie ist eingeloggt und sieht genau die Bereiche, für die sie berechtigt ist: Apéro, Hochzeit, Wunschliste – dazu eine Kurzvorstellung des Brautpaars.
3. Die Seite erscheint in der Sprache ihres Browsers; über den Sprachumschalter kann sie wechseln. Sie schaut sich die Informationen an; der **Anmeldeschluss** ist gut sichtbar.
4. Optional gibt sie gleich ihre Rückmeldung (Zu-/Absage für Apéro und Hochzeit, Anzahl Personen, Bemerkung) und/oder wählt ein oder mehrere Geschenke aus. Bis zur Bestätigung kann sie die Auswahl ändern; mit der Bestätigung sind die Geschenke verbindlich reserviert und sie erhält eine E-Mail.
5. Später kommt sie über die Homepage zurück, loggt sich mit E-Mail-Adresse und Passwort ein, schaut Fotos an, reserviert weitere Geschenke oder ändert ihre Rückmeldung.

**Wenn es schiefgeht:**
- Klickt Vreni ein zweites Mal oder nach Ablauf auf den Link, erscheint eine Fehlerseite „Link nicht mehr gültig“ mit dem Hinweis, sich beim Brautpaar zu melden, und einem Link „Zur Homepage“ (dort kann sie sich einloggen). Der Administrator sieht nicht eingelöste Links und kann einen neuen auslösen.
- Nach dem Anmeldeschluss ist der Rückmeldedialog gesperrt; Vreni sieht den Hinweis, sich direkt beim Brautpaar zu melden. Die Wunschliste bleibt offen.
- Eine bestätigte Reservation kann Vreni nicht selbst zurücknehmen; sie meldet sich beim Brautpaar, der Administrator gibt das Geschenk wieder frei.

### UJ-2 – Peter betreut die Hochzeit als Administrator

**Peter** (einziger Administrator) bereitet die App für rund 60–80 Haushalte (bis ca. 120 Personen) vor und begleitet sie bis nach dem Fest.

1. **Vorbereitung:** Peter importiert die Gästeliste aus Excel/CSV – pro Haushalt Name, Vorname, E-Mail, Rollen und Sprache. Er setzt den gemeinsamen Anmeldeschluss für alle drei Anlässe. Die Inhaltstexte der Bereiche sind fest in der App hinterlegt.
2. **Einladung:** Peter löst den Versand an alle aus; die App verschickt die E-Mails in Etappen, jeder Gast erhält seinen Magic Link in der beim Import festgelegten Sprache.
3. **Vor dem Fest:** Peter verfolgt die Rückmeldungen pro Anlass und die reservierten Geschenke, sieht nicht eingelöste Links und Gäste ohne Rückmeldung, löst bei Bedarf neue Links oder Reminder aus und verwaltet Fotos.
4. **Nach dem Fest:** Peter lädt die Fotos hoch und schickt eine Rundmail mit frei formuliertem Text an die Gäste ausgewählter Rollen (der Text wird nicht gespeichert).
5. **Abschluss:** 6 Monate nach dem Fest löscht Peter Applikation und Datenbank manuell – damit sind alle Personendaten und Zugänge entfernt.

### UJ-3 – Vom Platzhalter zum Go-live

1. **Vorschauphase:** Unter `/` steht die Platzhalterseite. Die App läuft in einem eigenen Bereich hinter einem gemeinsamen Vorschau-Login, der nur zufällige Besucher fernhält. Peter entwickelt und testet dort ausschliesslich mit Dummy-Daten.
2. **Go-live:** Peter setzt alle Testdaten zurück; der Vorschau-Login entfällt und die App ersetzt die Platzhalterseite unter `/`. Alle Besucher sehen die öffentliche Homepage.
3. **Danach:** Peter importiert die Gäste und versendet die Einladungen (UJ-2). Wer sein Passwort gesetzt hat, gelangt in seine geschützten Bereiche (UJ-1).

## Features & funktionale Anforderungen

### F1 – Öffentliche Homepage & Login

- **FR-1** Jeder Besucher sieht ohne Login die Homepage mit minimalen Informationen: dass Jana und Claudio heiraten und wann – ohne Ortsangaben. Orte und Details stehen nur in den rollengeschützten Bereichen.
- **FR-2** Ein Gast kann sich mit E-Mail-Adresse und Passwort einloggen und wieder ausloggen.
- **FR-3** Die gesamte Oberfläche ist in DE, FR, IT und EN verfügbar. Standard ist die Browsersprache, Fallback DE. Über einen Sprachumschalter kann jeder Besucher wechseln; die Wahl bleibt für weitere Besuche erhalten.
- **FR-4** Nach 3 aufeinanderfolgenden fehlgeschlagenen Logins kann der Gast es erst nach 5 Minuten erneut versuchen; er sieht einen entsprechenden Hinweis.
- **FR-5** Nach 5 aufeinanderfolgenden fehlgeschlagenen Logins wird das Konto gesperrt; nur der Administrator kann es reaktivieren. Der Gast sieht den Hinweis, sich beim Brautpaar zu melden. Ein erfolgreicher Login setzt den Fehlerzähler zurück.
- **FR-6** Über „Passwort vergessen“ erhält ein Gast einen neuen Magic Link (Regeln wie FR-8) an seine hinterlegte E-Mail-Adresse. Die Antwort verrät nicht, ob die E-Mail-Adresse existiert.
- **FR-7** Ein gesperrtes Konto kann sich weder einloggen noch über einen Magic Link ein Passwort setzen.
- **FR-52** Datenschutzhinweis und Impressum sind von jeder Seite aus erreichbar, aber unauffällig platziert (z. B. Fusszeile).

### F2 – Einladung & Konto

- **FR-8** Ein Magic Link ist persönlich, 14 Tage gültig und nur einmal verwendbar. Ein neu ausgelöster Link macht ältere Links desselben Gastes ungültig.
- **FR-9** Über einen gültigen Magic Link setzt der Gast sein Passwort (mindestens 10 Zeichen).
- **FR-10** Nach dem Setzen des Passworts ist der Gast eingeloggt und landet direkt auf der Gäste-Seite mit seinen berechtigten Bereichen.
- **FR-11** Ein bereits verwendeter oder abgelaufener Link führt auf eine Fehlerseite „Link nicht mehr gültig“ mit dem Hinweis, sich beim Brautpaar zu melden, und einem Link „Zur Homepage“ sowie dem Link „Neuen Link selbst anfordern“ zu „Passwort vergessen“ (ergänzt mit Story 3.5).

### F3 – Anlass-Seiten

- **FR-12** Ein Gast sieht in der Navigation nur die Bereiche, für die er eine Rolle hat (APERO, HOCHZEIT, FERIEN, WUNSCHLISTE); der Administrator sieht alle.
- **FR-13** Der direkte Aufruf eines Bereichs ohne passende Rolle wird verweigert (S4).
- **FR-14** Jeder Anlass-Bereich zeigt bewusst knappe Informationen zum Anlass (Ort, Zeit, wenige Zusatzinformationen gemäss Prototyp Version 1, siehe Addendum) in allen vier Sprachen; die Texte sind in der App hinterlegt.
- **FR-15** Jeder Anlass-Bereich hat eine Fotogalerie mit den vom Administrator hochgeladenen Fotos, mindestens mit Übersicht, Vollbildansicht und Blättern (auch per Wischen auf dem Handy). Ziel ist eine Galerie mit „Wow-Effekt“; die Gestaltung wird in der UX-Phase festgelegt.
- **FR-51** Ein eingeloggter Gast mit mindestens einer Rolle sieht eine Kurzvorstellung von Braut und Bräutigam; ohne Login ist sie nicht sichtbar.

### F4 – Rückmeldung (Zu- & Absage)

- **FR-16** Ein Gast mit mindestens einer der Rollen APERO, HOCHZEIT oder FERIEN sieht den Rückmeldedialog inkl. Anmeldeschluss.
- **FR-17** Der Dialog zeigt nur die Anlässe, für die der Gast eine Rolle hat. Pro Anlass kann er zu- oder absagen. Er gibt eine Anzahl Personen für den Haushalt an (1–10, gilt für alle Anlässe) und eine optionale Bemerkung – z. B. für abweichende Personenzahlen pro Anlass oder mehr als 10 Personen.
- **FR-18** Bis zum Anmeldeschluss kann der Gast seine Rückmeldung beliebig ändern, auch von Zu- auf Absage.
- **FR-19** Nach dem Anmeldeschluss ist der Dialog gesperrt; der Gast sieht seine Angaben und den Hinweis, sich direkt beim Brautpaar zu melden.
- **FR-20** Bei jeder Rückmeldung und jeder Änderung daran erhalten Gast und Administrator eine E-Mail mit den minimal nötigen Angaben (Anlass, Zu-/Absage, Anzahl Personen) – keine weiteren Details.

### F5 – Wunschliste (Gast)

- **FR-21** Ein Gast mit der Rolle WUNSCHLISTE sieht die noch verfügbaren Geschenke mit Icon, Text und verfügbarer Anzahl; vollständig vergebene Geschenke verschwinden aus seiner Ansicht. Er sieht nicht, wer welches Geschenk reserviert hat.
- **FR-22** Der Gast wählt ein oder mehrere Geschenke aus; bis zur Bestätigung kann er die Auswahl ändern. Die Wunschliste ist unabhängig vom Anmeldeschluss jederzeit offen.
- **FR-23** Mit der Bestätigung werden die Geschenke verbindlich reserviert und die verfügbare Anzahl pro Geschenk um eins reduziert. Die Anzahl kann nie unter null fallen, auch wenn mehrere Gäste gleichzeitig bestätigen (S3).
- **FR-24** Nach der Bestätigung erhalten Gast und Administrator eine E-Mail mit den minimal nötigen Angaben (welche Geschenke).
- **FR-25** Der Gast sieht seine reservierten Geschenke. Zurücknehmen kann er sie nicht; er sieht den Hinweis, sich beim Brautpaar zu melden.

### F6 – Gästeverwaltung (Admin)

- **FR-26** Der Administrator importiert Gäste aus einer Excel- oder CSV-Datei. Feste Spalten: Name, Vorname, E-Mail, Rollen (kommagetrennt), Sprache (DE/FR/IT/EN). Fehlerhafte Zeilen und Zeilen mit bereits vorhandener E-Mail-Adresse werden mit Grund gemeldet und nicht übernommen.
- **FR-27** Der Administrator kann einzelne Gäste erfassen, bearbeiten und löschen (Name, Vorname, E-Mail, Rollen, Sprache).
- **FR-28** Einem Gast können eine oder mehrere Rollen zugewiesen werden: ADMINISTRATOR, APERO, HOCHZEIT, FERIEN, WUNSCHLISTE. Rollen sind kumulierbar; ADMINISTRATOR sieht alles.
- **FR-29** Der Administrator kann ein Konto sperren und reaktivieren; die Reaktivierung setzt den Fehlerzähler zurück.
- **FR-30** Der Administrator löst mit einer Aktion den Versand der Einladungen (Magic Link) an alle noch nicht eingeladenen Gäste aus, jeweils in der Sprache des Gastes. Der Versand erfolgt in Etappen (NFR-18); der Administrator sieht den Fortschritt.
- **FR-31** Der Administrator sieht, welche Gäste ihren Link noch nicht eingelöst haben (inkl. abgelaufener Links), und kann pro Gast einen neuen Link auslösen.
- **FR-32** Der Administrator sieht, welche Gäste noch keine Rückmeldung gegeben haben, und kann ihnen einen Reminder senden (einzeln oder allen). Es gibt keine feste Obergrenze; pro Gast ist das Datum des letzten Reminders sichtbar.
- **FR-33** Der Administrator kann eine Rundmail mit frei formuliertem deutschem Text an alle Gäste ausgewählter Rollen senden. Der Text wird automatisch in FR, IT und EN übersetzt; jeder Gast erhält die E-Mail in seiner Sprache. Der Administrator sieht die Übersetzungen vor dem Versand und kann sie korrigieren. Der Text wird nicht gespeichert.
- **FR-34** Der Administrator setzt den gemeinsamen Anmeldeschluss für alle drei Anlässe und kann ihn ändern.
- **FR-35** _(entfällt – die Daten werden 6 Monate nach dem Fest durch manuelles Löschen von Applikation und Datenbank entfernt)_

### F7 – Wunschliste (Admin)

- **FR-36** Der Administrator kann beliebig viele Geschenke erfassen, bearbeiten und löschen und pro Geschenk die Anzahl festlegen. Er erfasst den Text auf Deutsch; die App übersetzt ihn automatisch in FR, IT und EN. Der Administrator sieht die Übersetzungen vor dem Speichern und kann sie korrigieren.
- **FR-37** Beim Erfassen wird der Administrator über feste deutsche Textbausteine pro Geschenk-Kategorie unterstützt; er kann den Text frei anpassen, danach wird er gemäss FR-36 übersetzt. _(Liste der Bausteine liefert Peter.)_
- **FR-38** Jedem neuen Geschenk wird anhand mehrsprachiger Stichwortlisten automatisch ein passendes Icon aus einer festen Icon-Auswahl zugeordnet, sonst ein Fallback-Icon. Der Administrator kann das Icon manuell ändern. Die Zuordnung erfolgt ohne KI.
- **FR-39** Der Administrator sieht die ganze Wunschliste mit offenen und reservierten Geschenken.
- **FR-40** Der Administrator sieht die reservierten Geschenke pro Gast.
- **FR-41** Der Administrator kann eine Reservation aufheben; die verfügbare Anzahl erhöht sich entsprechend und das Geschenk erscheint wieder bei den Gästen.

### F8 – Fotos (Admin)

- **FR-42** Der Administrator kann pro Bereich (APERO, HOCHZEIT, FERIEN) mehrere Fotos auf einmal hochladen und einzelne Fotos löschen. Formate JPG, PNG und HEIC, maximal 20 MB pro Foto.

### F9 – Dashboard (Admin)

- **FR-43** Der Administrator sieht alle Rückmeldungen (Zu- und Absagen), sortierbar nach Name, Vorname und Anlass, inkl. Anzahl Personen und Bemerkung.
- **FR-44** Das Dashboard zeigt Kennzahlen: Zusagen mit Personenzahl, Absagen und offene Rückmeldungen pro Anlass, reservierte Geschenke, nicht eingelöste Links.

### F10 – Vorschau & Go-live

- **FR-45** Bis zum Go-live sehen Besucher unter `/` immer die bestehende Platzhalterseite (Inhalt gemäss `platzhalter/`), und zwar unter derselben Adresse wie die App; die App liegt in einem eigenen Bereich darunter (z. B. `/produktion`).
- **FR-46** Die App ist bis zum Go-live in einem eigenen Bereich erreichbar, geschützt durch einen gemeinsamen Vorschau-Login; der Zugang wird per Cookie 30 Tage gemerkt.
- **FR-47** Nach dem Vorschau-Login funktioniert die App vollständig, inkl. persönlicher Logins und Rollen.
- **FR-48** Der Go-live erfolgt per Umkonfiguration ohne Code-Änderung: Der Vorschau-Login entfällt und Besucher sehen unter `/` die Homepage der App statt der Platzhalterseite. _(Die App liefert den Platzhalter bis zum Go-live selbst unter `/` aus; mit dem Go-live entfällt er automatisch – siehe Architektur AD-15.)_
- **FR-49** Vor dem Go-live können alle Testdaten (Gäste, Rückmeldungen, Reservationen, Fotos, Geschenke) zurückgesetzt werden; das Administratorkonto bleibt erhalten.
- **FR-50** Das erste Administratorkonto wird direkt angelegt, ohne Magic Link; die Zugangsdaten kommen ausschliesslich aus der Laufzeitkonfiguration (Umgebungsvariable/Secret).

## Nicht-funktionale Anforderungen

### Sicherheit & Datenschutz

- **NFR-1** Der Zugriff erfolgt ausschliesslich über TLS mit automatisch erneuertem Zertifikat.
- **NFR-2** Passwörter werden nur als sicherer Hash gespeichert; Secrets (DB, SMTP, Übersetzungs-API, Admin-Zugang) stehen weder im Code noch im Image, sondern kommen zur Laufzeit aus Umgebungsvariablen/Secrets.
- **NFR-3** Die Rollenprüfung erfolgt serverseitig für jede Seite und jeden API-Aufruf (S4).
- **NFR-4** E-Mails enthalten nur die minimal nötigen Informationen.
- **NFR-5** Personendaten werden nur für die Hochzeit verwendet und spätestens 6 Monate nach dem Fest gelöscht. Texte an die Übersetzungs-API enthalten keine Personendaten.
- **NFR-16** Die App erreicht mindestens das Sicherheitsniveau des Platzhalters (u. a. `X-Content-Type-Options`, `Referrer-Policy`, keine Server-Versionsangaben; Container ohne root und möglichst read-only) und ergänzt eine Content-Security-Policy sowie ab dem Go-live HSTS (vorher nicht, weil der Platzhalter auf demselben Host per HTTP läuft).
- **NFR-17** Die Darstellung hat zur Laufzeit keine Abhängigkeit von Drittanbietern (Schriften, Skripte, Styles werden selbst ausgeliefert). Externe Dienste (E-Mail, Übersetzung) werden nur mit kostenlosen Konten genutzt.

### Benutzbarkeit

- **NFR-6** Responsives Design: Der Gästebereich ist mobile-first gestaltet und auf Smartphone, Tablet und PC voll nutzbar – insbesondere auf dem Handy. Der Admin-Bereich ist für den PC mit grossem Browserfenster optimiert und auf dem Handy bedienbar. Unterstützt werden die aktuellen Versionen der gängigen Browser (Chrome, Safari, Firefox, Edge).
- **NFR-7** Alle Gäste-Oberflächen und E-Mails sind in DE, FR, IT und EN verfügbar. Ausnahme: Die bestehende Platzhalterseite (nur DE) bis zum Go-live.
- **NFR-15** Tonalität: Das Brautpaar spricht als „wir“ und duzt die Gäste („ihr“); deutsche Texte in Schweizer Schreibweise (ss statt ß).

### Änderbarkeit

- **NFR-8** Die grafische Gestaltung (Farben, Schriften, Bilder, Layout) lässt sich anpassen, ohne die Fachlogik zu ändern – das Brautpaar wird mehrere Designrunden wünschen.

### Betrieb & Zuverlässigkeit

- **NFR-9** Die App läuft mit MariaDB ab 10.11 und ohne Code-Änderung mit PostgreSQL.
- **NFR-10** Auslieferung als Docker-Image; pro Release wird ein neues Image gebaut und exportiert.
- **NFR-11** Im Monat vor dem Anmeldeschluss weniger als 3 Ausfälle (S5). Die Datenbank wird täglich gesichert (bestehendes Backup über die Synology).
- **NFR-12** Seiten laden auf dem Handy über eine normale Mobilfunkverbindung in unter 3 Sekunden; Fotos werden für die Anzeige verkleinert.
- **NFR-14** Die App schreibt übliche Anwendungslogs, sodass Fehler nachvollzogen und behoben werden können; Logs enthalten keine Passwörter oder Magic-Link-Tokens.
- **NFR-18** Massenmails (Einladungen, Reminder, Rundmail) werden über das Infomaniak-Konto (SMTP) einzeln pro Empfänger und gedrosselt in Etappen von 50 E-Mails mit Pause versendet. Das Tageskontingent von 500 E-Mails wird eingehalten: Ist es erreicht, läuft der Versand am nächsten Tag weiter. Etappengrösse, Pause und Tageskontingent sind konfigurierbar; fehlgeschlagene E-Mails werden dem Administrator angezeigt. **Risiko:** Zustellbarkeit (Spam-Einstufung, SPF/DKIM) ist vor M2 per Testversand zu prüfen.

### Qualität

- **NFR-13** Die Testabdeckung liegt über 80 %; der Code ist sauber und dokumentiert.

## Offene Punkte

| Punkt | Verantwortlich | Spätestens |
|---|---|---|
| Liste der Textbausteine pro Geschenk-Kategorie (FR-37) | Peter | vor Umsetzung der Stories zu F7 |
| Infomaniak-Zugangsdaten und Testversand zur Zustellbarkeit (NFR-18) | Peter | vor M2 (Einladungsversand) |
| Zweiter Faktor (TOTP) für den Administrator | Peter | nach v1 wieder aufgreifen |
