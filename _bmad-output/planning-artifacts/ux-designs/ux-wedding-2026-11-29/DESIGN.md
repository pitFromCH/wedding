---
name: Hochzeit Jana & Claudio
description: Zwei visuelle Welten – ein neutrales Tabler-Backoffice (Bootstrap 5) für den Administrator und ein warmer, „eher moderner“ Gästebereich auf Basis von Prototyp V1 (wedding1), dessen Tokens die Braut mehrfach austauschen wird.
status: draft
created: 2026-11-29
updated: 2026-12-06
sources:
  - ../../prds/prd-wedding-2026-11-29/prd.md
  - ../../prds/prd-wedding-2026-11-29/addendum.md
colors:
  # ---------- Admin (Tabler-Basis, unabhängig vom Gästedesign) ----------
  admin-bg: '#f6f8fb'
  admin-surface: '#ffffff'
  admin-line: '#e6e8ee'
  admin-text: '#1d273b'
  admin-text-secondary: '#4b5565'
  admin-muted: '#667085'
  admin-accent: '#c48a5a'
  admin-accent-soft: '#f6ece3'
  admin-primary: '#8c5730'
  admin-primary-hover: '#74471f'
  admin-on-primary: '#ffffff'
  admin-ok: '#1e7a44'
  admin-ok-soft: '#e5f5ec'
  admin-ok-bar: '#2f9e5b'
  admin-danger: '#c0392b'
  admin-danger-soft: '#fbe9e7'
  admin-wait: '#8a5a12'
  admin-wait-soft: '#fdf3e1'
  admin-info: '#2b5cb8'
  admin-info-soft: '#e8effc'
  admin-neutral-soft: '#eef0f4'
  admin-row-selected: '#fbf6f1'
  admin-row-error: '#fdf4f3'
  # ---------- Gästebereich (Prototyp V1, austauschbar) ----------
  guest-bg: '#ffffff'
  guest-paper: '#fbf7f2'
  guest-card: '#ffffff'
  guest-text: '#5f5952'
  guest-heading: '#2c2620'
  guest-muted: '#7a726b'
  guest-line: '#ece7e1'
  guest-accent: '#c48a5a'
  guest-accent-deep: '#a86f42'
  guest-primary: '#8c5730'
  guest-on-primary: '#ffffff'
  guest-band-start: '#cf9469'
  guest-band-end: '#bd7748'
  guest-band-dark-start: '#a97046'
  guest-band-dark-end: '#8c5730'
  guest-on-band: '#ffffff'
  guest-eyebrow-on-band: '#fbe6cf'
  guest-footer: '#241d18'
  guest-footer-link: '#e2bd97'
  guest-ok: '#5d7556'
  guest-no: '#9a4040'
  guest-pending: '#9a938c'
  guest-scrim: '#1a1512'
  guest-lightbox-bg: '#140c0a'
  # ---------- Platzhalter (nur Referenz, bleibt unverändert) ----------
  placeholder-ivory: '#f6f1ea'
  placeholder-ink: '#2b2622'
  placeholder-gold: '#a8875a'
typography:
  # Admin: Systemschrift, kein Webfont-Download
  admin-body:
    fontFamily: 'system-ui, -apple-system, "Segoe UI", Roboto, sans-serif'
    fontSize: 14px
    fontWeight: '400'
    lineHeight: '1.45'
  admin-page-title:
    fontFamily: 'system-ui, -apple-system, "Segoe UI", Roboto, sans-serif'
    fontSize: 20px
    fontWeight: '700'
    lineHeight: '1.3'
  admin-section-title:
    fontFamily: 'system-ui, -apple-system, "Segoe UI", Roboto, sans-serif'
    fontSize: 15px
    fontWeight: '600'
    lineHeight: '1.3'
  admin-table-header:
    fontFamily: 'system-ui, -apple-system, "Segoe UI", Roboto, sans-serif'
    fontSize: 12px
    fontWeight: '600'
    lineHeight: '1.3'
    letterSpacing: 0.03em
  admin-kpi:
    fontFamily: 'system-ui, -apple-system, "Segoe UI", Roboto, sans-serif'
    fontSize: 26px
    fontWeight: '700'
    lineHeight: '1.1'
  admin-small:
    fontFamily: 'system-ui, -apple-system, "Segoe UI", Roboto, sans-serif'
    fontSize: 12px
    fontWeight: '400'
    lineHeight: '1.4'
  # Gästebereich: Prototyp V1, selbst gehostet (woff2)
  guest-body:
    fontFamily: 'Alice, Georgia, serif'
    fontSize: 18px
    fontWeight: '400'
    lineHeight: '1.75'
  guest-hero:
    fontFamily: '"Zilla Slab", Georgia, serif'
    fontSize: 110px
    fontWeight: '700'
    lineHeight: '1.0'
    letterSpacing: 0.01em
  guest-hero-mobile:
    fontFamily: '"Zilla Slab", Georgia, serif'
    fontSize: 54px
    fontWeight: '700'
    lineHeight: '1.05'
  guest-h2:
    fontFamily: '"Zilla Slab", Georgia, serif'
    fontSize: 2.827em
    fontWeight: '700'
    lineHeight: '1.15'
    letterSpacing: -0.005em
  guest-h2-mobile:
    fontFamily: '"Zilla Slab", Georgia, serif'
    fontSize: 2rem
    fontWeight: '700'
    lineHeight: '1.2'
  guest-h3:
    fontFamily: '"Zilla Slab", Georgia, serif'
    fontSize: 1.414em
    fontWeight: '700'
    lineHeight: '1.25'
  guest-script:
    fontFamily: '"Pinyon Script", cursive'
    fontSize: clamp(1.8rem, 4vw, 2.6rem)
    fontWeight: '400'
    lineHeight: '1.2'
  guest-meta:
    fontFamily: 'Alice, Georgia, serif'
    fontSize: 0.78rem
    fontWeight: '400'
    lineHeight: '1.4'
    letterSpacing: 0.12em
  guest-label:
    fontFamily: 'Alice, Georgia, serif'
    fontSize: 0.78rem
    fontWeight: '500'
    lineHeight: '1.4'
    letterSpacing: 0.14em
  guest-button:
    fontFamily: 'Alice, Georgia, serif'
    fontSize: 0.875rem
    fontWeight: '500'
    lineHeight: '1.2'
    letterSpacing: 0.1em
  guest-nav:
    fontFamily: 'Alice, Georgia, serif'
    fontSize: 0.8rem
    fontWeight: '600'
    lineHeight: '1.2'
    letterSpacing: 0.04em
  guest-countdown:
    fontFamily: '"Zilla Slab", Georgia, serif'
    fontSize: 52px
    fontWeight: '700'
    lineHeight: '1.0'
