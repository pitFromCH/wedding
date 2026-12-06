# Extrakt: Prototyp v1 (wedding1) + Platzhalter

Quelle: `bootstrap/wedding1/` (index.html, css/wedding-modern.css, css/template-bs5.css, scss/_custom-settings.scss, scss/style.scss, js/custom.js), `bootstrap/shared/` (wedding.css, gallery.js, content.js, i18n.js, access.js, responses.js), `platzhalter/index.html`.
Erstellt 2026-11-29 als Eingabe für DESIGN.md / EXPERIENCE.md. Hier wird nichts entschieden, nur beschrieben.

Basis: kostenloses Template „Wedding“ von uiCookies (Bootstrap), auf Bootstrap 5 umgebaut, ohne jQuery. Darüber liegt eine eigene Schicht `wedding-modern.css` (die zuletzt geladen wird und gewinnt).

---

## 1. Farben

### Prototyp wedding1 (aktive Werte aus `wedding-modern.css`)
| Token | Hex | Verwendung |
|---|---|---|
| `--bg` | `#ffffff` | Seitenhintergrund (weisse Sektionen) |
| `--text` | `#5f5952` | Fliesstext (warmes Grau) |
| `--heading` | `#2c2620` | Überschriften h1–h4 (warmes Anthrazit) |
| `--muted` | `#9a938c` | Adressen, Notizen, Sekundärtext |
| `--accent` | `#c48a5a` | **Primär-/Akzentfarbe** „soft rose-gold“: Links, Buttons, Eyebrows, Datumszeilen, Programmzeiten, Unterstreichungen in der Navigation, Text-Selektion |
| `--accent-deep` | `#a86f42` | Hover-Zustand des Akzents |
| `--band` | Verlauf `#cf9469 → #bd7748` (135°) | farbige Bänder: Countdown, Hochzeit-Sektion |
| `--band-darker` | Verlauf `#a97046 → #8c5730` | Wunschliste-Sektion |
| `--footer` | `#241d18` | Footer-Hintergrund; Footer-Links `#e2bd97` |
| `--line` | `#ece7e1` | Trennlinien, Formular-Rahmen |
| Hero-Eyebrow (Begrüssung) | `#f3dcc4` | Script-Gruss über den Namen |
| Eyebrow auf farbigem Band | `#fbe6cf` | |
| Hero-Hintergrund/Scrim | `#1a1512`, Verlauf rgba(20,15,12,.16–.52) | Abdunklung der Slider-Bilder |

Gemeinsame UI-Tokens (`--w-*`, von wedding1 überschrieben):
`--w-accent` = `#c48a5a`, `--w-ink` = `#2c2620`, `--w-muted` `#7a726b`, `--w-paper` `#fbf7f2` (Papier/Creme), `--w-card` `#fff`, `--w-ok` `#5d7556` (Zusage, gedecktes Grün), `--w-no` `#9a4040` (Absage/Fehler, gedecktes Rot).
Standardwerte in `shared/wedding.css` (ohne Template-Override): Akzent `#8a5a44`, Papier `#fbf6f1`, Linie `#e7dcd3`, ok `#4f6b4a`, no `#8a3b3b`.
Login-Hintergrund `#2b1d1a`, Lightbox rgba(20,12,10,.93), Platzhalter-Badge `#f3d9a4` / Text `#5a3d0a` / Rand `#a77a1f` gestrichelt.

Ursprüngliche Template-Farben (SCSS, überschrieben, nur zur Info): Olivgrün `$brand-primary: #b1b881`, Fliesstext `#8b8e94`, Dropdown `#85C8DD`.

**Bildbehandlung als Farbmittel:** Fotos bekommen leichtes Sepia (`sepia(.06–.12) saturate(.92)`). Das gibt einen warmen Vintage-Look.

## 2. Typografie

