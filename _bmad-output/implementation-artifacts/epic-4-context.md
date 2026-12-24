# Epic 4 Context: Homepage & Anlässe: Gäste sehen, was sie erwartet

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Besucher sehen ohne Login eine öffentliche Homepage mit Namen, Datum und Countdown, ohne jede Ortsangabe. Nach dem Login kommen **auf derselben Seite** die Kurzvorstellung des Brautpaars und die Info-Karten zu Apéro, Hochzeit und Ferien dazu, je nach Rolle und in vier Sprachen. So wissen Gäste, wann sie wo sein müssen, und Orte bleiben privat. Entscheid Peter, 2026-12-23: Homepage und Gäste-Seite sind **eine gemeinsame Seite**. Wo ältere Texte (PRD, UX, Architektur) von einer getrennten Gäste-Seite oder von `/gast` sprechen, ist diese Seite für eingeloggte Gäste gemeint.

## Stories

- Story 4.1: Öffentliche Homepage mit Countdown
- Story 4.2: Begrüssung und Kurzvorstellung des Brautpaars
- Story 4.3: Info-Karten zu Apéro, Hochzeit und Ferien

## Requirements & Constraints

- **Ohne Login:** nur „Jana & Claudio“, Datum im Format der Sprache, Countdown, „Anmelden“. Keine Orte (Trinkhalle, Matten, Interlaken, Hünegg, Toskana) in Seite, `<title>`, Meta- und Open-Graph-Angaben oder Vorschaubild; ein Test prüft das in allen vier Sprachen. Weder Kurzvorstellung noch Bereiche stehen im HTML.
- **Mit Login:** oben dieselbe Seite, darunter nur die Bereiche der eigenen Rollen, dazu Navigation und „Abmelden“ statt „Anmelden“. Nicht berechtigte Inhalte werden serverseitig nicht gerendert.
- **Sichtbarkeit:** Kurzvorstellung ab **mindestens einer** Rolle (auch nur WUNSCHLISTE); Info-Karten nur mit APERO, HOCHZEIT bzw. FERIEN; der Admin sieht alles. Ein Konto ohne Rolle sieht statt der Bereiche den bestehenden Hinweis und keine Kurzvorstellung.
- **Adressen:** Startseite vor Go-live `/produktion/` hinter dem Vorschau-Gate, danach `/`. `/gast` führt auf die Startseite, `/gast/{bereich}` auf den Bereich darin; ohne Login zuerst zum Login, ohne Rolle 403. Nach Login und Passwort-Setzen landen Gäste auf der Startseite, der Admin auf `/admin`.
- **Countdown:** Ziel konfigurierbar, 07.08.2027 00:00 in `Europe/Zurich` (entschieden, Peter 2026-12-12). Am Tag „Heute ist unser grosser Tag!“, danach „Wir haben Ja gesagt.“ Ohne JavaScript bleibt das Datum lesbar.
- **Ladezeit:** unter 3 Sekunden über Mobilfunk: ein verkleinertes Bild statt Slider, nur benötigte Schriftschnitte. Ein Test im Build prüft ein begründetes Gewichtsbudget für den ersten Seitenaufruf; den Lighthouse-Lauf macht Peter vor dem Go-live von Hand.
- **Anlass-Inhalte:** bewusst knapp gemäss Prototyp V1, fest in der App, keine Pflege im Admin. Datum und Zeiten im Format der Sprache, 24 h.
- **Keine Drittanbieter zur Laufzeit:** keine eingebettete Karte, keine externen Schriften oder Skripte; „Karte öffnen“ ist nur ein Link in einen neuen Tab.
- **Sprache/Ton:** DE/FR/IT/EN; Brautpaar „wir“, Gäste „ihr“ (FR „vous“, IT „voi“), Schweizer Schreibweise.
- **Aus der Epic-3-Retro mit Story 4.1 zu erledigen:** Browser-Testsetup für Countdown, Gäste-Navigation und Versand-Fortschritt (als AC in 4.1 aufnehmen); Link „Anmelden“ auf der Seite „Link nicht mehr gültig“.
- **Offen, blockiert nicht (mit Annahme umsetzen):** Foto für die Link-Vorschau; Anrede mit Haushaltsname (vorerst umsetzen); endgültige Porträts und Texte (bis dahin V1-Texte und Platzhalterbilder); Kartendienst (Google Maps wie V1); FR/IT/EN-Texte prüft Peter vor dem Go-live.

## Technical Decisions