rounded:
  admin-sm: 4px
  admin-md: 6px
  admin-lg: 8px
  admin-xl: 10px
  guest-sm: 10px
  guest-md: 14px
  guest-lg: 18px
  full: 9999px
spacing:
  '1': 4px
  '2': 8px
  '3': 12px
  '4': 16px
  '5': 24px
  '6': 32px
  '7': 48px
  '8': 64px
  admin-sidebar: 232px
  admin-page-pad-x: 28px
  admin-page-pad-y: 22px
  admin-content-max: 1200px
  admin-side-panel: 420px
  admin-desktop-min: 1280px
  guest-gutter-mobile: 16px
  guest-section-y: 96px
  guest-section-y-mobile: 56px
  guest-card-inset: 9px
  guest-gallery-gap: 12px
  guest-tap-min: 44px
components:
  # ---------- Admin ----------
  admin-sidebar:
    background: '{colors.admin-surface}'
    border: '1px solid {colors.admin-line}'
    width: '{spacing.admin-sidebar}'
  admin-nav-item-active:
    background: '{colors.admin-accent-soft}'
    foreground: '{colors.admin-primary}'
    radius: '{rounded.admin-md}'
  admin-button-primary:
    background: '{colors.admin-primary}'
    foreground: '{colors.admin-on-primary}'
    hover: '{colors.admin-primary-hover}'
    radius: '{rounded.admin-md}'
  admin-button-secondary:
    background: '{colors.admin-surface}'
    foreground: '{colors.admin-text}'
    border: '1px solid {colors.admin-line}'
    radius: '{rounded.admin-md}'
  admin-button-danger:
    background: '{colors.admin-danger}'
    foreground: '{colors.admin-on-primary}'
    radius: '{rounded.admin-md}'
  admin-card:
    background: '{colors.admin-surface}'
    border: '1px solid {colors.admin-line}'
    radius: '{rounded.admin-lg}'
  admin-kpi-card:
    background: '{colors.admin-surface}'
    value: '{typography.admin-kpi}'
    bar-yes: '{colors.admin-ok-bar}'
    bar-no: '{colors.admin-danger}'
    bar-open: '{colors.admin-neutral-soft}'
    bar-wishlist: '{colors.admin-accent}'
  admin-status-chip:
    radius: '{rounded.full}'
    typography: '{typography.admin-small}'
    ok: '{colors.admin-ok} on {colors.admin-ok-soft}'
    no: '{colors.admin-danger} on {colors.admin-danger-soft}'
    wait: '{colors.admin-wait} on {colors.admin-wait-soft}'
    info: '{colors.admin-info} on {colors.admin-info-soft}'
    neutral: '{colors.admin-text-secondary} on {colors.admin-neutral-soft}'
  admin-role-badge:
    size: 22px
    radius: '{rounded.admin-sm}'
    on: '{colors.admin-primary} on {colors.admin-accent-soft}'
    off: '{colors.admin-muted} on {colors.admin-neutral-soft}'
  admin-filter-tabs:
    active-border: '{colors.admin-accent}'
    counter-active: '{colors.admin-primary} on {colors.admin-accent-soft}'
    counter: '{colors.admin-text-secondary} on {colors.admin-neutral-soft}'
  admin-table:
    header: '{typography.admin-table-header}'
    border: '1px solid {colors.admin-line}'
    row-error: '{colors.admin-row-error}'
  admin-stepper:
    active: '{colors.admin-primary} on {colors.admin-accent-soft}'
    done: '{colors.admin-ok}'
    todo: '{colors.admin-muted}'
  admin-progress:
    track: '{colors.admin-neutral-soft}'
    fill: '{colors.admin-accent}'
    height: 12px
    radius: '{rounded.full}'
  admin-batch-cell:
    done: '{colors.admin-ok} on {colors.admin-ok-soft}'
    running: '{colors.admin-on-primary} on {colors.admin-primary}'
    pending: '{colors.admin-muted} on {colors.admin-neutral-soft}'
    cancelled: '{colors.admin-text-secondary} on {colors.admin-neutral-soft}'
    radius: '{rounded.admin-sm}'
  admin-side-panel:
    background: '{colors.admin-surface}'
    width: '{spacing.admin-side-panel}'
    border: '1px solid {colors.admin-line}'
  admin-dropzone:
    border: '2px dashed {colors.admin-line}'
    radius: '{rounded.admin-xl}'
  admin-mail-preview:
    background: '{colors.guest-paper}'
    border: '1px solid {colors.admin-line}'
    radius: '{rounded.admin-lg}'
  admin-icon-tile:
    size: 38px
    background: '{colors.admin-accent-soft}'
    foreground: '{colors.admin-primary}'
    radius: '{rounded.admin-lg}'
  # ---------- Gästebereich ----------
  guest-navbar:
    background-top: transparent
    background-scrolled: '{colors.guest-bg}'
    typography: '{typography.guest-nav}'
    underline: '{colors.guest-accent}'
  guest-button-primary:
    background: '{colors.guest-primary}'
    foreground: '{colors.guest-on-primary}'
    hover: '{colors.guest-heading}'
    radius: '{rounded.full}'
    typography: '{typography.guest-button}'
    min-height: '{spacing.guest-tap-min}'
  guest-button-ghost:
    background: transparent
    foreground: '{colors.guest-primary}'
    border: '1px solid {colors.guest-primary}'
    radius: '{rounded.full}'
    min-height: '{spacing.guest-tap-min}'
  guest-info-card:
    background: '{colors.guest-card}'
    radius: '{rounded.guest-md}'
    inset-line: '1px solid {colors.guest-line} at {spacing.guest-card-inset}'
  guest-rsvp-card:
    background: '{colors.guest-card}'
    radius: '{rounded.guest-lg}'
    status-bar-yes: '{colors.guest-ok}'
    status-bar-no: '{colors.guest-no}'
    status-bar-open: '{colors.guest-pending}'
  guest-choice-pill:
    radius: '{rounded.full}'
    selected: '{colors.guest-on-primary} on {colors.guest-primary}'
    unselected: '{colors.guest-text} on {colors.guest-paper}'
    min-height: '{spacing.guest-tap-min}'
  guest-wish-card:
    background: '{colors.guest-card}'
    radius: '{rounded.guest-md}'
    icon-circle: '{colors.guest-primary} on {colors.guest-paper}'
    selected-border: '{colors.guest-primary}'
    reserved-border: '{colors.guest-ok}'
  guest-selection-bar:
    background: '{colors.guest-heading}'
    foreground: '{colors.guest-on-primary}'
  guest-gallery-tile:
    radius: '{rounded.guest-sm}'
    gap: '{spacing.guest-gallery-gap}'
  guest-lightbox:
    background: '{colors.guest-lightbox-bg}'
  guest-lang-switch:
    radius: '{rounded.full}'
    active: '{colors.guest-on-primary} on {colors.guest-primary}'
  guest-login-card:
    background: '{colors.guest-paper}'
    radius: '{rounded.guest-md}'
  guest-countdown-band:
    background: 'linear-gradient(135deg, {colors.guest-band-start}, {colors.guest-band-end})'
    foreground: '{colors.guest-on-band}'
    number: '{typography.guest-countdown}'
  guest-portrait:
    ring: '1px solid {colors.guest-accent}'
    max-width: 360px
  guest-alert:
    background: '{colors.guest-paper}'
    border: '1px dashed {colors.guest-accent}'
    radius: '{rounded.guest-sm}'
  guest-footer:
    background: '{colors.guest-footer}'
    link: '{colors.guest-footer-link}'