| Rolle | Familie | Quelle |
|---|---|---|
| Fliesstext (`$font-primary`, `--w-body`) | **Alice** (Serif) | Google Fonts (`fonts.googleapis.com/css?family=Alice\|Zilla+Slab:400,700`) |
| Überschriften (`$font-secondary`, `--w-display`) | **Zilla Slab** 400/700 (Slab-Serif) | Google Fonts |
| Script-Akzent (`--w-script`) | **Pinyon Script** | Google Fonts (css2) |
| Arabisch (RTL) | **Noto Naskh Arabic** (Text), **Reem Kufi** (Titel) | Google Fonts, dynamisch nachgeladen von i18n.js, sobald `ar` gewählt wird |
| Icons (Template) | icomoon (lokale Webfont `fonts/icomoon`) | lokal; im wedding1-Markup kaum genutzt |

Grössen/Gewichte:
- Basis: `html { font-size: 1.25em }`, body 18px, line-height 1.75 (modern-Schicht), Alice.
- Überschriften: Zilla Slab, ursprünglich 900, modern-Schicht **700**, letter-spacing −.005em. Modulare Skala 1.414: h1 3.998em, h2 2.827em, h3 1.999em, h4 1.414em, small .707em.
- Hero-h1: 110px (Tablet 85px, Mobil 54px), Grossbuchstaben, weiss mit Text-Schatten. Das „&“ steht als `<em>` in Pinyon Script, nicht in Versalien.
- Navigationsbrand: Zilla Slab 700, Versalien, 22px (Desktop ≥1200), mobil 18–22px.
- Nav-Links: 12.5px, 600, Versalien, letter-spacing .04em.
- Eyebrows (`.wm-eyebrow`): Pinyon Script, clamp(1.8–2.6rem), Akzentfarbe.
- Datums-/Meta-Labels (`.wm-date`, `dt`): .75–.78rem, Versalien, letter-spacing .1–.12em, Akzentfarbe.
- Buttons: Versalien, letter-spacing .06em (Bootstrap-Buttons) bzw. .14em (`.wl-btn`, .8rem, 500).
- Formular-Labels: .72rem, 500, Versalien, letter-spacing .14em, muted.
- Countdown-Zahlen: gross (Mobil 52px), Labels klein in Versalien.
- Für lange deutsche Wörter: `hyphens: auto` bei h2; h2 mobil 2rem.

## 3. Layout & Sektionen

Einseitige Seite (One-Pager) mit fixer Navigation. Reihenfolge von oben nach unten:

1. **Navbar (fix)**: Brand „Jana & Claudio“ links; Links: Start, Brautpaar, Apéro*, Hochzeit*, Ferien*, Wünsche*, Abmelden, Sprachumschalter (DE/FR/AR-Pille). *= nur bei Zugriff. Desktop ab 1200px transparent über dem Hero; unter 1200px weisser Balken mit Hamburger.
2. **Hero (`.flexslider`)**: Vollbild-Slider mit 3 Hintergrundbildern (Überblenden alle 5s, Punkte-Navigation unten). Darauf zentriert: persönlicher Gruss (Script, z. B. „Willkommen, Hochzeitsgast“), h1 „Jana & Claudio“, h2 „7. August 2027 · Thunersee & Interlaken · Berner Oberland“. Verlaufs-Scrim oben und unten.
3. **Countdown-Band** (rose-gold Verlauf): „Bis zur Hochzeit“, Tage/Stunden/Minuten/Sekunden.
4. **Brautpaar (`groom-bride`)**: Zwei Porträts nebeneinander (Braut | Script-„&“-Trenner | Bräutigam), mit Rolle („Die Braut“), Name, Kurzbeschreibung.
5. **Apéro** (weiss): Eyebrow „zum Anstossen“, Titel, Lead-Text; zweispaltig Foto (3:2) + Info-Karte; darunter RSVP-Formular und Galerie.
6. **Hochzeit** (farbiges Band, Bild rechts statt links → Zickzack): gleich aufgebaut.
7. **Ferien** (weiss): Eyebrow, Titel, Platzhalter-Badge, Foto + Karte mit Fakten-Liste (Zeitraum, Unterkunft, Anreise), Button „Zur Anmeldung“, RSVP und Galerie.
8. **Wunschliste** (dunkleres Band): Titel, Lead, Karten-Raster.
9. **Footer** (dunkel `#241d18`): Namen · Datum, Abmelden · „Fotos: privat.“, uiCookies-Credit.

