# Epic 2 Context: Gästeverwaltung: Peter pflegt Haushalte, Rollen und Konten

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Peter (einziger Administrator) bringt die vollständige Gästeliste von rund 60–80 Haushalten in die App, bevor eingeladen wird: Er importiert sie aus Excel/CSV in drei Schritten mit Vorschau, erfasst, bearbeitet und löscht einzelne Gäste, vergibt kumulierbare Rollen und sperrt bzw. reaktiviert Konten. Ein „Gast“ ist immer ein Haushalt mit genau einem Konto und einer E-Mail-Adresse. Das Epic legt die Datenbasis (Haushalt in `gaeste`, Konto mit Rollen und Sprache in `zugang`), auf der Einladungsversand (Epic 3), Rückmeldung (Epic 5) und Wunschliste (Epic 6) aufbauen.

## Stories

- Story 2.1: Gäste-Liste und Gast erfassen/bearbeiten
- Story 2.2: Gast löschen sowie Konto sperren und reaktivieren
- Story 2.3: Gästeliste aus Excel oder CSV importieren

## Requirements & Constraints

- Gast-Stammdaten: Name, Vorname, E-Mail, Rollen, Sprache (DE/FR/IT/EN). Die Sprache ist die Profilsprache für alle späteren Mails; der Sprachumschalter ändert sie nicht.
- Rollen: APERO, HOCHZEIT, FERIEN, WUNSCHLISTE, ADMINISTRATOR, beliebig kumulierbar, mindestens eine pro Gast. ADMINISTRATOR sieht alles (nur über die `RoleHierarchy`, nicht anderswo fest verdrahtet). `Rolle` bleibt ein erweiterbares Enum (eine spätere SUPERADMIN-Rolle ist denkbar).
- E-Mail-Adressen sind eindeutig, ohne Rücksicht auf Gross-/Kleinschreibung.
- Rollen werden in der Praxis nicht entzogen. Wird eine Anlass-Rolle trotzdem entfernt, bleiben bestehende Antworten unverändert, ohne Sonderlogik.
- Sperren: Ein gesperrtes Konto kann sich nicht einloggen. Reaktivieren hebt die Sperre auf und setzt den Fehlversuchszähler auf null. Nur der Administrator kann reaktivieren.
- Das Admin-Konto aus der Konfiguration hat keinen Haushalt, erscheint nicht in der Gäste-Liste und kann weder gesperrt noch gelöscht werden.
- Import: feste Spalten Name, Vorname, E-Mail, Rollen (kommagetrennt), Sprache; Formate `.xlsx` und `.csv`. Fehlerhafte Zeilen sowie Duplikate (in der App vorhanden oder innerhalb der Datei) werden mit Grund gemeldet und nicht übernommen. Vor der Bestätigung wird nichts gespeichert. Beim Import wird keine Mail versendet; neue Gäste haben den Status „Nicht eingeladen“.
- Personendaten nur so weit nötig; keine E-Mail-Adressen, Passwörter oder Tokens im Log.
- Rollenprüfung serverseitig für jede neue Route und Aktion; der bestehende Rollenmatrix-Test muss alle neuen Routen abdecken.
- Admin-Oberfläche: für PC optimiert, auf dem Handy bedienbar. Admin-Texte laufen über Message-Keys, gepflegt wird nur DE.
- Testabdeckung über 80 %; Integrationstests laufen gegen MariaDB und PostgreSQL.

## Technical Decisions

- **Datenbesitz:** `zugang` besitzt das Konto (E-Mail, Rollen, Sprache, Passwort-Hash, Sperre, Fehlversuchszähler). `gaeste` besitzt den Haushalt (Name, Vorname, Einladungsstatus, `konto_id`). `gaeste` hängt von `zugang` ab, nie umgekehrt, und greift nur über den `zugang`-Service mit DTOs zu, nie über Entities oder Repositories.
- Gast anlegen: Haushalt und Konto (ohne Passwort) in **einer** Transaktion.
- Gast löschen: `gaeste` veröffentlicht ein `ApplicationEvent` `KontoWirdGeloescht`, auf das spätere Bereiche (Rückmeldungen, Reservationen) reagieren. Keine direkten Aufrufe gegen die Abhängigkeitsrichtung.
- Sperre und Rollenänderung beenden bestehende Sessions des Kontos (Sessions im Arbeitsspeicher, eine App-Instanz).
- Veränderbare Entities tragen `@Version`; gleichzeitige Änderung führt zu einer verständlichen Konfliktmeldung, alles-oder-nichts.
- Schemaänderungen nur als portable Flyway-Migrationen in `db/migration`, nur JPA, kein DB-spezifisches SQL.
- Zeitpunkte in UTC speichern, Anzeige in `Europe/Zurich`.
- URLs unter `/admin/**` (nur ADMINISTRATOR); Services zusätzlich mit `@PreAuthorize`. Allfällige JSON-Endpunkte unter `/api/**` nutzen dieselben Services.
- Alle Aktionen als POST mit CSRF und Post/Redirect/Get mit Flash-Meldung; keine Fachlogik in Controllern oder Templates.
- Import-Bibliothek für Excel/CSV ist noch offen: in Story 2.3 wählen und im Code begründen. Upload-Grenzen und temporäre Dateien gemäss bestehender Multipart-Konfiguration.
- Templates: nur Message-Keys, keine Hex-Werte, keine Inline-Styles, kein Inline-Script (CSP `'self'`, Daten an Skripte über `data-*`). Admin-Layout auf Tabler-Basis.
- ArchUnit-Test (Schichten, Fremdzugriffe, Zyklenfreiheit) bricht bei Verstoss den Build.