---

## Brand & Style

Die App hat **zwei getrennte visuelle Welten**, die bewusst nichts voneinander erben – ausser einem einzigen Farbakzent.

**Admin – ruhiges Backoffice.** Ein neutrales, „low-chrome“ Werkzeug auf Basis von **Tabler** (MIT, Bootstrap 5): viel Weissraum, flache Karten, dezente Linien, Systemschrift. Das Admin-Design soll Peter beim Arbeiten mit 60–80 Haushalten nicht ablenken; Status liest man an Chips und Zählern, nicht an Dekoration. Der einzige Hochzeitsbezug ist der Rose-Gold-Akzent `{colors.admin-accent}` (Markenquadrat, aktive Tabs, Fortschrittsbalken). **Designrunden der Braut betreffen den Admin nicht** – die `admin-*`-Tokens sind eingefroren.

**Gäste – warm, persönlich, „eher modern“.** Ausgangspunkt ist **Prototyp V1 (wedding1)**: warmes Weiss und Papier-Creme, Rose-Gold/Karamell, Slab-Serif-Überschriften, ein Script-Akzent für poetische Eyebrows, grosse Fotos mit leichtem Sepia. Richtung „eher modern“ heisst: grosszügiger Weissraum, Typografie als Hauptdarsteller, sparsame Animation, kein verschnörkeltes Ornament. Die Braut wird Farben, Schriften, Bilder und Layout noch mehrfach ändern (NFR-8) – deshalb leben alle Gästewerte als `guest-*`-Tokens an genau einer Stelle. `[ASSUMPTION: Die guest-Tokens werden als CSS Custom Properties in einer einzigen Theme-Datei (z. B. theme-guest.css) gepflegt; Templates verwenden ausschliesslich diese Variablen, nie Hex-Werte.]`