Raster: Bootstrap-Container; Event-Sektionen `col-lg-6` / `col-lg-6`, auf Mobil gestapelt. Weisse Sektionen bekommen unter dem h2 einen 64×2px-Strich in Akzentfarbe. Kein horizontales Scrollen (`overflow-x: clip`).

## 4. Komponenten

- **Info-Karte (`.wm-card`)**: weiss, Radius 14px, weicher Schatten, innen eine feine Linie (Inset 9px, „Passepartout“-Effekt). Inhalt: Datum (Versalien, Akzent), Ort (h3), Adresse (kursiv, muted), Programm-Liste (Zeit in Zilla Slab + Akzent, gestrichelte Trenner), Hinweis (klein, muted), Aktionen.
- **Buttons**:
  - `btn-primary`: Pille (Radius 30px), Akzent-Hintergrund, farbiger Schatten, Hover `--accent-deep`.
  - `btn-ghost`: Umriss in Akzentfarbe, Hover gefüllt.
  - `.wl-btn` (gemeinsame UI): Pille (999px), Versalien, Hover wird zum Umriss; `--ghost`-Variante umgekehrt.
  - Event-Aktionen: „Karte öffnen“ (ghost, Google-Maps-Link, neuer Tab) + „Jetzt antworten“ (primary, scrollt weich zum RSVP).
- **RSVP-Karte (`.wr-event`)**: Karte mit 4px-Farbbalken am Anfang (Rand-Start): grau = keine Antwort, grün = Zusage, rot = Absage. Kopf: „An- und Abmeldung“ + Frist-Hinweis + Status-Pille („Noch keine Antwort“ / „Zugesagt · 2 Person(en)“ / „Abgesagt“). Formular: Frage „Bist du dabei?“ mit zwei Pillen-Radios („Ja, gerne“ / „Leider nicht“), Personenzahl als Select (1…maxPersons, bei Absage ausgeblendet), Bemerkung (Textarea, max. 500 Zeichen, Placeholder „z. B. Allergien, Kinder, Fragen“), Button „Antwort senden“ bzw. „Antwort ändern“, Erfolgsmeldung „Danke! Deine Antwort ist gespeichert.“
- **Wunschliste-Karte (`.ww-item`)**: Raster `auto-fill, minmax(230px, 1fr)`, Gap 1.2rem. Zentriert: runder Icon-Kreis (54px, Papierfarbe, Icon in Akzent), Titel (Display-Schrift), Beschreibung, Preis „ca. CHF 650“ (Akzent), bei eigener Reservation Badge „✓ Von dir reserviert“ (grün) und grüner Rahmen. Button „Reservieren“ bzw. „Freigeben“ (ghost).
- **Icons**: In der Wunschliste **eigene Inline-SVGs** (kein Icon-Font, keine Bibliothek), 24×24-ViewBox, Linienstil (stroke 1.5, runde Enden, Lucide/Feather-ähnlich): `gift`, `cup` (Kaffeemaschine), `pot` (Fondue), `bike` (Tandem), `heart` (Kochkurs), `leaf` (Olivenbaum), `wine` (Weinkurs), `plane` (Reisekasse). Das Template bringt zusätzlich die **icomoon**-Webfont mit (lokal), die in wedding1 sichtbar kaum genutzt wird. Hamburger aus drei CSS-Balken. Lightbox-Pfeile/Schliessen sind Textzeichen (‹ › ×). Platzhalter-Favicon: Herz-SVG.
- **Porträts**: Bilder mit dünnem Akzent-Ring (1px) + Schatten, leichtes Sepia, max. 360px, Hover-Zoom 1.03. In wedding.css gibt es zusätzlich Rahmen-Varianten `.wl-portrait--round` (Doppelring Papier + Akzent) und `--arch` (Bogenform 4:5), die wedding1 nicht nutzt.
- **Sprachumschalter (`.wl-lang`)**: Pillen-Gruppe DE/FR/AR, aktive Sprache gefüllt (`aria-pressed`).
- **Hinweis-Box (`.wl-hint`)**: gestrichelter Rahmen, z. B. „Speichern im Browser ist nicht möglich…“.
- **Platzhalter-Badge (`.wl-placeholder`)**: gelbliche Pille mit gestricheltem Rand („Platzhalter – Resort noch nicht gebucht“).
- **E-Mail-Vorschau-Dialog (`.wl-dialog`)**: Modal mit An/Betreff/Text (Monospace) und Buttons „Per Mail senden“ (mailto) / „Schliessen“. Nur für den Prototyp.
- **Fakten-Liste (`.wm-facts`)**: `dl` mit Labels in Versalien und Akzentfarbe.