## UX & Interaction Patterns

- Funktion und Verhalten sind verbindlich, das Aussehen ist vorläufig. Mit `(offen)` markierte Punkte werden mit vernünftiger Annahme umgesetzt und blockieren nicht.
- **Gäste-Liste (Variante B):** Spalten Haushalt · E-Mail · Sprache · Rollen (Kürzel-Badges A/H/F/W/AD mit vollem Namen als `aria-label`) · Einladung (Status-Chip) · ⋯. Die Spalte „Rückmeldung x/y beantwortet“ folgt erst mit Epic 5. Kopf-Aktionen: Importieren · + Gast (· Einladungen senden ab Epic 3). Keine Bulk-Checkboxen, keine Kartenansicht auf dem Handy (Tabelle horizontal scrollbar).
- Filter-Tabs per URL-Parameter mit Trefferzahl (unabhängig von der Suche): Alle · Nicht eingeladen · Gesperrt. Suche über Name, Vorname, E-Mail. Serverseitige Sortierung per Spaltenkopf-Link mit ▲/▼ und `aria-sort`; keine Pagination bis 200 Zeilen; leere Werte „–“.
- Sidebar zeigt die Anzahl Haushalte neben „Gäste“.
- Status-Chips mit festen Wörtern, nie nur Farbe: „Nicht eingeladen“ · „Link offen · n T.“ · „Link abgelaufen“ · „Passwort gesetzt“ · „Gesperrt“.
- ⋯-Menü: Bearbeiten · (Neuen Link senden ab Epic 3) · Sperren/Reaktivieren · Löschen; destruktive Einträge unten und rot, immer mit Bestätigungsdialog (Titel als Frage, nennt Objekt und Folgen, Fokus startet auf „Abbrechen“).
- Gast-Formular als Seitenpanel (rechts, darunter Offcanvas) oder eigene Seite (offen). ADMINISTRATOR-Vergabe nur mit Rückfrage (offen). Formularfehler: Eingaben bleiben erhalten, Zusammenfassung oben und Fehler am Feld.
- Texte: Empty State „Noch keine Gäste. Importiere deine Gästeliste oder erfasse einen Gast.“ mit Aktion; Filter ohne Treffer „Keine Haushalte in diesem Filter.“ + „Filter zurücksetzen“. Peter wird geduzt; Erfolgsmeldungen konkret, z. B. „70 Gäste importiert, 2 übersprungen.“
- **Import in 3 Schritten (Stepper):** (1) Datei per Klick oder Drag & Drop, falsche Typen sofort abgewiesen; unlesbar/fehlende Spalten → „Diese Datei können wir nicht lesen. Erlaubt sind .xlsx und .csv mit den Spalten Name, Vorname, E-Mail, Rollen, Sprache.“ (2) Vorschau mit Zusammenfassungskacheln (übernommen / Fehler / Anzahl pro Sprache), alle Zeilen, Fehlerzeilen rot mit Grund-Chip („E-Mail doppelt (Zeile 9)“, „Rolle ‚BRUNCH‘ unbekannt“, „E-Mail fehlt“, „Sprache ungültig“), Filter „nur Fehler“, Zurück möglich. (3) „n Gäste übernehmen“; ohne gültige Zeile deaktiviert mit „Keine gültigen Zeilen“. „Vorlage herunterladen“ ist offen und kein Kriterium.
- Barrierefreiheit WCAG 2.2 AA als Messlatte (sichtbarer Fokus, Labels, Dialoge mit Fokusfalle, `aria-live` für Erfolgsmeldungen).

## Cross-Story Dependencies

- Baut auf Epic 1 auf: Admin-Layout, Login mit Admin-Konto aus der Konfiguration, Login-Prüfung gesperrter Konten (Story 1.4), Rollenmatrix-Test, ArchUnit, 403/404-Seiten.
- Story 2.1 legt Haushalt- und Konto-Erweiterung (Rollen, Sprache) sowie die Gäste-Liste an; Story 2.2 und 2.3 setzen darauf auf.
- Story 2.2 führt den Fehlversuchszähler und das Sperrfeld am Konto ein; Epic 3 nutzt sie für die Login-Sperre (3 bzw. 5 Fehlversuche).
- Das Event `KontoWirdGeloescht` wird in Epic 5 (Rückmeldungen) und Epic 6 (Reservationen) konsumiert.
- Einladungsstatus wird hier nur als „Nicht eingeladen“ gesetzt; Magic Link, Versand und die übrigen Status-Werte sowie „Neuen Link senden“ und „Einladungen senden“ kommen mit Epic 3.
