---
title: EXPERIENCE – Hochzeits-App Jana & Claudio
status: draft
created: 2026-11-29
updated: 2026-12-06
sources:
  - ../../prds/prd-wedding-2026-11-29/prd.md
  - ../../prds/prd-wedding-2026-11-29/addendum.md
---

# Hochzeits-App Jana & Claudio – Experience Spine

> Entwurf im Fast Path (Memlog 2026-12-06): Nicht entschiedene Punkte sind als `[ASSUMPTION: …]` markiert und von Peter noch zu bestätigen. Visuelle Werte stehen in `DESIGN.md`; hier wird nur darauf verwiesen (`{colors.…}`, `{typography.…}`).

## Foundation

- **Plattform:** Webapplikation, responsive; keine native App. Server-rendered mit **Spring Boot + Thymeleaf + Bootstrap 5**; der Admin-Bereich nutzt **Tabler** (MIT) als Komponenten- und Layoutbasis.
- **Zwei Oberflächen, ein Kontosystem:** Gäste und Administrator loggen sich mit derselben Maske (E-Mail + Passwort) ein; die Rolle ADMINISTRATOR schaltet den Admin-Bereich frei und sieht zusätzlich alle Gästebereiche (FR-12). `[ASSUMPTION: Nach dem Login landet ein ADMINISTRATOR in der Admin-Übersicht; ein Link „Gästeansicht“ in der Sidebar öffnet die Gäste-Seite, ein Link „Admin“ in der Gäste-Navigation führt zurück.]`
- **Admin:** desktop-optimiert ab ca. 1280 px (`{spacing.admin-desktop-min}`), auf dem Handy bedienbar mit horizontal scrollbaren Tabellen, **keine Kartenansicht**.
- **Gästebereich:** mobile-first; die meisten Gäste kommen über den Link in der E-Mail auf dem Handy.
- **Platzhalter:** bis zum Go-live unter `/` unverändert ausgeliefert (FR-45); er ist nicht Teil dieser Spezifikation.
- **JavaScript sparsam:** Kernfunktionen (Login, Rückmeldung, Reservation, Admin-Formulare) funktionieren als normale Formular-Posts mit Redirect (Post/Redirect/Get). JS ergänzt nur: Galerie (PhotoSwipe v5), Countdown, Fortschrittsaktualisierung, Seitenpanel, Bestätigungsdialoge. `[ASSUMPTION]`
- **Reihenfolge der Umsetzung:** zuerst Admin-Gerüst, danach Gästebereich (Memlog).

Visuelle Referenzen (Spine gewinnt bei Konflikt):
- `.working/admin-gaeste-varianten.html` – Admin-Übersicht (Tab „0“) und **Variante B** (gewählt); Variante A und „A auf dem Handy“ sind verworfen.
- `.working/admin-ablaeufe.html` – Import (3 Schritte), Einladungsversand, Wunschliste-Admin. Der Button „Pausieren“ im Mock ist durch Entscheid überholt (nur Abbrechen).
- `imports/extract-prototyp-v1.md` – Aufbau, Komponenten und Ton des Gästebereichs (V1).
- `imports/research-inspiration.md` – Tabler, SaaS-Muster, PhotoSwipe.

## Information Architecture

### Öffentlich und Zugang

| Fläche | Erreicht über | Zweck |
|---|---|---|
| Vorschau-Login | jeder Aufruf der App vor Go-live | gemeinsames Passwort hält Zufallsbesucher fern; Cookie 30 Tage (FR-46). `[ASSUMPTION: Gestaltung wie guest-login-card, nur DE, ein Passwortfeld.]` |
| Homepage | `/` nach Go-live | Namen, Datum, Countdown, Button „Anmelden“; **ohne Ort** (FR-1). Countdown wie Platzhalter (Ziel 07.08.2027 00:00, konfigurierbar; am Tag „Heute ist unser grosser Tag!“, danach „Wir haben Ja gesagt.“) – entschieden, Peter 2026-12-12. `[ASSUMPTION: og:image = Paarfoto ohne Ortsbezug.]` |
| Login | Homepage › „Anmelden“, Link aus Fehlerseiten | E-Mail + Passwort (FR-2); Sperrhinweise (FR-4, FR-5) |
| Passwort vergessen | Login › „Passwort vergessen?“ | E-Mail eingeben → neutrale Bestätigung (FR-6) |
| Passwort setzen | Magic Link aus E-Mail | Passwort (mind. 10 Zeichen) zweimal eingeben → eingeloggt auf der Gäste-Seite (FR-9, FR-10) |
| Link nicht mehr gültig | verbrauchter/abgelaufener Magic Link | Hinweis „meldet euch bei uns“ + „Zur Homepage“ + „Neuen Link selbst anfordern“ (FR-11) |
| Kein Zugriff (403) | Direktaufruf eines Bereichs ohne Rolle | neutraler Hinweis + Link zur Gäste-Seite (FR-13) |
| Seite nicht gefunden (404) | unbekannter Pfad | echte 404-Seite (Addendum) |
| Datenschutz, Impressum | Footer jeder Seite | unauffällig erreichbar (FR-52) |

### Gästebereich (nach Login)

**Entschieden (Peter, 2026-12-23):** Homepage und Gäste-Seite sind **eine gemeinsame Seite**. Ohne Login zeigt sie Namen, Datum, Countdown und „Anmelden“; nach dem Login kommen darunter die eigenen Bereiche dazu (Story 4.1). „Gäste-Seite“ meint im Folgenden diese Seite für eingeloggte Gäste.

Die **Gäste-Seite** ist wie V1 ein One-Pager mit fixer Navigation; der Server rendert **nur Sektionen, für die der Gast eine Rolle hat** (nicht bloss versteckt). `[ASSUMPTION: Jeder Bereich hat zusätzlich eine eigene URL (z. B. /gaeste/hochzeit), die auf den Anker springt; ohne Rolle → 403.]`

| Sektion | Sichtbar mit Rolle | Inhalt |
|---|---|---|
| Hero + Countdown | jede Rolle | persönlicher Gruss mit Haushaltsname `[ASSUMPTION]`, Namen, Datum; Anmeldeschluss gut sichtbar (UJ-1) |
| Brautpaar | mind. eine Rolle (FR-51) | Kurzvorstellung Braut und Bräutigam |
| Apéro | APERO | Info-Karte (Ort, Zeit, wenige Zusatzinfos, FR-14), Galerie (FR-15) |
| Hochzeit | HOCHZEIT | dito |
| Ferien | FERIEN | Info-Karte mit Fakten-Liste, Galerie |
| Rückmeldung | APERO, HOCHZEIT oder FERIEN (FR-16) | **ein** Dialog für alle berechtigten Anlässe (FR-17). `[ASSUMPTION: eigene Sektion nach den Anlässen; „Jetzt antworten“ in jeder Info-Karte scrollt dorthin.]` |
| Wunschliste | WUNSCHLISTE | verfügbare Geschenke, Auswahl, Bestätigung; „Eure Reservationen“ (FR-21–25) |
| Footer | immer | Abmelden, Datenschutz, Impressum |

Navigation: Brautpaar · Apéro* · Hochzeit* · Ferien* · Rückmeldung* · Wünsche* · Sprachumschalter · Abmelden (* nur mit Rolle). Scrollspy markiert die aktive Sektion.

### Admin-Bereich (Variante B)

Sidebar-Reihenfolge: Übersicht · Gäste · Rückmeldungen · Wunschliste · Fotos · Rundmail · Einstellungen · (Gästeansicht, Abmelden). Zähler neben Gäste (Haushalte) und Wunschliste (Geschenke).