## 5. Galerie-Verhalten (`shared/gallery.js`)

- **Pro Anlass eine eigene Galerie** (Apéro, Hochzeit, Ferien; je 4 Bilder aus `content.js`), unter dem RSVP-Formular der jeweiligen Sektion. Titel „Galerie“. Galerien werden erst nach dem Login gerendert, damit gesperrte Sektionen auch keine Bilder zeigen.
- **Raster, kein Masonry**: CSS-Grid mit 4 Spalten (Mobil unter 768px 2 Spalten), Gap .75rem, **quadratische Kacheln** (1:1, `object-fit: cover`), Radius, Schatten, `loading="lazy"`. Hover/Fokus: Bild zoomt auf 1.05.
- **Lightbox** (eigene, ohne Bibliothek): Vollbild-Overlay (fast schwarz, 93 %), Bild `contain`, Buttons Schliessen (×) / zurück (‹) / weiter (›), Zähler „2 / 4“ (aria-live). Blättern nur **innerhalb der jeweiligen Galerie**, endlos (Wrap-around).
- Bedienung: Klick auf Hintergrund oder × schliesst; Escape; Pfeiltasten (in RTL gespiegelt). `role="dialog"`, `aria-modal`, Fokus geht zum Schliessen-Button und danach zurück.
- **Kein Swipe/Touch-Gesten**, keine Vorschaubilder-Leiste, kein Zoom, kein Download, kein Upload durch Gäste.
- Im Template steckt noch eine zweite alte Lightbox (`.uic-lightbox` in custom.js für `a.image-popup`); in wedding1 ungenutzt.

## 6. Interaktionen & Animationen (`js/custom.js`)

- **Navbar**: transparent über dem Hero; ab 200px Scroll `scrolled` (fester Hintergrund); ab 300px blendet sie beim Runterscrollen aus und beim Hochscrollen wieder ein (`sleep`/`awake`). Hover auf Desktop: Akzent-Unterstrich wächst aus der Mitte (scaleX, .22s).
- **Scrollspy**: aktiver Menüpunkt folgt der sichtbaren Sektion (Messpunkt ein Drittel der Viewport-Höhe).
- **Weiches Scrollen** bei Menü-Klick (mit Navbar-Versatz), mobiles Menü klappt danach zu; `.smoothscroll`-Links springen zum RSVP.
- **Einblend-Animation beim Scrollen**: `.probootstrap-animate` per IntersectionObserver; Effekt `fadeInUp` (animate.css), gestaffelt je 100ms.
- **Hero-Slider**: Überblenden (Opacity 1s), alle 5s, Punkte klickbar; Desktop mit `background-attachment: fixed` (Parallax-Gefühl). Bei `prefers-reduced-motion` kein Autoplay und kein Parallax.
- **Countdown**: live jede Sekunde, Ziel `2027-08-07T14:00+02:00` (Beginn des Apéros), 4 Felder im Flex-Layout (mobil 2×2). Nach Ablauf bleibt er auf 0 stehen (kein Abschlusstext).
- **Hover-Effekte**: Karten heben sich (translateY −5/−6px, stärkerer Schatten), Bilder zoomen leicht, Farbübergänge .2s.
- Mobile-Menü-Button: aria-label wechselt zwischen „Menü öffnen“ und „Menü schliessen“.
- Alle Init-Funktionen laufen erst nach dem Login (`Wedding.onReady`).