**Platzhalter – unverändert.** Die Seite unter `platzhalter/` (Elfenbein/Gold, Cormorant Garamond, Great Vibes, Jost) wird bis zum Go-live direkt weiterverwendet, nicht redesignt. Die `placeholder-*`-Tokens stehen nur zur Referenz hier; sie sind keine Vorlage für den Gästebereich.

Visuelle Referenzen: `imports/extract-prototyp-v1.md` (Gästebereich und Platzhalter, beschreibend), `imports/research-inspiration.md` (Tabler, PhotoSwipe), `.working/admin-gaeste-varianten.html` (Admin-Übersicht und Variante B) und `.working/admin-ablaeufe.html` (Import, Einladungsversand, Wunschliste). **Bei Konflikten gilt dieses Dokument bzw. EXPERIENCE.md, nicht der Mock.**

## Colors

### Admin

- **Hintergrund & Flächen** – `{colors.admin-bg}` als Seitengrund, `{colors.admin-surface}` für Karten, Sidebar und Tabellen, `{colors.admin-line}` für alle Trennlinien. Aus dem Mock übernommen, entspricht dem Tabler-Grundton.
- **Text** – `{colors.admin-text}` für Inhalt, `{colors.admin-text-secondary}` für Sekundärtext auf grauen Flächen, `{colors.admin-muted}` für Untertitel, Datumsangaben, Tabellenköpfe (nur auf Weiss; 4.9:1).
- **Akzent** – `{colors.admin-accent}` `#c48a5a` ist der Rose-Gold-Ton aus V1. Er wird **nur für Nicht-Text** verwendet: Markenquadrat, Unterstrich aktiver Tab, Fortschrittsbalken, Wunschliste-Balken. Auf Weiss erreicht er nur 2.95:1 und ist damit für Text und weisse Schrift ungeeignet.
- **Primär** – `{colors.admin-primary}` `#8c5730` ist die abgedunkelte Akzentfarbe für Primärbuttons, Links, aktive Navigation und Zähler auf `{colors.admin-accent-soft}` (weiss auf Primär 6.0:1). `[ASSUMPTION: Der Mock füllt Buttons mit #c48a5a und weisser Schrift; das verfehlt WCAG AA. Die Primärfläche wird deshalb auf #8c5730 abgedunkelt, der Akzent bleibt dekorativ.]`
- **Status** – vier semantische Paare (Text auf Soft-Fläche): Zusage/OK `{colors.admin-ok}` auf `{colors.admin-ok-soft}`, Absage/Fehler/gesperrt `{colors.admin-danger}` auf `{colors.admin-danger-soft}`, Warten/offen/Link offen `{colors.admin-wait}` auf `{colors.admin-wait-soft}`, Information/„auto“/laufende Etappe `{colors.admin-info}` auf `{colors.admin-info-soft}`. `[ASSUMPTION: Die Textfarben ok/wait/info sind gegenüber dem Mock (#2f9e5b, #b7791f, #3b6fd4) abgedunkelt, damit 12-px-Chips ≥ 4.5:1 erreichen; der hellere Grünton bleibt als {colors.admin-ok-bar} für Balken.]`
- **Zeilen** – `{colors.admin-row-error}` markiert fehlerhafte Importzeilen, `{colors.admin-row-selected}` ausgewählte Zeilen.

Nicht verwendet: Verläufe, Bildhintergründe, die Gästefarben (ausser in der E-Mail-Vorschau `admin-mail-preview`, die das Gästepapier zeigt).

### Gästebereich

- **Grund** – `{colors.guest-bg}` (weisse Sektionen) und `{colors.guest-paper}` (Papier-Creme für Login-Karte, Icon-Kreise, Hinweise).
- **Text** – `{colors.guest-heading}` für Überschriften (warmes Anthrazit), `{colors.guest-text}` für Fliesstext (6.9:1), `{colors.guest-muted}` für Adressen, Notizen und Sekundärtext (4.7:1). `[ASSUMPTION: Das V1-Muted #9a938c (3.0:1) wird als Textfarbe durch das gemeinsame UI-Muted #7a726b ersetzt; #9a938c bleibt nur als {colors.guest-pending} für den grauen Statusbalken.]`
- **Akzent** – `{colors.guest-accent}` (Rose-Gold) für Dekoration: Script-Eyebrows, 64×2-px-Strich unter h2, Navigations-Unterstrich, Porträtring, Textselektion. `{colors.guest-accent-deep}` ist sein Hover-/Tiefenton.
- **Primär** – `{colors.guest-primary}` für Buttons, Links, kleine Versalien-Labels (Datum, Fakten) und ausgewählte Pillen. `[ASSUMPTION: Wie im Admin wird für Text und gefüllte Buttons der dunkle Bandton #8c5730 statt #c48a5a verwendet, um AA zu erfüllen; die Braut kann den Ton ändern, muss aber ≥ 4.5:1 halten.]`
- **Bänder** – `{colors.guest-band-start}`→`{colors.guest-band-end}` (Countdown, Hochzeit-Sektion) und `{colors.guest-band-dark-start}`→`{colors.guest-band-dark-end}` (Wunschliste), Text darauf `{colors.guest-on-band}`; Eyebrows auf Bändern `{colors.guest-eyebrow-on-band}`. `[ASSUMPTION: Weisser Fliesstext auf dem hellen Band erreicht ca. 2.6:1; auf Bändern steht deshalb nur grosser Text (≥ 24 px) oder der Text sitzt in einer weissen Karte.]`
- **Status** – Zusage `{colors.guest-ok}`, Absage/Fehler `{colors.guest-no}`, keine Antwort `{colors.guest-pending}` (gedeckt, nie grell).
- **Dunkel** – `{colors.guest-footer}` mit Links `{colors.guest-footer-link}`; Hero-Scrim auf Basis `{colors.guest-scrim}`; Lightbox-Hintergrund `{colors.guest-lightbox-bg}` (93 % Deckkraft).