| Fläche | Erreicht über | Zweck |
|---|---|---|
| **Übersicht** | Login (Admin), Sidebar | KPI-Kachel pro Anlass (Zusage/Absage/offen, Personen + Haushalte) + Wunschliste-Kachel; „Was ist zu tun?“ mit Direktaktionen; „Letzte Aktivitäten“; Untertitel Anmeldeschluss + Resttage (FR-44). `[ASSUMPTION: Reihenfolge Apéro · Hochzeit · Ferien · Wunschliste, dann Zu-tun | Aktivitäten – unbestätigt.]` |
| **Gäste** | Sidebar, Übersicht › Zu-tun | Stammdaten, Rollen, Einladungsstatus. Filter-Tabs Alle · Nicht eingeladen `[ASSUMPTION]` · Link offen · Gesperrt; Suche; Spalten Haushalt · E-Mail · Sprache · Rollen · Einladung · **Rückmeldung „x/y beantwortet“** (Brücke) · ⋯. Kopf-Aktionen: Importieren · + Gast · **Einladungen senden** (primär). |
| Gast erfassen / bearbeiten | Gäste › „+ Gast“ bzw. Zeile/⋯ › Bearbeiten | Name, Vorname, E-Mail, Rollen, Sprache (FR-27, FR-28); Aktionen Neuen Link senden, Sperren/Reaktivieren, Löschen. `[ASSUMPTION: als admin-side-panel wie bei der Wunschliste; zeigt zusätzlich Einladungsstatus, letzten Reminder und reservierte Geschenke read-only.]` |
| Gäste importieren | Gäste › Importieren | 3 Schritte: Datei wählen → Vorschau prüfen → Übernehmen (FR-26) |
| Einladungen senden | Gäste › Einladungen senden | Vorschau & bestätigen → Versand in Etappen (FR-30) |
| **Rückmeldungen** | Sidebar, KPI-Kachel, Zelle „x/y beantwortet“ | sortierbare Liste der Zu-/Absagen (FR-43) mit Anlass-Tabs Alle · Apéro · Hochzeit · Ferien und Status-Filter Alle · Zusage · Absage · **Keine Rückmeldung** (Brücke); Spalten Name · Vorname · Anlass · Status · Pers. · Bemerkung · Datum · Letzter Reminder `[ASSUMPTION: Reminder-Datum hier statt auf Gäste]`; Aktion **„Reminder an alle ohne Rückmeldung“** + pro Zeile „Reminder senden“ (FR-32). |
| **Wunschliste** | Sidebar | Umschalter **Geschenke** / **Pro Gast** (FR-39, FR-40); Liste mit Icon, Titel, Text, „Reserviert x / y“, Status offen/teilweise/vergeben; Seitenpanel „Geschenk erfassen/bearbeiten“ (FR-36–38); Reservation aufheben (FR-41). |
| Fotos | Sidebar | Upload und Löschen pro Bereich (FR-42). Nur spine-beschrieben, siehe unten. |
| Rundmail | Sidebar | freier deutscher Text → Übersetzungen → Versand an Rollen (FR-33). Nur spine-beschrieben. |
| Einstellungen | Sidebar | Anmeldeschluss (FR-34), Testdaten zurücksetzen (FR-49). Nur spine-beschrieben. |
| Versandfortschritt | nach Bestätigung eines Massenversands; Übersicht-Hinweis solange aktiv | Etappe x/y, Fehlerliste, Abbrechen (NFR-18) – gemeinsame Ansicht für Einladungen, neue Links, Reminder, Rundmail |

**Brücken zwischen Gäste und Rückmeldungen (Entscheid):** Statusspalte „x/y beantwortet“ auf Gäste (Klick → Rückmeldungen gefiltert auf diesen Haushalt `[ASSUMPTION]`); Filter „Keine Rückmeldung“ + Reminder auf Rückmeldungen. Die KPI-Kacheln der Übersicht verlinken auf Rückmeldungen mit vorgewähltem Anlass `[ASSUMPTION]`.

**Fotos (nur Spine) `[ASSUMPTION]`:** Tabs Apéro · Hochzeit · Ferien mit Fotozähler. Oben `admin-dropzone` „Fotos hierher ziehen oder auswählen“ (Mehrfachauswahl; JPG, PNG, HEIC; max. 20 MB). Während des Uploads Liste pro Datei mit Fortschritt; abgelehnte Dateien mit Grund („zu gross“, „Format nicht unterstützt“). Darunter Raster der Vorschaubilder in Upload-Reihenfolge, je mit Löschen-Icon (Bestätigungsdialog). Keine Sortierung, keine Bildtexte, kein Album-Cover in v1. Die App erzeugt beim Upload verkleinerte Fassungen (Kachel + Vollbild) und speichert Breite/Höhe für PhotoSwipe; HEIC wird für die Anzeige umgewandelt.

**Rundmail (nur Spine) `[ASSUMPTION]`:** Eine Seite, zwei Karten wie beim Einladungsversand. Links: Empfänger über `admin-choice-pills` (APERO · HOCHZEIT · FERIEN · WUNSCHLISTE; Mehrfachwahl = Vereinigung) mit Live-Zähler „34 Haushalte“; Betreff und Text auf Deutsch; Hinweis „Bitte keine Personendaten in den Text – er geht an den Übersetzungsdienst“ (NFR-5); Button „Übersetzen“ → je eine `admin-translation-row` für Betreff und Text in FR/IT/EN (auto/bearbeitet); Vorschau pro Sprache mit Empfängerzahl; „Testmail an mich“; Primär „Rundmail an 34 Haushalte senden“. Rechts der Versandfortschritt. Hinweis im Kopf: „Der Text wird nicht gespeichert.“ Verlassen der Seite mit Text → Rückfrage.

**Einstellungen (nur Spine) `[ASSUMPTION]`:** Karte „Anmeldeschluss“: Datumsfeld, Anzeige „noch n Tage“, Speichern mit Bestätigung, wenn das neue Datum in der Vergangenheit liegt („Rückmeldungen werden sofort gesperrt“). Karte „Testdaten zurücksetzen“ (Gefahrenzone, roter Rahmen): nur sichtbar, solange die App im Vorschau-Modus läuft; listet, was gelöscht wird (Gäste, Rückmeldungen, Reservationen, Fotos, Geschenke), Admin-Konto bleibt; Bestätigung durch Eintippen von „ZURÜCKSETZEN“. Karte „Status“ (read-only): Vorschau-Modus aktiv/Go-live, Versand-Konto erreichbar. Kein Go-live-Schalter in der UI (FR-48: Umkonfiguration).

## Voice and Tone

- **Gäste:** Das Brautpaar spricht als **„wir“** und spricht Gäste mit **„ihr“** an – durchgehend, auch bei Einzelpersonen-Haushalten und auf Login/Formularen. `[ASSUMPTION: V1 mischte „du“ (Login, RSVP) und „ihr“; da ein Konto ein Haushalt ist, wird überall „ihr“ verwendet.]` FR „vous“, IT „voi“, EN „you“. Herzlich, knapp, leicht verspielt; Schweizer Schreibweise (ss statt ß; „Apéro“, „Velo“, „Nachtessen“); Gedankenstriche und Guillemets «…».
- **Admin:** sachlich, Deutsch, Verben und Zahlen; Peter wird geduzt („du“), Hilfetexte kurz. `[ASSUMPTION: Admin-UI nur auf Deutsch.]`
- **Fehler:** sagen, was passiert ist und was man tun kann; nie technische Codes vor Gästen; Gäste werden bei Sperren und Ausnahmen an das Brautpaar verwiesen.