## 7. Rollen / Zugriff / Anmeldung / Wunschliste im Prototyp

### Zugriff (`access.js`)
- **Kein Konto, kein Passwort**: Zugang per **persönlichem Code**. Zwei Wege: Link `?g=CODE` (Code wird danach aus der URL entfernt) oder Eingabe im Login-Screen. Gross-/Kleinschreibung und Leerzeichen egal.
- **Login-Screen**: Vollbild-Overlay mit Hero-Foto (Sepia, radialer Verlauf). Darauf eine Papier-Karte mit Doppelrahmen (innere Linie + Outline aussen): Sprachumschalter, „Willkommen zu unserer Hochzeit“ (Versalien, gesperrt), Namen in Pinyon Script, Datum, Feld „Dein persönlicher Code“, Button „Eintreten“, Hilfetext „Den Code findest du auf deiner Einladung.“ Fehler: „Diesen Code kennen wir leider nicht. Bitte prüfe die Schreibweise.“
- Vor dem Login ist **keinerlei Inhalt sichtbar** (CSS blendet `main`/`nav` aus, bis `html.authed` gesetzt ist).
- Code wird in localStorage gemerkt; „Abmelden“ löscht ihn.
- **Rollen = Einladungsprofile** mit Sektionsliste (gestaffelt):
  - `APERO` → apero, wunschliste
  - `HOCHZEIT` → apero, hochzeit, wunschliste
  - `FERIEN` → apero, hochzeit, ferien, wunschliste
  Dazu `maxPersons` (hier 2) und ein persönlicher Gruss pro Profil.
- Nicht freigegebene Sektionen und Menüpunkte (`data-access`) werden **aus dem DOM entfernt**, nicht nur versteckt.
- Kein Admin-/Brautpaar-Bereich im Prototyp.
- Ausdrücklicher Hinweis im Code: Die Gästeliste liegt lesbar im Client-JS. Echter Schutz ist bewusst auf später verschoben.

### Anmeldung / RSVP (`responses.js`)
- Pro freigegebenem Anlass ein eigenes Formular direkt in der Sektion (Apéro, Hochzeit, Ferien separat).
- Zusage/Absage, Personenzahl (1…maxPersons), Bemerkung. Die Antwort kann jederzeit geändert werden. Frist im Text: 31. Mai 2027 (`rsvpBy`).
- Speicherung **nur im Browser** (`wedding:<template>:<code>:rsvp:<id>`); im privaten Modus gibt es einen Hinweis und einen In-Memory-Fallback.
- Jede Änderung löst `Wedding.notify()` aus und zeigt eine **E-Mail-Vorschau** an das Brautpaar (mailto-Link, max. 1800 Zeichen). Betreff z. B. „[Hochzeit Jana & Claudio] Zusage Hochzeitsfest – Name“, geänderte Antworten sind markiert. Gedacht als Stelle, die später durch einen Serveraufruf ersetzt wird.
- Bei einem Sprachwechsel bleiben ungespeicherte Eingaben erhalten.

### Wunschliste
- 8 Geschenke mit Icon, Titel, Text und Richtpreis in CHF (z. B. Kaffeemaschine 650, Fondue-Set 120, Tandem-Velo 900, Pasta-Kochkurs 240, Leinen-Bettwäsche 180, Olivenbaum 150, Weinseminar 160, „Beitrag an die Reisekasse“ 100).
- Gäste können ein Geschenk **reservieren** und wieder **freigeben**. Ihre eigene Reservation sehen sie markiert.
- **Lücke im Prototyp**: Die Reservation liegt nur im eigenen Browser. Andere Gäste sehen nicht, dass etwas schon reserviert ist (kein gemeinsamer Zustand, keine Teilbeträge, kein „vergeben“-Status). Darauf weist der Hinweis „Prototyp: Reservationen werden nur in deinem Browser gespeichert.“ hin.
- Auch hier geht bei jeder Reservation oder Freigabe eine E-Mail-Vorschau ans Brautpaar.

