wedding4 — Prototyp "Fotoautomat & Collage"

ZWECK
  Vierte Variante der Hochzeitswebsite von Jana & Claudio (07.08.2027),
  im Stil einer Etsy-Vorlage nachempfunden (Bildschirmaufnahme
  sample.mp4 diente nur als Stilreferenz; nichts daraus ist eingebunden).
  Alles ist selbst in CSS/SVG gezeichnet, Fotos kommen aus ../shared/img
  (wo die Vorlage schwarz-weiss ist, per CSS-Filter grayscale).

  Ablauf:
  1. Intro (olivgrün): Namen in Schreibschrift, "heiraten", gebürstete
     Stahlplakette mit zwei Schrauben ("Merkt euch den Tag / 07.08.2027"),
     darunter die Ausgabeschale eines Fotoautomaten (Chromrahmen, tiefe
     Edelstahlwanne). Ein Schwarz-Weiss-Fotostreifen (3 Bilder) kommt
     ruckweise aus dem Schlitz und bleibt in der Schale liegen. Klick auf
     die Schale druckt ihn nochmals. Knopf "Einladung öffnen" springt zur
     Collage.
  2. Collage = Navigation: Kuvert mit gemaltem Futter (Waldfoto mit
     SVG-Verzerrungsfilter + Sepia), Schallplatte "Klick zum Hören",
     Fotostreifen, gekerbte Einladungskarte, Blumen (Hortensie, Calla),
     gewellter Salbei-Badge "Details", Polaroid "Galerie", Schwanen-
     Sticker "Unsere Geschichte", Silbertablett mit Kuvert "Um Antwort
     wird gebeten" + Wachssiegel, Briefmarke, Siegelstempel und ein
     Geschenkanhänger "Wunschliste". Die Sticker sind Links zu den
     Abschnitten. Die Collage ist eine feste Komposition (Container-
     Einheiten cqw), skaliert als Ganzes bis 540 px Breite und wird in
     Arabisch nicht gespiegelt (nur die Texte).
  3. Inhalte: Details (Apéro / Hochzeit / Ferien je nach Code, als
     gekerbte Karten + S/W-Foto), Unsere Geschichte, Trauzeugen & Familie,
     Galerie (S/W, farbig beim Hover und in der Lightbox), Wunschliste,
     An-/Abmeldung. Jeder Abschnitt hat "‹ Zurück zur Einladung".
  4. "In Liebe / Jana & Claudio / Datum", Ringe-Linienzeichnung, Countdown
     (Tage : Stunden : Minuten : Sekunden), Fusszeile über S/W-Foto mit
     Monogramm im Bogenrahmen, Kontakt-Mail (mail.to aus content.js).

  Login, Zugangsfilter, Sprachen (DE/FR/AR inkl. RTL), An-/Abmeldung,
  Wunschliste, Galerien und Mail-Vorschau kommen unverändert aus
  ../shared/*.js. Antworten werden getrennt gespeichert
  (body[data-wedding="wedding4"]). Alle sichtbaren Texte kommen aus
  Wörterbüchern: Seitentexte in ../shared/content.js (texts, für diese
  Seite die Keys w4.*), UI-Texte (nav.*, cd.*, rsvp.* …) in ../shared/i18n.js.

START
  - Doppelklick auf index.html (file://), oder
  - npx --yes serve bootstrap -l 5173
    → http://localhost:5173/wedding4/index.html?g=FERIEN

TEST (Server wie oben laufen lassen)
  uv run --with playwright python tools/wedding4_e2e.py [--out DIR]   (Exit-Code 1 bei Fehlern)

CODES (Gross/Klein egal, auch per Link ?g=CODE)
  APERO     Details: Apéro           · Galerie Apéro          · Wunschliste
  HOCHZEIT  Details: Apéro, Hochzeit · Galerien Apéro/Hochzeit · Wunschliste
  FERIEN    Details: Apéro, Hochzeit, Ferien · alle Galerien  · Wunschliste
  Intro, Collage, Geschichte, Trauzeugen, An-/Abmeldung und Countdown
  sehen alle; das Formular zeigt nur die freigeschalteten Anlässe.

MUSIK ("Klick zum Hören")
  Es gibt noch keine Audiodatei. Die Schallplatte ist ein Umschalter
  (Play/Pause, dreht sich beim "Abspielen"). Liegt eine Datei unter
  wedding4/audio/song.mp3, wird sie beim Klick abgespielt (in Schleife).
  Fehlt sie, bleibt es still – ohne JS-Fehler; der Browser meldet nur
  einen 404 für song.mp3 in der Netzwerk-Konsole.

ANIMATIONEN
  Keine Bibliothek: CSS-Keyframes/Transitions + IntersectionObserver.
  - Fotostreifen: Keyframes in drei Rucken aus dem Schlitz (ca. 3 s).
  - Collage: Teile blenden gestaffelt von unten ein, sobald sie ins Bild
    kommen; Inhalte (Fotos, Karten, Galerie) ebenso.
  Alle Wartezustände hängen an html.w4-motion. Das setzt js/main.js nur
  ohne "Bewegung reduzieren" (prefers-reduced-motion) und wenn
  IntersectionObserver vorhanden ist – sonst (oder ohne JS) liegt der
  Streifen schon in der Schale und alles ist sichtbar.
  Bewegungen nur vertikal / Deckkraft / Skalierung – RTL ohne Spiegel-Logik.

SCHRIFTEN (Google Fonts)
  Pinyon Script (Schreibschrift), Cormorant Garamond (Versalien, Zahlen),
  EB Garamond (Fliesstext). Arabisch: Aref Ruqaa für die Schreibschrift,
  sonst Noto Naskh Arabic (lädt i18n.js); keine künstlich fetten Schnitte.

DATEIEN
  index.html          Markup inkl. Inline-SVG (Blumen, Badge, Schwäne,
                      Taube, Ringe, Malfilter)
  css/style.css       Look (Oliv, Stahl, Papier), Collage-Layout, RTL
  js/main.js          Menü, Countdown, Fotostreifen, Einblenden, Musik
  (audio/song.mp3     optional, nicht enthalten)