| Do | Don't |
|---|---|
| „Seid ihr dabei?“ – „Ja, gerne“ / „Leider nicht“ | „Bitte bestätigen Sie Ihre Teilnahme.“ / „Bist du dabei?“ |
| „Danke! Eure Antwort ist gespeichert. Ihr bekommt gleich eine Bestätigung per E-Mail.“ | „Erfolgreich gespeichert ✓“ |
| „Bitte gebt uns bis am 31. Mai 2027 Bescheid. Bis dahin könnt ihr eure Antwort jederzeit ändern.“ | „Deadline: 2027-05-31“ |
| „Die Anmeldung ist geschlossen. Möchtet ihr etwas ändern? Meldet euch direkt bei uns.“ | „Formular gesperrt.“ |
| „Dieser Link ist nicht mehr gültig. Meldet euch bei uns – wir schicken euch gerne einen neuen.“ | „Token expired (401).“ |
| Admin: „70 Gäste importiert, 2 übersprungen.“ | Admin: „Import-Job erfolgreich abgeschlossen!“ |
| Admin: „14 Haushalte ohne Rückmeldung“ | Admin: „Es gibt noch 14 offene Datensätze.“ |

Eyebrows klein und poetisch („zum Anstossen“, „das Fest“, „danach geht’s weiter“, „mit Dank“, „seid dabei“).

## Component Patterns

Verhaltensregeln. Visuelle Spezifikation in `DESIGN.md › Components` (gleiche Namen).

### Admin

| Komponente | Einsatz | Verhalten |
|---|---|---|
| admin-sidebar | alle Admin-Seiten | aktive Seite markiert; Zähler serverseitig bei jedem Seitenaufruf; unter `lg` als Top-Navigation mit Hamburger (Tabler-Standard). |
| admin-kpi-card | Übersicht | ganze Kachel ist Link auf Rückmeldungen (Anlass vorgewählt) bzw. Wunschliste `[ASSUMPTION]`; Balkenanteile in Haushalten, Hauptzahl in Personen. |
| admin-todo-list | Übersicht | nur Einträge mit Zahl > 0; Button startet direkt den passenden Ablauf (z. B. „Reminder senden“ → Versandvorschau mit vorausgewählten Empfängern; „Neue Links senden“ → Versandvorschau „Neue Links“ an alle mit offenem/abgelaufenem Link). Nie Versand ohne Vorschau. |
| admin-activity-list | Übersicht | die letzten 10 Ereignisse (Rückmeldung, Reservation, Passwort gesetzt, Sperre) `[ASSUMPTION]`, neueste oben, relative Zeit („heute 09:12“, „gestern“). |
| admin-filter-tabs | Gäste, Rückmeldungen | Tab = Filter per URL-Parameter (teilbar, Zurück-Taste funktioniert); Zähler zeigt Treffer pro Tab unabhängig von der Suche. |
| admin-table | alle Listen | Sortierung per Klick auf Spaltenkopf (Link, serverseitig), zweiter Klick kehrt um; Rückmeldungen sortierbar nach Name, Vorname, Anlass (FR-43). Keine Pagination bei ≤ 200 Zeilen `[ASSUMPTION]`; Kopfzeile bleibt beim Scrollen stehen. Auf schmalen Screens horizontal scrollbar, erste Spalte fixiert `[ASSUMPTION]`. |
| admin-status-chip | Gäste, Rückmeldungen, Wunschliste, Import, Versand | feste Wörter: Einladung „Nicht eingeladen“ (neutral) · „Link offen · n T.“ (wait) · „Link abgelaufen“ (no) · „Passwort gesetzt“ (ok) · „Gesperrt“ (no); Rückmeldung „Zusage“ · „Absage“ · „offen“; Wunsch „offen“ · „teilweise“ · „vergeben“; Import „OK“ / Grund; Übersetzung „auto“ · „bearbeitet“. |
| admin-role-badge | Gäste, Gast-Panel | im Panel als Checkboxen mit vollem Namen; ADMINISTRATOR nur mit Rückfrage vergebbar `[ASSUMPTION]`. |
| admin-row-menu (⋯) | Gäste, Wunschliste | Dropdown: Bearbeiten · Neuen Link senden · Sperren/Reaktivieren · Löschen; destruktive Einträge unten, rot, immer mit `admin-confirm-modal`. |
| admin-stepper | Import | zeigt Schritt; Zurück möglich bis vor „Übernehmen“; nichts wird vor Schritt 3 gespeichert. |
| admin-dropzone | Import, Fotos | Klick öffnet Dateiauswahl, Drag & Drop als Zusatz; falsche Dateitypen sofort mit Hinweis abgewiesen. |
| admin-summary-tiles | Import, Versand | Zahlen aus der Prüfung (übernommen / Fehler / Sprachen) bzw. Empfänger / Etappen / Dauer. |
| admin-mail-preview | Einladungen, Reminder, Neue Links, Rundmail | Sprach-Pillen schalten die Vorschau; Beispielname = erster Empfänger dieser Sprache `[ASSUMPTION]`; Link-Button ist in der Vorschau inaktiv. |
| admin-progress + admin-batch-cell | Versandfortschritt | aktualisiert sich ca. alle 5 s ohne Neuladen `[ASSUMPTION]`; Countdown „nächste Etappe in 0:42“; bleibt nach Abschluss mit Ergebnis stehen. |
| admin-error-list | Versandfortschritt | pro Fehler Name, E-Mail, Grund; Aktionen „E-Mail korrigieren“ (öffnet Gast-Panel) und „Erneut senden“ (Einzelversand). |
| admin-side-panel | Wunschliste, Gast | öffnet rechts neben der Liste, Liste bleibt sichtbar; ✕/Esc/„Abbrechen“ schliesst – mit Rückfrage bei ungespeicherten Änderungen; nach Speichern schliesst es und die Zeile wird kurz hervorgehoben. |
| admin-icon-picker | Geschenk-Panel | Vorschlag aus Stichwortliste (ohne KI, FR-38) vorausgewählt, Hinweis „Vorgeschlagen wegen Stichwort ‚Kaffee‘“; Klick wählt anderes Icon; ohne Treffer Fallback „gift“. |
| admin-choice-pills | Kategorie, Vorschau-Sprache, Rundmail-Rollen | Kategorie fügt den deutschen Textbaustein ein (überschreibt nur leere bzw. unveränderte Felder `[ASSUMPTION]`); „Frei“ fügt nichts ein. |
| admin-translation-row | Geschenk-Panel, Rundmail | Übersetzung per Button „Übersetzen“; Chip „auto“ wechselt bei Handkorrektur zu „bearbeitet“; ändert sich der deutsche Text danach, erscheint „Deutscher Text geändert – neu übersetzen?“ `[ASSUMPTION]`; Dienst nicht erreichbar → Felder leer, Pflicht von Hand. |
| admin-confirm-modal | Löschen, Sperren, Reservation aufheben, Massenversand, Abbrechen, Zurücksetzen | nennt Objekt und Folgen („Die Kaffeemaschine wird wieder für alle Gäste sichtbar.“); Fokus startet auf „Abbrechen“ bei destruktiven Aktionen. |
| admin-alert | nach jeder Aktion | Ergebnis als Flash-Meldung oben auf der Zielseite; Erfolg schliesst sich nicht selbst, ist aber schliessbar. |
| admin-empty-state | jede Liste ohne Inhalt | ein Satz + eine Aktion, siehe State Patterns. |

### Gästebereich