### Mehrsprachigkeit (`i18n.js`)
- DE (Fallback), FR, AR. Bei AR schaltet die Seite auf RTL, lädt das RTL-Bootstrap und arabische Webfonts, setzt letter-spacing auf 0 und hebt die Versalien auf. Lateinische Schnipsel (Codes, Adressen, Zeiten) bleiben LTR.

## 8. Tonalität der Texte

- **Du/ihr, nie Sie**. Einzelne Gäste werden geduzt (Login, RSVP), die Gästegruppe wird mit „ihr“ angesprochen (Sektionstexte). Das Paar spricht als **„wir“**.
- Herzlich, persönlich, leicht verspielt, schweizerisches Hochdeutsch (ss statt ß: „stossen“, „grösste“, „schliessen“; Wörter wie „Velo“, „Apéro“, „Nachtessen“, „Parkplätze“).
- Beispielsätze:
  - „Nach der Ziviltrauung am Vormittag stossen wir im Park von Schloss Hünegg direkt am Thunersee mit euch an – mit Blick auf die Berge, feinen Häppchen und hoffentlich viel Sonne.“
  - „Das grösste Geschenk ist, dass ihr mit uns feiert. Wer uns trotzdem etwas schenken möchte, kann hier ein Geschenk reservieren.“
  - „Bitte gebt uns bis am 31. Mai 2027 Bescheid. Ihr könnt eure Antwort jederzeit ändern.“
  - „Bist du dabei?“ – „Ja, gerne“ / „Leider nicht“
  - „Danke! Deine Antwort ist gespeichert.“
  - „Den Code findest du auf deiner Einladung.“
  - Bräutigam: „Ruhig, neugierig und immer mit einer Thermoskanne Tee im Rucksack – für alle Fälle.“
  - Praktische Hinweise mit Augenzwinkern: „Der Park hat Kieswege – bequeme Schuhe sind eine gute Idee.“
- Eyebrows klein geschrieben und poetisch: „zum Anstossen“, „das Fest“, „danach geht’s weiter“, „mit Dank“, „seid dabei“.
- Gedankenstriche (–) und Guillemets («…») werden durchgehend verwendet.
- Hinweis: Die Anrede ist gemischt. Der Login sagt „Dein persönlicher Code“ (du), die Sektionstexte richten sich an „euch“. FR verwendet „vous“.

## 9. Platzhalter (`platzhalter/index.html`, live)

- **Farben**: `--ivory #f6f1ea` (Hintergrund, theme-color), `--paper #fbf8f3` (Countdown-Kacheln), `--ink #2b2622` (Text), `--muted #7a6f64`, `--gold #a8875a` (Akzent: Eyebrow, „&“, Ornament, Herz-Favicon), `--gold-soft rgba(168,135,90,.28)` (Kachel-Rahmen). Insgesamt **Elfenbein + Gold**, heller und zurückhaltender als das Rose-Gold/Karamell des Prototyps.
- **Schriften** (Google Fonts): **Cormorant Garamond** 400/500/400 kursiv (Haupt-Serif für Datum, Zahlen, Notiz), **Great Vibes** (Script für die Namen, clamp 3.4–7.2rem), **Jost** 300/400 (Sans für Eyebrow und Labels: Versalien, letter-spacing .2–.42em).
- **Bild**: ein Foto `img/jana-claudio.jpg` („Jana und Claudio tanzen barfuss am Strand“). Mobil oben (58svh) mit weichem Übergang ins Elfenbein, Desktop ab 900px links (Split 1.25 : 1), auch Querformat-Handy als Split. Das Bild „setzt sich“ beim Laden (Scale 1.06 → 1, 2.4s).
- **Aufbau**: Eyebrow „Wir heiraten“ → Namen „Jana & Claudio“ (das & in Cormorant kursiv, Gold) → Ornament (Goldlinien mit Herz) → „Samstag, 7. August 2027“ → Countdown in 4 Papier-Kacheln (Tage/Stunden/Minuten/Sekunden, tabellarische Ziffern) → kursive Notiz.
- **Animation**: Textelemente steigen gestaffelt auf (rise, je .15s versetzt); `prefers-reduced-motion` wird beachtet.
- **Countdown**: Ziel 07.08.2027 00:00 (Mitternacht, nicht 14:00 wie im Prototyp). Am Tag selbst: „Heute ist unser grosser Tag!“, danach: „Wir haben Ja gesagt.“
- **Ton**: „Unsere Hochzeitswebsite entsteht gerade – schaut bald wieder vorbei.“ (ihr-Form, wir-Perspektive, warm und knapp). Sprache `de-CH`.
- Auslieferung per nginx-Docker (Dockerfile, compose.yaml, nginx.conf).