**Bildbehandlung:** Fotos erhalten wie in V1 ein leichtes Sepia (`sepia(.06–.12) saturate(.92)`) – gilt für Hero, Porträts und Anlassbilder, **nicht** für die Galerie-Vollbildansicht. `[ASSUMPTION: In der PhotoSwipe-Vollbildansicht werden Fotos unverfälscht gezeigt.]`

Kein Dark Mode – weder Admin noch Gäste. `[ASSUMPTION]`

## Typography

### Admin

Systemschrift-Stack (`system-ui, -apple-system, "Segoe UI", Roboto, sans-serif`) – nichts herunterzuladen, nichts selbst zu hosten. `[ASSUMPTION: Tablers Standardschrift Inter wird nicht eingebunden; der Mock nutzt bereits die Systemschrift.]`

| Rolle | Token | Einsatz |
|---|---|---|
| Fliesstext | `{typography.admin-body}` | Tabellen, Formulare, Listen |
| Seitentitel | `{typography.admin-page-title}` | h1 pro Seite („Gäste“, „Rückmeldungen“) |
| Abschnitt | `{typography.admin-section-title}` | Karten-Kopf („Was ist zu tun?“, „1 · Vorschau & bestätigen“) |
| Tabellenkopf | `{typography.admin-table-header}` | Versalien, `{colors.admin-muted}` |
| Kennzahl | `{typography.admin-kpi}` | KPI-Kacheln, Zusammenfassungen im Import/Versand |
| Klein | `{typography.admin-small}` | Chips, Hinweise, Datumsspalten |

Zahlen in Tabellen und Zählern mit `font-variant-numeric: tabular-nums`.

### Gästebereich

Drei Familien aus V1, **selbst gehostet als woff2** (NFR-17, kein Google-Fonts-CDN):

- **Alice** (Serif) – Fliesstext `{typography.guest-body}`, Labels, Buttons. Basis 18 px, Zeilenhöhe 1.75.
- **Zilla Slab 700** – Überschriften. Hero `{typography.guest-hero}` (Tablet 85 px, Mobil `{typography.guest-hero-mobile}`), Versalien, weiss mit Textschatten; h2 `{typography.guest-h2}` (mobil `{typography.guest-h2-mobile}`, `hyphens: auto` für lange deutsche, französische und italienische Wörter); h3 `{typography.guest-h3}`; Countdown-Ziffern `{typography.guest-countdown}`.
- **Pinyon Script** – nur als Akzent: Eyebrows `{typography.guest-script}` in Kleinschreibung („zum Anstossen“, „das Fest“) und das „&“ zwischen den Namen. Nie für Informationen, die man lesen *muss*.

Versalien-Labels (Datum, Fakten, Formularlabels) mit `{typography.guest-meta}` bzw. `{typography.guest-label}`, Farbe `{colors.guest-primary}` oder `{colors.guest-muted}`. Navigation `{typography.guest-nav}`.

`[ASSUMPTION: Die Mindestgrösse für lesbaren Gästetext ist 16 px (Labels in Versalien ausgenommen, mind. 12.5 px); das V1-Label .72rem wird auf .78rem angehoben.]` Die Schriften selbst sind Kandidat für die Designrunden der Braut – sie werden ausschliesslich über die Typografie-Tokens getauscht.

## Layout & Spacing

Gemeinsame 4-px-Basis `{spacing.1}`…`{spacing.8}` (4 → 64 px), kompatibel zur Bootstrap-Spacer-Skala.

### Admin

- **Rahmen:** vertikale Sidebar `{spacing.admin-sidebar}` links (Tabler `navbar-vertical`), Inhalt rechts mit Innenabstand `{spacing.admin-page-pad-y}` / `{spacing.admin-page-pad-x}`, Inhaltsbreite max. `{spacing.admin-content-max}`.
- **Seitenkopf:** Titel + Untertitel links, Aktionen rechts (Sekundär-Buttons zuerst, Primär-Button ganz rechts); bricht bei Platzmangel um.
- **Raster:** KPI-Kacheln `repeat(auto-fit, minmax(210px, 1fr))`; Übersicht darunter zweispaltig 2:1 („Was ist zu tun?“ | „Letzte Aktivitäten“); Versand zweispaltig 1:1 (Vorschau | Fortschritt); Wunschliste Liste + Seitenpanel `{spacing.admin-side-panel}`.
- **Optimiert ab `{spacing.admin-desktop-min}`.** Darunter klappt die Sidebar zur Top-Navigation mit Hamburger, Mehrspalter stapeln sich, Tabellen scrollen horizontal. **Keine Kartenansicht** für Tabellen.

### Gästebereich (mobile-first)