| Komponente | Einsatz | Verhalten |
|---|---|---|
| guest-navbar | Gäste-Seite | immer sichtbar, ohne Animation (Entscheid Peter, 2026-12-24); der aktuelle Bereich ist beim Scrollen markiert (`aria-current`); Klick scrollt weich mit Versatz; mobiles Menü schliesst nach Klick. |
| guest-lang-switch | überall (auch Login, Fehlerseiten, Homepage) | Wechsel lädt die Seite in der Sprache neu, ungespeicherte Formulareingaben bleiben erhalten (V1-Verhalten) `[ASSUMPTION: via Formular-Repost bzw. sessionStorage]`; Wahl per Cookie gemerkt (FR-3). |
| guest-info-card | Apéro, Hochzeit, Ferien | „Karte öffnen“ öffnet externen Kartendienst im neuen Tab `[ASSUMPTION: Google-Maps-Link wie V1 – bewusst gewählt]`; „Jetzt antworten“ scrollt zur Rückmeldung. |
| guest-rsvp-card | Rückmeldung | pro berechtigtem Anlass Zusage/Absage-Pillen; **eine** Personenzahl 1–10 für den Haushalt (gilt für alle Anlässe), ausgeblendet wenn alle Anlässe abgesagt; Bemerkung optional (max. 500 Zeichen) mit Hinweis „z. B. andere Personenzahl je Anlass, Allergien“; Senden speichert alles zusammen. Jeder berechtigte Anlass muss beantwortet sein, Teil-Antworten sind nicht erlaubt (Story 5.2); kommt später eine Rolle dazu, steht deren Anlass auf „Noch keine Antwort“. Nach Anmeldeschluss nur Anzeige + Hinweis (FR-19). |
| guest-wish-card | Wunschliste | Tippen auf Karte/Button „Auswählen“ toggelt die Auswahl (Häkchen); pro Geschenk ein Stück pro Bestätigung `[ASSUMPTION: FR-23 reduziert um eins]`; vergebene Geschenke erscheinen nicht. |
| guest-selection-bar | Wunschliste | erscheint ab 1 Auswahl, haftet unten; „Verbindlich reservieren“ öffnet Bestätigungsdialog mit Liste und Satz „Danach könnt ihr die Reservation nicht mehr selbst zurücknehmen.“ |
| guest-gallery-tile + guest-lightbox | jede Anlass-Sektion | Tippen öffnet PhotoSwipe mit Zoom aus der Kachel; Wischen blättert (nur innerhalb des Anlasses), Pinch-Zoom, nach unten ziehen schliesst, Esc/Pfeiltasten am Desktop; Zähler „3 / 12“. Kein Download-Button, kein Teilen `[ASSUMPTION]`. PhotoSwipe-Kern wird erst beim ersten Tippen nachgeladen. |
| guest-countdown | Startseite/Homepage (später auch Gäste-Hero) | vier Kacheln Tage/Stunden/Minuten/Sekunden bis `hochzeit.ziel` (Europe/Zurich); aktualisiert jede Sekunde, bei `prefers-reduced-motion` nur minütlich und ohne Sekunden-Kachel; am Tag „Heute ist unser grosser Tag!“, ab Mitternacht danach „Wir haben Ja gesagt.“ (serverseitig gerendert, offene Seite wechselt per Skript); ohne JavaScript bleiben Datum und „–“-Kacheln lesbar. |
| guest-login-card | Login, Passwort setzen/vergessen, Vorschau-Login | Enter sendet; Passwortfeld mit „Anzeigen“-Schalter `[ASSUMPTION]`; Fehler unter dem Feld, Fokus aufs fehlerhafte Feld. |
| guest-alert | Hinweise | nie automatisch ausgeblendet; Erfolgsmeldungen nach Speichern direkt über dem Formular. |
| guest-error-page | Link ungültig, 403, 404 | ein Satz, eine Aktion, Sprachumschalter vorhanden. |

## State Patterns

### Global

| Zustand | Behandlung |
|---|---|
| Laden (Seitenwechsel) | Server-Rendering, kein Skeleton; Buttons zeigen nach dem Absenden einen Spinner und sind gesperrt (kein Doppelklick) `[ASSUMPTION]`. |
| Bilder laden | Galerie-Kacheln mit unscharfem Farbplatzhalter in fester 1:1-Box (kein Layoutsprung). |
| Formularfehler | Seite kehrt mit erhaltenen Eingaben zurück; Zusammenfassung oben + Fehler am Feld. |
| Serverfehler (500) | Fehlerseite im jeweiligen Design: „Da ist etwas schiefgelaufen. Versucht es bitte in ein paar Minuten nochmals.“ Admin zusätzlich Zeitstempel für die Logs. |
| Sitzung abgelaufen | Login-Seite mit Hinweis „Bitte meldet euch erneut an“, danach zurück zur ursprünglichen Seite `[ASSUMPTION]`. |
| Kein Zugriff | 403-Seite (FR-13); Menüpunkte ohne Rolle existieren nicht. |
| Offline | keine Sonderbehandlung (reine Web-App); Browser-Fehlerseite `[ASSUMPTION]`. |

### Login und Konto

| Zustand | Fläche | Behandlung |
|---|---|---|
| falsches Passwort (1.–2. Versuch) | Login | „E-Mail oder Passwort stimmt nicht.“ (verrät nicht, was falsch ist) |
| 3 Fehlversuche | Login | „Zu viele Versuche. Bitte wartet 5 Minuten und versucht es dann nochmals.“; Formular bleibt sichtbar (FR-4) |
| 5 Fehlversuche / gesperrt | Login, Passwort setzen | „Euer Konto ist gesperrt. Bitte meldet euch bei uns.“ (FR-5, FR-7) |
| Passwort vergessen gesendet | Passwort vergessen | immer: „Falls diese Adresse bei uns hinterlegt ist, bekommt ihr gleich eine E-Mail.“ (FR-6) |
| Passwort zu kurz / ungleich | Passwort setzen | Hinweis am Feld („mindestens 10 Zeichen“ live sichtbar) |
| Link verbraucht/abgelaufen | Link nicht mehr gültig | FR-11 |

### Gästebereich

| Zustand | Fläche | Behandlung |
|---|---|---|
| noch keine Antwort | Rückmeldung | grauer Statusbalken, Pille „Noch keine Antwort“, Anmeldeschluss gut sichtbar |
| gespeichert | Rückmeldung | grüner/roter Balken pro Anlass, „Danke! Eure Antwort ist gespeichert.“, Button heisst jetzt „Antwort ändern“ |
| nach Anmeldeschluss | Rückmeldung | Angaben read-only (Status pro Anlass, Personenzahl, Bemerkung) + `guest-alert` „Die Anmeldung ist geschlossen. Möchtet ihr etwas ändern? Meldet euch direkt bei uns.“ (FR-19); ohne Antwort graue Pille „Keine Antwort abgegeben“. „Jetzt antworten“ in den Info-Karten ist ausgeblendet. Nach einem zu späten Absenden steht im Hinweis einmalig zusätzlich „Eure letzte Eingabe wurde nicht gespeichert.“ (Entscheide Peter, 2026-12-25, Story 5.3) |
| Wunschliste leer (alles vergeben) | Wunschliste | „Alle Wünsche sind vergeben – danke! Das grösste Geschenk ist, dass ihr mit uns feiert.“ |
| Geschenk inzwischen vergeben | Bestätigung | **nichts** wird reserviert; Hinweis „Während ihr ausgewählt habt, wurde ‚Kaffeemaschine‘ vergeben.“; Auswahl ohne dieses Geschenk bleibt stehen, erneut bestätigen `[ASSUMPTION: alles-oder-nichts]` |
| reserviert | Wunschliste | Bereich „Eure Reservationen“ mit Badge, Hinweis „Zurücknehmen? Meldet euch bei uns.“ (FR-25) |
| keine Fotos | Galerie | Galerie-Block ausgeblendet `[ASSUMPTION]`; nach dem Fest optional „Die Fotos folgen bald.“ |
| Gast ohne Anlass-Rolle | Gäste-Seite | siehe Offene Fragen (Lücke) |

### Admin