## 10. Auffälligkeiten / was nicht zur Produktionsapp passt

1. **Google Fonts per CDN** (Alice, Zilla Slab, Pinyon Script, Noto Naskh Arabic, Reem Kufi; im Platzhalter Cormorant Garamond, Great Vibes, Jost). Datenschutz (IP-Übertragung, DSG/DSGVO) → in Produktion selbst hosten.
2. **Template-Lizenz uiCookies**: Der Footer enthält den Credit „© 2026 uiCookies:Wedding. All Rights Reserved. Designed & Developed by uicookies.com“. Kostenlose uiCookies-Templates verlangen in der Regel, dass der Credit sichtbar bleibt (Lizenz vor einer Wiederverwendung prüfen). Für eine Eigenentwicklung sollte man das Template nicht weiterverwenden, nur die Designsprache übernehmen.
3. **Demo-Bilder von Unsplash** (laut README) bzw. Platzhalterfotos in `shared/img`. Echte Fotos fehlen noch.
4. **Zwei verschiedene Designsprachen**: Prototyp = Rose-Gold/Karamell, Alice + Zilla Slab + Pinyon Script, Slab-Serif-Versalien. Platzhalter (live) = Elfenbein/Gold, Cormorant + Great Vibes + Jost. Für die App muss man sich festlegen. Der Platzhalter ist neuer, ruhiger und live.
5. **Altlasten**: Bootstrap 5 als vollständiges CSS (230 KB) plus RTL-Build, animate.css (74 KB), flexslider/magnific-popup-CSS, icomoon-Font, ungenutzter Code (Testimonial-Rotator, Such-Overlay, uic-lightbox, `.btn-register`). Mehrere CSS-Schichten überschreiben sich gegenseitig (style → template-bs5 → wedding.css → wedding-modern), teils mit `!important`.
6. **Sicherheit / Daten**: Gästeliste mit Codes im Client lesbar. Zugriffsschutz nur über das DOM. RSVP und Wunschliste nur in localStorage. Die „Benachrichtigung“ ist nur eine mailto-Vorschau. Für die Spring-Boot-App muss das alles auf den Server.
7. **Wunschliste ohne gemeinsamen Zustand**: Doppelreservationen sind möglich. Die App braucht einen „bereits vergeben“-Status für alle.
8. **Externe Karten-Links** auf Google Maps (neuer Tab). Das ist ok, aber man sollte sich bewusst dafür entscheiden.
9. **Galerie**: kein Swipe auf Touch-Geräten, obwohl Gäste vor allem mobil zugreifen. Kein Upload für Gästefotos.
10. **Countdown-Ziel uneinheitlich**: Prototyp 14:00 (Apéro), Platzhalter 00:00. Der Prototyp hat keinen Zustand für „nach dem Fest“.
11. **Anrede uneinheitlich** (du im Login/RSVP, ihr in den Sektionen). Für Paare oder Familien mit einem gemeinsamen Code wäre „ihr“ konsistenter.
12. `noindex, nofollow` ist gesetzt. Das sollte auch in Produktion so bleiben.
13. Gute Punkte, die man übernehmen kann: `prefers-reduced-motion` wird beachtet, ARIA bei Dialogen und Lightbox mit Fokus-Rückgabe, RTL-Fähigkeit, Silbentrennung bei langen deutschen Wörtern, kein horizontales Scrollen, Hinweis bei fehlendem Speicher, Entwürfe bleiben beim Sprachwechsel erhalten.