- Seitenrand mobil `{spacing.guest-gutter-mobile}`, Bootstrap-Container ab `md`.
- Sektionen vertikal `{spacing.guest-section-y-mobile}` mobil, `{spacing.guest-section-y}` ab `lg`.
- Anlass-Sektionen: Foto (3:2) + Info-Karte, mobil gestapelt, ab `lg` zweispaltig `col-lg-6`/`col-lg-6` im Zickzack (Hochzeit spiegelt).
- Wunschliste: `repeat(auto-fill, minmax(230px, 1fr))`, Gap 1.2 rem.
- Galerie: 2 Spalten mobil, 3 ab `md`, 4 ab `lg`, Gap `{spacing.guest-gallery-gap}`. `[ASSUMPTION: 3 Spalten auf Tablet ergänzt V1, das nur 2/4 kennt.]`
- Kein horizontales Scrollen (`overflow-x: clip`).

## Elevation & Depth

**Admin – flach.** Karten haben eine 1-px-Linie `{colors.admin-line}`, keinen Schatten. Ausnahmen: Seitenpanel/Offcanvas und Modale bekommen den Tabler-Standardschatten, damit sie über der Seite liegen. Keine Hover-Hebeeffekte.

**Gäste – weich und warm.** V1-Schatten mit warmem Braunstich: Ruhe `0 2px 10px rgba(60,40,25,.06), 0 8px 30px rgba(60,40,25,.07)`, Hover `0 18px 44px rgba(60,40,25,.18)`. Karten und Galeriekacheln heben sich beim Hover um 5 px (nur Zeigegeräte). Info-Karten zeigen zusätzlich die feine Innenlinie im Abstand `{spacing.guest-card-inset}` („Passepartout“). Primärbuttons tragen einen farbigen Schatten aus dem Akzent. Tonale Ebenen: Weiss → Papier → farbiges Band → dunkler Footer.

## Shapes

- **Admin:** knapp und werkzeughaft – Inputs/Rollen-Badges `{rounded.admin-sm}`, Buttons/Nav-Items `{rounded.admin-md}`, Karten `{rounded.admin-lg}`, Dropzone `{rounded.admin-xl}`. Pillen (`{rounded.full}`) nur für Status-Chips, Zähler und Sprach-/Kategorie-Pillen.
- **Gäste:** weicher – Formularfelder und Galeriekacheln `{rounded.guest-sm}`, Info- und Wunschkarten `{rounded.guest-md}`, RSVP-Karte `{rounded.guest-lg}`. Alle Buttons, Auswahl-Pillen und der Sprachumschalter als Pille `{rounded.full}`. Icon-Kreise der Wunschliste rund.

## Components

Komponentennamen sind in beiden Spines identisch. Verhalten steht in EXPERIENCE.md › Component Patterns.

### Admin (Tabler-Komponenten mit Akzent-Delta)

| Komponente | Visuelle Spezifikation |
|---|---|
| **admin-sidebar** | Weiss, rechte Linie; oben Marke (Akzent-Quadrat 26 px + „Jana & Claudio · Admin“), darunter Navigation mit Zählern rechts in `{colors.admin-muted}`. Aktiver Eintrag `admin-nav-item-active`: `{colors.admin-accent-soft}`-Fläche, `{colors.admin-primary}`-Text, 600. |
| **admin-button-primary / -secondary / -danger** | Primär gefüllt `{colors.admin-primary}`; Sekundär weiss mit Linie; Danger `{colors.admin-danger}` nur in Bestätigungsdialogen für Löschen/Zurücksetzen/Abbrechen des Versands. Ghost-Variante (transparent, `{colors.admin-muted}`) für „Abbrechen“ im Kopf. Höhe ca. 34 px. |
| **admin-card** | Weiss, Linie, `{rounded.admin-lg}`; optionaler Kopf (`admin-section-title`, Linie unten) und Fuss mit Aktionen rechts. |
| **admin-kpi-card** | Titel (Anlass) klein muted; Wert `{typography.admin-kpi}` + Zusatz („Personen zugesagt · 48 Haushalte“); gestapelter 8-px-Balken Zusage `{colors.admin-ok-bar}` / Absage `{colors.admin-danger}` / offen `{colors.admin-neutral-soft}`; Legende mit Zahlen. Wunschliste-Kachel: ein Balken `{colors.admin-accent}`. |
| **admin-status-chip** | Pille, 12 px, 600, immer mit Text (nie nur Farbe). Varianten ok / no / wait / info / neutral gemäss Token. Feste Wörter siehe EXPERIENCE.md. |
| **admin-role-badge** | 22×22-Quadrat mit Kürzel A / H / F / W (Admin: „AD“ `[ASSUMPTION]`); aktiv `{colors.admin-accent-soft}`/`{colors.admin-primary}`, inaktiv grau. `title`/`aria-label` mit vollem Rollennamen. |
| **admin-filter-tabs** | Tab-Leiste über Tabellen, aktiver Tab mit 2-px-Unterstrich `{colors.admin-accent}` und 600; Zähler als Pille rechts im Tab. Horizontal scrollbar bei Platzmangel. |
| **admin-table** | Bootstrap/Tabler `table` mit Versalien-Kopf, Zeilenlinien, Zeilenhöhe ca. 44 px; sortierbare Spalten mit ▲/▼; erste Spalte (Name) fett; leere Werte als „–“ in hellem Grau; Aktionsspalte „⋯“ (Dropdown) rechts. Fehlerzeilen `{colors.admin-row-error}`. Container `overflow-x: auto`. |
| **admin-stepper** | Drei gleich breite Segmente mit Linie; erledigt „✓“ in `{colors.admin-ok}`, aktuell `{colors.admin-accent-soft}` + Rahmen `{colors.admin-accent}`, offen muted. |
| **admin-dropzone** | Gestrichelte Fläche, zentrierter Text + Button „Datei wählen“; aktiver Drag-Zustand mit `{colors.admin-accent}`-Rahmen. |
| **admin-summary-tiles** | Kleine umrandete Kacheln mit grosser Zahl (`admin-kpi`, 22 px) und Beschriftung; Zahlfarbe semantisch (übernommen = ok, Fehler = danger). |
| **admin-mail-preview** | Gerahmte Fläche auf `{colors.guest-paper}` mit Kopfzeile „Von · Betreff“ muted, darunter der Mailtext; Sprach-Pillen darüber mit Empfängerzahl („FR (9)“). |
| **admin-progress** | 12-px-Balken `{colors.admin-accent}` auf `{colors.admin-neutral-soft}`; darüber „26 von 70 gesendet“ (fett) und „nächste Etappe in 0:42“ (muted); Kopf-Chip „Etappe 3 von 7“ (info). |
| **admin-batch-cell** | 34×26-Kacheln pro Etappe mit Nummer: erledigt grün-soft, laufend Primär gefüllt, ausstehend grau, abgebrochen grau mit Durchstreichung `[ASSUMPTION]`. |
| **admin-error-list** | Kompakte Tabelle unter dem Fortschritt, Titel „Fehlgeschlagen (n)“; Name, E-Mail + Grund (muted), Aktionen rechts. |
| **admin-side-panel** | Rechtes Panel `{spacing.admin-side-panel}` neben der Liste (≥ 1280 px), darunter als Bootstrap-Offcanvas rechts in voller Breite; Kopf mit Titel + ✕, Fuss mit „Abbrechen“ / Primär „Speichern“. |
| **admin-icon-tile** / **admin-icon-picker** | Icon-Kachel 38 px, `{rounded.admin-lg}`, Akzent-Soft; im Picker weiss mit Linie, gewählt mit Akzentrahmen. Icons: feste Inline-SVG-Auswahl aus V1 (24er-ViewBox, Strich 1.5–1.8, runde Enden). |
| **admin-translation-row** | Raster Sprachkürzel (44 px) · Eingabefeld · Chip „auto“ (info) bzw. „bearbeitet“ (ok). |
| **admin-choice-pills** | Pillen-Gruppe (Kategorie, Vorschausprache, Rollen der Rundmail), gewählt mit Akzentrahmen und Soft-Fläche. |
| **admin-todo-list** | Liste in einer Karte: links Zahl-Chip + Satz, rechts Sekundär-Button mit Direktaktion. |
| **admin-activity-list** | Liste: Zeit (muted, 12 px) links, Ereignis rechts. |
| **admin-empty-state** | Zentriert in der Karte: Tabler-Icon (muted), ein Satz, ein Primär-Button. |
| **admin-alert** | Tabler `alert` (success / danger / warning / info) für Ergebnis- und Fehlermeldungen nach Aktionen; schliessbar. |
| **admin-confirm-modal** | Bootstrap-Modal, Titel als Frage, Folgen im Text, Danger- bzw. Primär-Button rechts, „Abbrechen“ links davon. |