| Zustand | Fläche | Behandlung |
|---|---|---|
| Erster Start, keine Gäste | Übersicht, Gäste | Empty State „Noch keine Gäste. Importiere deine Gästeliste oder erfasse einen Gast.“ + „Importieren“; Übersicht-Kacheln zeigen 0 ohne Balken |
| Filter ohne Treffer | Gäste, Rückmeldungen | „Keine Haushalte in diesem Filter.“ + „Filter zurücksetzen“ |
| Alle haben geantwortet | Rückmeldungen › Keine Rückmeldung | „Alle Haushalte haben geantwortet.“ – Reminder-Button deaktiviert |
| Keine Geschenke | Wunschliste | „Noch keine Geschenke. Erfasse das erste.“ + „+ Geschenk“ |
| Keine Fotos | Fotos-Tab | Dropzone füllt die Fläche, Text „Noch keine Fotos für den Apéro.“ |
| Import: Datei unlesbar | Import Schritt 1 | „Diese Datei können wir nicht lesen. Erlaubt sind .xlsx und .csv mit den Spalten Name, Vorname, E-Mail, Rollen, Sprache.“ + „Vorlage herunterladen“ `[ASSUMPTION]` |
| Import: Zeilenfehler | Import Schritt 2 | rote Zeile + Chip mit Grund („E-Mail doppelt (Zeile 9)“, „Rolle ‚BRUNCH‘ unbekannt“, „E-Mail fehlt“, „Sprache ungültig“); Filter „nur Fehler“; Fehlerzeilen werden übersprungen |
| Import: alle fehlerhaft | Import Schritt 2 | Übernehmen-Button deaktiviert, „Keine gültigen Zeilen“ |
| Übersetzung nicht erreichbar | Geschenk, Rundmail | `admin-alert` warning „Übersetzungsdienst nicht erreichbar – bitte FR/IT/EN von Hand ausfüllen.“; Speichern/Senden erst mit allen Sprachen `[ASSUMPTION]` |
| Gast löschen mit Reservationen | Gast | Dialog nennt Folgen: Reservationen werden aufgehoben, Geschenke wieder verfügbar `[ASSUMPTION]` |
| Anzahl unter reserviert | Geschenk | Validierung „Bereits 2 reserviert – Anzahl mindestens 2.“ `[ASSUMPTION]` |
| Geschenk mit Reservationen löschen | Wunschliste | Dialog warnt, Reservationen entfallen `[ASSUMPTION]` |

### Massenversand (Einladungen, Neue Links, Reminder, Rundmail)

| Zustand | Behandlung |
|---|---|
| Vorschau | Zusammenfassung Empfänger · Etappen à 10 · Dauer (≈ 1 Min. pro Etappe); Mailvorschau pro Sprache; **„Testmail an mich“** (Entscheid, bei Einladungen und Rundmail; `[ASSUMPTION]` auch bei Reminder/Neue Links) sendet sofort eine Mail in der gewählten Vorschausprache an die Admin-Adresse, Bestätigung „Testmail an … gesendet“. |
| Keine Empfänger | Primär-Button deaktiviert, Text „Alle Gäste sind bereits eingeladen.“ bzw. „Niemand ohne Rückmeldung.“ |
| Bestätigen | Primär-Button nennt die Zahl („70 Einladungen senden“) + `admin-confirm-modal` |
| Läuft | Kopf-Chip **„Etappe x von y“**, „n von m gesendet“, Balken, Etappen-Kacheln, „nächste Etappe in 0:42“; Hinweis „Du kannst die Seite schliessen, der Versand läuft weiter.“ Übersicht zeigt währenddessen ein Banner mit Link zum Fortschritt. Nur ein Massenversand gleichzeitig `[ASSUMPTION]`; die Startbuttons anderer Versände sind solange deaktiviert mit Begründung. |
| Fehler einzelner Mails | **Fehlerliste** „Fehlgeschlagen (n)“ mit Grund; Versand läuft weiter; Aktionen „E-Mail korrigieren“ / „Erneut senden“. |
| Abbrechen | **Kein Pausieren** (Entscheid). Button „Versand abbrechen“ (sekundär, Danger im Dialog): „Bereits gesendete Mails bleiben gesendet. Die restlichen n Empfänger erhalten nichts.“ Wirkt sofort, nur die begonnene Mail geht noch hinaus (Entscheid Story 3.7); nicht fertige Etappen-Kacheln „abgebrochen“. |
| Nach Abbruch / mit Fehlern | Ergebnis „Abgebrochen: 30 von 70 gesendet“ + Button **„An die offenen 40 Empfänger senden“** → neue Vorschau nur mit offenen Empfängern (Entscheid). |
| Abgeschlossen | „Fertig: 69 von 70 gesendet, 1 fehlgeschlagen.“; Gästestatus/Reminder-Datum aktualisiert (nur bei Erfolg `[ASSUMPTION]`); Link „Zur Gästeliste“. |
| Einzelversand (ein neuer Link, ein Reminder) | ohne Etappen sofort; `admin-alert` „Neuer Link an Claire Dubois gesendet.“ – Fehler direkt als Danger-Alert `[ASSUMPTION]`. |

## Interaction Primitives

- **Formulare zuerst:** jede Aktion ist ein Link oder ein Formular-Post; Ergebnis per Redirect + Flash-Meldung. Zurück-Taste und Neuladen erzeugen keine Doppelaktion.
- **Bestätigen statt Rückgängig:** irreversible oder massenhafte Aktionen (Versand, Löschen, Sperren, Reservation aufheben, Reservieren durch Gäste, Testdaten zurücksetzen) brauchen einen Dialog; es gibt kein „Rückgängig“.
- **Vorschau vor Wirkung:** Import und jeder Massenversand zeigen erst eine Vorschau; nichts wird ohne zweiten Klick gespeichert oder versendet.
- **Tastatur (Admin):** Tab-Reihenfolge = Lesereihenfolge; Esc schliesst Panel/Dialog; Enter sendet Formulare. Keine eigenen Shortcuts in v1 `[ASSUMPTION]`.
- **Touch (Gäste):** Tippziele ≥ `{spacing.guest-tap-min}`; Wischen nur in der Galerie; Hover-Effekte rein dekorativ.
- **Scrollen:** weiches Scrollen zu Ankern (aus bei `prefers-reduced-motion`); Einblend-Animation „fadeInUp“ gestaffelt nur einmal pro Element, aus bei reduzierter Bewegung.
- **Verboten:** Endlos-Scroll, Drag & Drop als einziger Weg, Modal über Modal, automatische Karussells mit Text, Hover-only-Aktionen auf Touch, Pausieren des Massenversands.

## Accessibility Floor

Ziel: **WCAG 2.2 AA** für Gästebereich und Admin `[ASSUMPTION: Addendum fordert „Mindeststandard Kontrast, Schriftgrösse“; AA wird als Messlatte gesetzt]`.

- Kontrast: Text ≥ 4.5:1, grosser Text und UI-Grenzen ≥ 3:1. Deshalb Akzent `{colors.guest-accent}`/`{colors.admin-accent}` nur dekorativ; Buttons/Links in `{colors.guest-primary}` bzw. `{colors.admin-primary}` (siehe DESIGN.md › Colors). Jede Designrunde der Braut wird gegen diese Werte geprüft.
- Schrift: Gästetext ≥ 16 px (`{typography.guest-body}` 18 px), Admin 14 px; Zoom bis 200 % ohne Inhaltsverlust; Formularfelder ≥ 16 px.
- `lang`-Attribut pro Seite gemäss aktiver Sprache (`de-CH`, `fr-CH`, `it-CH`, `en`) `[ASSUMPTION]`.
- Sichtbarer Fokusring auf allen interaktiven Elementen (Bootstrap-Fokus in Primärfarbe).
- Status nie nur über Farbe (Chips/Pillen mit Text, Balken mit Legende).
- Formulare: `label` für jedes Feld, Fehler mit `aria-describedby`, Fehlerzusammenfassung mit Fokus.
- Dialoge und PhotoSwipe: `role="dialog"`, `aria-modal`, Fokusfalle, Fokus-Rückgabe; Galeriebilder mit Alt-Text „Foto n von m – Apéro“ `[ASSUMPTION: keine individuellen Bildtexte]`.
- Versandfortschritt und Erfolgsmeldungen als `aria-live="polite"`.
- `prefers-reduced-motion`: kein Autoplay, keine Parallax/Einblendung, Countdown ohne Sekunden-Animation.
- Admin-Tabellen mit `<th scope>` und `aria-sort`; horizontal scrollbarer Container ist per Tastatur fokussierbar.

