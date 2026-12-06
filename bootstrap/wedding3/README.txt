wedding3 — Scrollytelling-Prototyp "Nacht & Kerzenlicht"

ZWECK
  Dritte Variante der Hochzeitswebsite von Jana & Claudio (07.08.2027).
  Erzählt die Geschichte beim Scrollen in nummerierten Vollbild-Kapiteln
  (Hero → Unsere Geschichte → Apéro → Hochzeit → Ferien → Trauzeugen &
  Familie → Wunschliste), gedacht vor allem fürs Handy im Hochformat.
  Fixierte Story mit Bildwechsel, Bild-Reveals, Zähler, Text-Einblendungen.
  Ab ca. 992 px zweispaltig (Text + fixiertes Bild).

  Login, Zugangsfilter, Sprachen (DE/FR/AR inkl. RTL), An-/Abmeldung,
  Wunschliste, Galerien und Mail-Vorschau kommen unverändert aus
  ../shared/*.js. Antworten werden getrennt von den anderen Templates
  gespeichert (body[data-wedding="wedding3"]). Alle sichtbaren Texte
  kommen aus Wörterbüchern: Seitentexte in ../shared/content.js (texts,
  neu für diese Seite die Keys w3.*), UI-Texte (nav.*, cd.*, skip, rsvp.* …)
  in ../shared/i18n.js.

START
  - Doppelklick auf index.html (file://), oder
  - npx --yes serve bootstrap -l 5173
    → http://localhost:5173/wedding3/index.html?g=FERIEN

TEST (Server wie oben laufen lassen)
  uv run --with playwright python tools/wedding3_e2e.py [--out DIR]   (Exit-Code 1 bei Fehlern)

CODES (Gross/Klein egal, auch per Link ?g=CODE)
  APERO     Apéro + Wunschliste                   → 5 Kapitel
  HOCHZEIT  Apéro + Hochzeit + Wunschliste        → 6 Kapitel
  FERIEN    Apéro + Hochzeit + Ferien + Wunschliste → 7 Kapitel
  Kapitelnummern werden nach dem Zugangsfilter lückenlos vergeben.

ANIMATIONEN
  GSAP 3.12.5 + ScrollTrigger 3.12.5, lokal in js/vendor/, Quelle:
    https://cdn.jsdelivr.net/npm/gsap@3.12.5/dist/gsap.min.js
    https://cdn.jsdelivr.net/npm/gsap@3.12.5/dist/ScrollTrigger.min.js
  Lizenz: GSAP "Standard No Charge License" – https://gsap.com/standard-license
  (frei nutzbar, auch kommerziell, ausser in Tools, die mit GSAP konkurrieren).
  Ohne GSAP oder bei "Bewegung reduzieren" (prefers-reduced-motion) bleibt
  die Seite vollständig lesbar: kein Pinning, kein Scrub, Zähler im Endwert.
  Die Story wird nur bei mindestens 560 px Fensterhöhe fixiert (sonst
  untereinander, z. B. Handy quer).
  Animationen nur vertikal / Deckkraft / Skalierung / symmetrisches
  clip-path – dadurch funktioniert Arabisch (RTL) ohne Spiegel-Logik.

DATEIEN
  index.html          Markup der Kapitel
  css/style.css       Look, Layout, RTL über logische Properties
  js/main.js          Kapitel-Nummern, Menü, Countdown, Zähler, Fortschritt, GSAP
  js/vendor/          gsap.min.js, ScrollTrigger.min.js (3.12.5)