### Gästebereich

| Komponente | Visuelle Spezifikation |
|---|---|
| **guest-navbar** | Fix oben; Marke „Jana & Claudio“ (Zilla Slab 700, Versalien) links; Links in `{typography.guest-nav}` Versalien; über dem Hero transparent mit weisser Schrift, nach Scroll weiss mit `{colors.guest-heading}`; Hover-Unterstrich `{colors.guest-accent}` wächst aus der Mitte. Unter 1200 px weisser Balken mit Hamburger. Rechts Sprachumschalter und „Abmelden“. |
| **guest-hero** | Vollbild-Foto(s) mit Scrim; zentriert Script-Gruss, h1 „Jana & Claudio“ (das „&“ in Pinyon Script), Datum. Auf der öffentlichen Homepage **ohne Ort** (FR-1). `[ASSUMPTION: Ein ruhendes Bild statt 3er-Slider – „eher modern“ und schneller auf dem Handy (NFR-12).]` |
| **guest-countdown-band** | Band im Akzentverlauf, vier Felder (Tage/Stunden/Minuten/Sekunden), Ziffern `{typography.guest-countdown}` tabellarisch, Labels in Versalien; mobil 2×2. |
| **guest-portrait** | Zwei Porträts (Braut · Script-„&“ · Bräutigam), 1-px-Akzentring, weicher Schatten, max. 360 px, Rolle in Versalien, Name h3, kurzer Text. |
| **guest-section-title** | Script-Eyebrow `{typography.guest-script}` in `{colors.guest-accent}` + h2 + 64×2-px-Strich `{colors.guest-accent}` (nur auf weissen Sektionen). |
| **guest-info-card** | Weiss, `{rounded.guest-md}`, weicher Schatten, Passepartout-Innenlinie. Inhalt: Datum (Versalien, Primär), Ort (h3), Adresse (kursiv, muted), Programm-Liste (Zeit in Zilla Slab + Primär, gestrichelte Trenner), Hinweis, Aktionen „Karte öffnen“ (ghost) + „Jetzt antworten“ (primary). |
| **guest-button-primary / -ghost** | Pillen, Versalien `{typography.guest-button}`, min. `{spacing.guest-tap-min}` hoch; Primär gefüllt `{colors.guest-primary}`, Hover `{colors.guest-heading}`; Ghost mit Primär-Umriss, Hover gefüllt. |
| **guest-rsvp-card** | Karte `{rounded.guest-lg}` mit 4-px-Statusbalken am Anfang der Zeile pro Anlass (grau/grün/rot); Kopf „Rückmeldung“ + Anmeldeschluss + Status-Pille pro Anlass („Noch keine Antwort“ / „Zugesagt“ / „Abgesagt“). Darin `guest-choice-pill`s, Personenzahl-Select, Bemerkung, Senden-Button. Gesperrter Zustand: Felder als Text, Hinweis `guest-alert`. |
| **guest-choice-pill** | Radio als Pille („Ja, gerne“ / „Leider nicht“), min. 44 px; gewählt gefüllt `{colors.guest-primary}`, sonst Papier. |
| **guest-form-field** | Label in Versalien `{typography.guest-label}` muted, Feld mit 2-px-Rahmen `{colors.guest-line}`, `{rounded.guest-sm}`, Fokus mit Primärrahmen; Fehlertext darunter in `{colors.guest-no}`. Schriftgrösse im Feld ≥ 16 px (kein iOS-Zoom). |
| **guest-wish-card** | Zentriert: Icon-Kreis 54 px (Papier, Icon in Primär), Titel (Zilla Slab), Text, „noch n verfügbar“ (muted). Ausgewählt: Primärrahmen + Häkchen; eigene Reservation: grüner Rahmen + Badge „✓ Von euch reserviert“. Kein Preis `[ASSUMPTION]`. |
| **guest-selection-bar** | Am unteren Bildschirmrand haftende Leiste (dunkel `{colors.guest-heading}`): „2 Geschenke ausgewählt“ + Primär-Button „Verbindlich reservieren“. |
| **guest-gallery-tile** | Quadratische Kacheln (1:1, `object-fit: cover`), `{rounded.guest-sm}`, weicher Schatten, `loading="lazy"`, Hover/Fokus Zoom 1.05. `[ASSUMPTION: Erste Kachel ab md doppelt gross (2×2) als Blickfang; unscharfer Farbplatzhalter bis zum Laden.]` |
| **guest-lightbox** | **PhotoSwipe v5** (MIT): Hintergrund `{colors.guest-lightbox-bg}`, Standard-UI-Icons (Schliessen, Pfeile, Zähler „2 / 12“), Zoom-Animation aus der Kachel. Keine eigene Lightbox mehr. |
| **guest-lang-switch** | Pillen-Gruppe DE · FR · IT · EN, aktive gefüllt Primär, `aria-pressed`. |
| **guest-login-card** | Papier-Karte mit Doppelrahmen (Innenlinie + Outline) auf abgedunkeltem Hero-Foto; Sprachumschalter oben, „Willkommen“ (Versalien, gesperrt), Namen in Script, Datum, Felder, Primär-Button, Links „Passwort vergessen?“. Gleiche Karte für Passwort setzen, Passwort vergessen, Link ungültig und Vorschau-Login. |
| **guest-alert** | Papierfläche mit gestricheltem Akzentrahmen für Hinweise (Anmeldeschluss vorbei, Reservation nicht rücknehmbar, gesperrt). Erfolg mit grünem, Fehler mit rotem Anfangsbalken. |
| **guest-facts-list** | `dl` mit Labels in Versalien/Primär und Werten in Fliesstext (Ferien: Zeitraum, Unterkunft, Anreise). |
| **guest-footer** | Dunkel `{colors.guest-footer}`; Namen · Datum, Links Datenschutz · Impressum (FR-52) in `{colors.guest-footer-link}`, klein. Kein uiCookies-Credit (eigene Umsetzung). |
| **guest-error-page** | Login-Karten-Layout mit Titel (z. B. „Link nicht mehr gültig“), einem Satz, Button „Zur Homepage“. Gilt auch für 403 und 404. |