## Responsive & Platform

| Breite | Admin | Gäste |
|---|---|---|
| < 576 px (Handy) | Top-Navigation mit Hamburger; Tabellen horizontal scrollbar, Namensspalte fixiert; Seitenpanel als Vollbild-Offcanvas; Mehrspalter gestapelt; Filter-Tabs horizontal scrollbar | Basis-Layout: eine Spalte; Startseite Foto oben (58 svh) mit weichem Übergang, Countdown vier Kacheln in einer Reihe; *(V1, noch nicht migriert:* Hero 54 px*)*; Galerie 2 Spalten, Auswahlleiste unten fixiert |
| 576–991 px | wie Handy, mehr Luft | Galerie 3 Spalten ab 768 px; *(V1, noch nicht migriert:* Hero 85 px*)*; Startseite ab 900 px Foto links / Text rechts |
| 992–1279 px | Sidebar sichtbar `[ASSUMPTION: ab lg]`; Seitenpanel weiterhin als Offcanvas; Versand-Karten gestapelt | Anlass-Sektionen zweispaltig im Zickzack; Galerie 4 Spalten |
| ≥ 1280 px | **Zielbreite**: Sidebar + Inhalt bis `{spacing.admin-content-max}`, Seitenpanel neben der Liste, Versand zweispaltig | Navbar ausgeklappt ab 1200 px |

Browser: aktuelle Chrome, Safari (inkl. iOS), Firefox, Edge (NFR-6). Seiten < 3 s über Mobilfunk (NFR-12): verkleinerte Bilder, PhotoSwipe nachgeladen, nur benötigte Schriftschnitte, kein Slider.

## Internationalisierung

- **Sprachen:** DE (Fallback), FR, IT, EN für alle Gästeoberflächen und E-Mails (FR-3, NFR-7). Platzhalter nur DE.
- **Erkennung:** erster Besuch → Browsersprache, sonst DE; Sprachumschalter überschreibt und wird per Cookie gemerkt.
- **Profil- vs. Anzeigesprache:** E-Mails gehen immer in der **Profilsprache** des Gastes (Import/Admin). `[ASSUMPTION: Der Sprachumschalter ändert nur die Anzeige, nicht die Profilsprache.]`
- **Texte:** Inhaltstexte sind in der App hinterlegt (keine Pflege im Admin); Admin-erfasste Texte (Geschenke, Rundmail) werden DE → FR/IT/EN maschinell übersetzt und sind vor dem Speichern/Senden korrigierbar.
- **Länge:** FR/IT-Texte sind ca. 20–30 % länger – Buttons dürfen umbrechen, h2 mit `hyphens: auto`, keine fixen Breiten für Labels.
- **Formate:** Datum und Zeit pro Locale (z. B. „Samstag, 7. August 2027“ / „samedi 7 août 2027“), 24-h-Zeit; Zahlen mit Locale-Trennzeichen.
- **Ton pro Sprache:** DE „ihr“, FR „vous“, IT „voi“, EN „you“; Rollen- und Anlassnamen übersetzt (Apéro bleibt in allen Sprachen „Apéro“ `[ASSUMPTION]`).
- **Admin:** nur DE `[ASSUMPTION – siehe Offene Fragen]`.
- Kein RTL/Arabisch mehr (V1 hatte AR; PRD: DE/FR/IT/EN).

## E-Mail & Versand

| E-Mail | Auslöser | Empfänger | Inhalt (minimal, NFR-4) |
|---|---|---|---|
| Einladung | Massenversand (FR-30) | Gast | Anrede, Einladungssatz, Button „Einladung öffnen“ (Magic Link), „14 Tage gültig, nur einmal verwendbar“ |
| Neuer Link | Admin einzeln oder gesammelt (FR-31) | Gast | wie Einladung, Hinweis „ältere Links sind ungültig“ |
| Passwort vergessen | Gast (FR-6) | Gast | Magic Link, gleiche Regeln |
| Reminder | Admin einzeln oder an alle ohne Rückmeldung (FR-32) | Gast | Erinnerung + Anmeldeschluss + Link zur Homepage (kein Magic Link `[ASSUMPTION]`) |
| Rückmeldung bestätigt | jede Rückmeldung/Änderung (FR-20) | Gast + Admin | Anlass, Zu-/Absage, Anzahl Personen |
| Reservation bestätigt | Bestätigung Wunschliste (FR-24) | Gast + Admin | welche Geschenke |
| Rundmail | Admin (FR-33) | Gäste der gewählten Rollen | freier Text, übersetzt |

- Absender „Jana & Claudio“; Ton wie Gästebereich; schlichtes HTML auf `{colors.guest-paper}` mit Text-Alternative, ohne externe Bilder `[ASSUMPTION]`.
- Keine Orte, keine Personendaten Dritter, keine Passwörter in Mails.
- Massenversand gedrosselt: 10 Mails pro Etappe, ca. 1 Minute Pause, Fehler sichtbar (NFR-18) – UI siehe State Patterns › Massenversand.
- Admin-Benachrichtigungen (FR-20, FR-24) gehen einzeln sofort, nicht gebündelt `[ASSUMPTION]`.

## Inspiration & Anti-patterns

- **Übernommen von Tabler:** ruhiges Backoffice-Vokabular – vertikale Sidebar, flache Karten, Status-Badges, Empty States.
- **Übernommen von RSVPify / Joy / Zola:** Status-Chips, Filter-Tabs mit Zählern, Reminder-Segment „alle ohne Antwort“ mit einem Klick, Wunschlisten-Status „x / y reserviert“ (Gift Tracker), Batch-Fortschritt mit Fehlerliste (eigene Ausprägung wegen GMX-Drosselung).
- **Übernommen von Prototyp V1:** One-Pager, Info-Karte mit Passepartout, RSVP-Karte mit Statusbalken, Wunschkarten mit Icon-Kreis, Inline-SVG-Icons, Script-Eyebrows, `prefers-reduced-motion`, Entwürfe bleiben beim Sprachwechsel.
- **Übernommen von PhotoSwipe v5:** Swipe, Pinch-Zoom, Zoom aus der Kachel, Drag-to-close – schliesst die V1-Lücke „kein Swipe auf dem Handy“.
- **Verworfen – Variante A (eine Gästeliste mit Event-Matrix):** zu dicht; stattdessen Variante B mit Brücken.
- **Verworfen – Kartenansicht für Admin-Tabellen auf dem Handy** (frühere Annahme und Recherche-Empfehlung): ersetzt durch horizontales Scrollen.
- **Verworfen – Pausieren des Massenversands:** nur Abbrechen und gezielt neu senden.
- **Verworfen aus V1:** Zugang per persönlichem Code, Speicherung in localStorage, gestaffelte Rollenprofile (PRD: Rollen kumulierbar), Freigeben eigener Reservationen durch Gäste (FR-25), getrennte RSVP-Formulare pro Anlass mit eigener Personenzahl (FR-17: eine Zahl), Richtpreise `[ASSUMPTION]`, eigene Lightbox, 3er-Hero-Slider `[ASSUMPTION]`, Google Fonts per CDN, uiCookies-Template-Code und -Credit, Arabisch/RTL.
- **Bewusst nicht übernommen (nicht im PRD):** Export, Mail-Tracking (geöffnet/gelesen), geplanter Versand, „Danke gesendet“-Häkchen, Plus-One-Verwaltung, Bulk-Checkboxen in der Gästeliste `[ASSUMPTION]`.