- **Bereich `inhalte`** besitzt Homepage, Anlass-Inhalte und Kurzvorstellung. `common` darf keinen Fachbereich importieren; eine Seite, die Inhalte aus `inhalte` zusammenstellt, gehört deshalb nicht nach `common`. Controller rufen nur Services, keine Fachlogik im Template. ArchUnit bricht den Build.
- **Haushaltsname** gehört `gaeste`: nur über dessen Service und DTO lesen, azyklisch. Das Admin-Konto hat keinen Haushalt.
- **Berechtigung:** Bereiche nur über den zentralen Berechtigungs-Service, Service-Methoden mit geschützten Inhalten zusätzlich mit `@PreAuthorize`. Die Startseite ist öffentlich, die URL-Regel schützt dort also nichts mehr. `ADMINISTRATOR` nur über die `RoleHierarchy`, keine Sonderregeln. Der Rollenmatrix-Test deckt jede Route ab, auch anonym, ohne Rolle und als Admin.
- **Links und Pfade:** nur `@{...}`, Redirects kontextrelativ, kein Host und kein absoluter Pfad im Code. Absolute Adressen (Link-Vorschau) nur aus der konfigurierten Basis-URL plus Kontextpfad.
- **CSP strikt `'self'`:** kein Inline-Script, keine Inline-Handler oder Inline-Styles; Daten an Skripte über `data-*`.
- **Caching:** dynamische Seiten `no-store`, statische Assets mit Hash im Namen und langem Cache.
- **Texte** nur in den vier Message-Bundles; Anzeigesprache aus Cookie bzw. Profil. Der Umschalter ändert die Profilsprache für Mails nicht.
- **Theme:** Gästedesign nur über CSS Custom Properties in der Theme-Datei, keine Hex-Werte in Templates.
- **Statische Bilder** (Hero, Porträts) sind Teil der App und ohne Login abrufbar; darum keine Dateinamen oder Motive mit Ortsbezug. Hochgeladene Fotos kommen erst mit Epic 7.

## UX & Interaction Patterns

- Funktion und Verhalten sind verbindlich, das Aussehen ist vorläufig. Für Startseite, Kopf und Footer gilt seit 2026-12-12 der **Look des Live-Platzhalters** (`guest-start`), nicht mehr V1: Foto oben mit Übergang ins Elfenbein (ab ca. 900 px Foto links, Text rechts), Eyebrow, Namen, Ornament, Datum, Countdown, Notiz. Navigation, Porträts, Sektionstitel und Info-Karte sind in den UX-Unterlagen noch als V1 beschrieben und an diesen Look anzugleichen.
- **Countdown:** vier Kacheln in einer Reihe, sekündlich; bei `prefers-reduced-motion` nur minütlich und ohne Sekunden-Kachel. Eine offene Seite wechselt am Tag und danach selbst den Text.
- **Reihenfolge:** Hero + Countdown · Brautpaar · Apéro · Hochzeit · Ferien · (Rückmeldung, Epic 5) · Wunschliste · Footer mit Abmelden, Datenschutz, Impressum. Navigation nur mit sichtbaren Bereichen, Sprachumschalter, für den Admin zusätzlich „Admin“; Hinweisleiste „Du siehst die Seite wie ein Gast mit allen Rollen.“ bleibt.
- **Navigation:** Tippen scrollt zur Sektion (ohne weiches Scrollen bei `prefers-reduced-motion`), das mobile Menü schliesst, Sprungziele sind nicht verdeckt.
- **Brautpaar:** zwei Porträts mit Rolle, Name und kurzem Text.
- **Info-Karte:** Datum, Ort, Adresse, kurzes Programm mit Zeiten, Hinweis, „Karte öffnen“. Ferien als Faktenliste (Zeitraum, Unterkunft, Anreise). Jede Sektion mit Eyebrow („zum Anstossen“, „das Fest“, „danach geht’s weiter“). Mobil einspaltig, ab `lg` Foto und Karte im Zickzack. „Jetzt antworten“ kommt erst mit Epic 5.
- **Barrierefreiheit WCAG 2.2 AA:** Gold nur dekorativ, Text und Knöpfe in Primär; Tippziele ≥ 44 px, Text ≥ 16 px, `lang` pro Sprache, sichtbarer Fokus, Alt-Texte; längere FR/IT-Texte dürfen umbrechen.

## Cross-Story Dependencies

- 4.1 führt Startseite und Gäste-Seite zusammen und legt Weiterleitungen, Login-Ziele und Browser-Testsetup fest; 4.2 und 4.3 füllen danach nur noch Sektionen dieser Seite.
- Baut auf Epic 1 (Startseite mit Countdown, Gäste-Layout, Sprachen, Vorschau-Gate, Platzhalter unter `/`) und Epic 3 (Berechtigungs-Service, Navigation, Gerüst-Sektionen, Login- und Link-Ziele) auf. Tests und Verweise auf `/gast` sind nachzuführen.
- Epic 5 ergänzt Anmeldeschluss im Hero, Rückmeldung und „Jetzt antworten“; Epic 6 die Wunschliste; Epic 7 die Galerien pro Anlass.
- Go-live (Epic 8): Mit Kontextpfad `/` wird diese Seite die öffentliche Homepage. Vorher liegt sie hinter dem Gate, eine Link-Vorschau lässt sich dort extern nicht prüfen.