## Do's and Don'ts

| Do | Don't |
|---|---|
| Gästewerte ausschliesslich über `guest-*`-Tokens / CSS-Variablen setzen | Hex-Werte oder Schriftnamen in Thymeleaf-Templates schreiben |
| Admin-Tokens bei Designrunden der Braut unangetastet lassen | Gästeschriften, Bänder oder Schatten in den Admin übernehmen |
| `{colors.admin-accent}` / `{colors.guest-accent}` nur dekorativ (Linien, Balken, Script ≥ 30 px) | Rose-Gold #c48a5a für Fliesstext, kleine Labels oder als Fläche unter weisser Schrift |
| Status immer als Text + Farbe (Chip, Pille, Balken mit Legende) | Status nur über Farbe oder Icon vermitteln |
| Schriften, Icons, PhotoSwipe selbst ausliefern (NFR-17) | Google Fonts, CDN-Skripte oder Tabler-Demo-Assets von Drittservern laden |
| Admin-Tabellen auf dem Handy horizontal scrollen lassen | Tabellen auf dem Handy in Karten umbauen |
| Script-Schrift nur für Eyebrows und das „&“ | Informationen (Datum, Ort, Fristen) in Script setzen |
| Platzhalter unverändert lassen | Den Platzhalter an das Gästedesign angleichen oder umgekehrt |
| Ortsangaben nur in rollengeschützten Bereichen | Ort im Hero, im og:image oder im Titel der öffentlichen Homepage |
| Fotos für die Anzeige verkleinert ausliefern (Kachel + Vollbild) | Originale bis 20 MB in die Galerie laden |
| Jede Designänderung der Braut gegen AA-Kontrast prüfen | Neue Farbkombinationen ohne Kontrastprüfung übernehmen |