## Key Flows

### Flow 1 – Vreni folgt der Einladung (UJ-1)

1. Vreni öffnet auf dem Handy die Einladungs-Mail (Deutsch, ihre Profilsprache) und tippt „Einladung öffnen“.
2. Die Seite „Passwort setzen“ (`guest-login-card`) begrüsst sie; sie gibt zweimal ein Passwort mit mind. 10 Zeichen ein.
3. Sie ist eingeloggt und landet auf der Gäste-Seite (FR-10): Hero mit Gruss, Countdown, Anmeldeschluss; Navigation zeigt Brautpaar · Apéro · Hochzeit · Rückmeldung · Wünsche – Ferien fehlt, weil sie die Rolle nicht hat.
4. Sie liest die Kurzvorstellung und die Info-Karten, tippt in der Hochzeit-Karte „Jetzt antworten“.
5. In der Rückmeldung wählt sie Apéro „Ja, gerne“, Hochzeit „Ja, gerne“, Personen „2“, Bemerkung „Hans kommt erst zum Nachtessen“ und tippt „Antwort senden“.
6. **Höhepunkt:** Beide Anlass-Zeilen bekommen den grünen Balken und „Zugesagt · 2 Personen“, darüber „Danke! Eure Antwort ist gespeichert.“ – Sekunden später liegt die Bestätigungsmail im Postfach, und Peter sieht die Zusage in „Letzte Aktivitäten“.

Fehlerpfade: Link zweimal oder nach 14 Tagen geöffnet → „Link nicht mehr gültig“ + „Zur Homepage“ (FR-11). Konto gesperrt → Hinweis statt Passwortfeld (FR-7). Nach dem Anmeldeschluss → Rückmeldung read-only mit Hinweis (FR-19).

### Flow 2 – Vreni reserviert Geschenke (UJ-1, Schritte 4–5)

1. Vreni kommt Tage später über die Homepage, tippt „Anmelden“, gibt E-Mail und Passwort ein.
2. Sie springt über die Navigation zu „Wünsche“ und sieht nur noch verfügbare Geschenke mit „noch n verfügbar“.
3. Sie tippt „Fondue-Set“ und „Beitrag an die Reisekasse“ an; die `guest-selection-bar` zeigt „2 Geschenke ausgewählt“. Sie entfernt eines wieder und wählt ein anderes.
4. Sie tippt „Verbindlich reservieren“; der Dialog listet die Geschenke und sagt, dass sie sie nicht selbst zurücknehmen kann. Sie bestätigt.
5. **Höhepunkt:** Die Karten wandern in „Eure Reservationen“ mit grünem Rahmen und „✓ Von euch reserviert“; eine Mail bestätigt die Auswahl, die anderen Gäste sehen die Geschenke nicht mehr bzw. mit kleinerer Zahl.

Fehlerpfad: Ein Geschenk wurde in der Zwischenzeit vergeben → nichts wird reserviert, Hinweis nennt das Geschenk, Vreni bestätigt den Rest erneut (S3). Reservation zurücknehmen → Hinweis „Meldet euch bei uns“; Peter hebt sie auf (Flow 7).

### Flow 3 – Vreni hat ihr Passwort vergessen (FR-4 bis FR-7)

1. Auf dem Login gibt Vreni dreimal ein falsches Passwort ein → „Bitte wartet 5 Minuten“.
2. Sie tippt „Passwort vergessen?“, gibt ihre E-Mail ein und sieht die neutrale Bestätigung.
3. Sie öffnet die Mail, setzt ein neues Passwort.
4. **Höhepunkt:** Sie ist direkt auf ihrer Gäste-Seite, alle Angaben und Reservationen sind unverändert da.

Fehlerpfad: Nach 5 Fehlversuchen ist das Konto gesperrt → Hinweis „meldet euch bei uns“; Peter öffnet in Gäste den Tab „Gesperrt“ (oder die Übersicht-Aufgabe „1 Konto gesperrt“), wählt ⋯ › Reaktivieren, bestätigt – der Fehlerzähler ist zurückgesetzt (FR-29).

### Flow 4 – Peter importiert die Gästeliste (UJ-2, Schritt 1)

1. Peter öffnet Gäste (Empty State) und klickt „Importieren“.
2. Schritt 1: Er zieht `gaesteliste_v3.xlsx` in die Dropzone.
3. Schritt 2: Die Vorschau zeigt „70 Zeilen werden übernommen · 2 Zeilen mit Fehlern · DE 52 · FR 9 · IT 5 · EN 4“; Filter „nur Fehler“ zeigt Zeile 14 (E-Mail doppelt) und Zeile 41 (Rolle unbekannt).
4. Er entscheidet, die zwei Zeilen später zu korrigieren, und klickt „70 Gäste übernehmen“.
5. **Höhepunkt:** „70 Gäste importiert, 2 übersprungen.“ – die Gästeliste ist gefüllt, alle mit Chip „Nicht eingeladen“; es wurde noch keine Mail verschickt.
6. Er setzt in Einstellungen den Anmeldeschluss auf den 31.05.2027.

Fehlerpfad: falsches Dateiformat oder fehlende Spalten → Fehlermeldung in Schritt 1 mit Vorlage. Korrigierte Zeilen importiert er mit einer zweiten Datei; bereits vorhandene E-Mails werden wieder als doppelt gemeldet.

### Flow 5 – Peter versendet die Einladungen (UJ-2, Schritt 2)

1. In Gäste klickt Peter „Einladungen senden“.
2. Die Vorschau zeigt 70 Empfänger, 7 Etappen à 10, ≈ 7 Minuten; er schaltet die Mailvorschau durch DE, FR, IT, EN.
3. Er klickt „Testmail an mich“ und prüft die Mail auf seinem Handy.
4. Er klickt „70 Einladungen senden“ und bestätigt den Dialog.
5. Der Fortschritt zeigt „Etappe 3 von 7 · 26 von 70 gesendet · nächste Etappe in 0:42“; eine Adresse landet in der Fehlerliste („Postfach existiert nicht“). Peter schliesst die Seite und arbeitet weiter.
6. **Höhepunkt:** Zurück auf der Übersicht steht „Fertig: 69 von 70 gesendet, 1 fehlgeschlagen“; er klickt „E-Mail korrigieren“, ergänzt die Adresse und sendet diesem Gast einzeln – alle 70 Haushalte haben ihre Einladung.

Fehlerpfad: Peter bemerkt einen Tippfehler im Text der Mail → „Versand abbrechen“; bereits gesendete bleiben gesendet; nach der Korrektur „An die offenen n Empfänger senden“. GMX-Limit erreicht → Fehler pro Mail in der Liste, später erneut senden.

### Flow 6 – Peter verfolgt Rückmeldungen und erinnert (UJ-2, Schritt 3)

1. Peter öffnet die Übersicht: Kacheln pro Anlass, darunter „14 Haushalte ohne Rückmeldung“ und „9 Haushalte haben ihren Link noch nicht eingelöst (3 abgelaufen)“.
2. Er klickt „Neue Links senden“ → Versandvorschau „Neue Links“ mit 9 Empfängern → senden.
3. Er öffnet Rückmeldungen, Filter „Keine Rückmeldung“, sortiert nach Name; die Spalte „Letzter Reminder“ zeigt, wer schon erinnert wurde.
4. Er klickt „Reminder an alle ohne Rückmeldung“ → Vorschau → Testmail → senden.
5. In Gäste sieht er bei Familie Brunner „1/2 beantwortet“, klickt darauf und landet auf deren Rückmeldungen.
6. **Höhepunkt:** In den folgenden Tagen wechseln die Balken der Kacheln von grau zu grün/rot, und unter „Letzte Aktivitäten“ erscheinen die neuen Zusagen – ohne dass Peter eine einzige Excel-Liste geöffnet hat.

### Flow 7 – Peter pflegt die Wunschliste (F7)

1. Peter öffnet Wunschliste und klickt „+ Geschenk“; rechts öffnet sich das Seitenpanel.
2. Er wählt die Kategorie „Kaffee & Tee“; Titel und Beschreibung werden mit dem Textbaustein gefüllt, er passt sie an.
3. Das Icon „Tasse“ ist vorgeschlagen („wegen Stichwort ‚Kaffee‘“); er lässt es. Anzahl 1.
4. Er klickt „Übersetzen“; FR/IT/EN erscheinen mit „auto“, er korrigiert EN → „bearbeitet“.
5. **Höhepunkt:** Nach „Speichern“ steht die Kaffeemaschine in der Liste mit „0 / 1 · offen“ und ist sofort bei allen Gästen mit Rolle WUNSCHLISTE sichtbar, in ihrer Sprache.
6. Später meldet sich Vreni: Sie möchte eine Reservation zurücknehmen. Peter schaltet auf „Pro Gast“, findet Vreni, klickt „Reservation aufheben“ und bestätigt – das Geschenk ist wieder verfügbar (FR-41).

Fehlerpfad: Übersetzungsdienst nicht erreichbar → Felder leer, Peter füllt sie von Hand.

### Flow 8 – Nach dem Fest: Fotos und Rundmail (UJ-2, Schritt 4) `[ASSUMPTION: Flächen nur spine-beschrieben]`

1. Peter öffnet Fotos, Tab „Hochzeit“, und zieht 80 Fotos in die Dropzone; die Liste zeigt den Fortschritt pro Datei, zwei HEIC über 20 MB werden abgelehnt.
2. Er wiederholt das für Apéro und Ferien.
3. Er öffnet Rundmail, wählt APERO + HOCHZEIT + FERIEN („72 Haushalte“), schreibt Betreff und Dank auf Deutsch, klickt „Übersetzen“, korrigiert das Italienische.
4. „Testmail an mich“, dann „Rundmail an 72 Haushalte senden“ und bestätigen; der Fortschritt läuft in Etappen.
5. **Höhepunkt:** Die Gäste öffnen die Mail, loggen sich ein und wischen auf dem Handy durch die Hochzeitsfotos in PhotoSwipe – mit Zoom aus der Kachel heraus. Der Rundmail-Text ist danach verschwunden, wie vorgesehen.

### Flow 9 – Vom Platzhalter zum Go-live (UJ-3)

1. Vor dem Go-live öffnet Peter die App-Adresse; der Vorschau-Login fragt das gemeinsame Passwort ab (Cookie 30 Tage).
2. Er loggt sich mit seinem Admin-Konto aus der Laufzeitkonfiguration ein (FR-50) und testet mit Dummy-Daten alle Flows.
3. In Einstellungen › Testdaten zurücksetzen tippt er „ZURÜCKSETZEN“ und bestätigt; Gäste, Rückmeldungen, Reservationen, Fotos und Geschenke sind weg, sein Konto bleibt.
4. Die Umkonfiguration (ausserhalb der UI) schaltet den Vorschau-Login ab.
5. **Höhepunkt:** Unter `/` erscheint statt des Platzhalters die Homepage der App mit Namen, Datum und Countdown – und Peter startet Flow 4.

## Offene Fragen

Von Peter zu bestätigen bzw. zu entscheiden:

1. **Abläufe in `admin-ablaeufe.html` definitiv bestätigen:** Import in 3 Schritten mit Vorschau, Einladungsversand mit Vorschau + Etappen-Fortschritt, Wunschliste mit Seitenpanel (derzeit vorläufige Annahme).
2. **Reihenfolge der Übersicht (Dashboard):** Kacheln Apéro · Hochzeit · Ferien · Wunschliste, dann „Was ist zu tun?“ | „Letzte Aktivitäten“ – oder anders?
3. **Design des Gästebereichs:** V1 „eher modern“ ist nur der Start; die Braut wird Farben, Schriften, Bilder und Layout ändern. Abgedunkelte Primärfarbe `#8c5730` statt `#c48a5a` für Buttons/Links (Kontrast) bestätigen; Hero als Einzelbild statt Slider; Galerie mit grosser erster Kachel.
4. **Fotos, Rundmail, Einstellungen:** die spine-beschriebenen Annahmen bestätigen (u. a. Betreff der Rundmail ebenfalls übersetzt; Testdaten-Reset per Eintippen; keine Foto-Sortierung).
5. **Admin-Sprache:** FR-3 nennt „die gesamte Oberfläche“ in vier Sprachen – genügt für den Admin Deutsch?
6. ~~**Sieht der ADMINISTRATOR den Rückmeldedialog** (Addendum)?~~ **Entschieden (Story 5.2):** ja, wie ein Gast mit allen Rollen; die Antwort hängt an seinem Konto.
7. **Homepage:** ~~Countdown ja? Ziel 00:00 oder 14:00? Text nach dem Fest?~~ **Entschieden (Peter, 2026-12-12):** Countdown ja, Ziel 00:00 (`hochzeit.ziel`, konfigurierbar), Texte „Heute ist unser grosser Tag!“ / „Wir haben Ja gesagt.“. Noch offen: og:image welches Foto?
8. **Anrede:** durchgehend „ihr“ auch für Einzelpersonen (statt „du“ wie in V1-Login/RSVP)?
9. **Wunschliste:** Titel + Beschreibung (Mock) statt nur „Text“ (FR-36)? Kein Richtpreis? ~~Teil-Antworten bei Rückmeldungen erlaubt?~~ **Entschieden (Story 5.2):** nein. Alles-oder-nichts bei gleichzeitig vergebenen Geschenken?
10. **Textbausteine/Kategorien** für Geschenke (FR-37, offen im PRD) – Kategorien im Mock (Küche, Kaffee & Tee, Reisen, Erlebnis, Garten, Frei) sind nur Beispiele.
11. **Sprachumschalter vs. Profilsprache:** ändert die Wahl des Gastes auch die Sprache seiner E-Mails?
12. **Gast bearbeiten** als Seitenpanel (wie Wunschliste) und ohne Bulk-Checkboxen in der Gästeliste – ok?
13. **Lücken (Bedarf ohne Fläche bzw. Fläche ohne Journey):**
    - Gast **ohne Anlass-Rolle** (nur WUNSCHLISTE oder gar keine Rolle): FR-51 zeigt die Kurzvorstellung erst ab einer Rolle; was sieht ein Konto ohne Rolle nach dem Login? Keine Fläche definiert.
    - **Vorschau-Login** (FR-46), **Datenschutz/Impressum** (FR-52), **403/404**: Flächen nur angenommen, Inhalte (Rechtstexte) fehlen.
    - **Passwort vergessen, Login-Sperre, Konto sperren/reaktivieren** (FR-4–7, FR-29) haben keine PRD-Journey; Flow 3 ist abgeleitet.
    - **„Letzte Aktivitäten“** und **„neue Bemerkungen seit gestern“** auf der Übersicht haben keine FR-Grundlage (nur Mock/Memlog) – behalten? „seit gestern“ oder „seit letztem Besuch“?
    - **Einstellungen › Status** und **„Vorlage herunterladen“** beim Import sind Flächen ohne Anforderung.
    - **Mail-Vorlagen** (Inhalte und Gestaltung der sieben E-Mails) sind nur grob beschrieben.
    - Admin-Konto: keine Fläche zum Ändern des eigenen Passworts (FR-50: nur Laufzeitkonfiguration) – gewollt?
