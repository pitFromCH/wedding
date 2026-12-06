---
title: 'Dritter Prototyp wedding3: Scrollytelling-Hochzeitswebsite mit GSAP'
type: 'feature'
created: '2026-11-08'
status: 'done'
baseline_commit: 'NO_VCS'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/spec-wedding-prototypes.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Die beiden bestehenden Prototypen sind klassische One-Pager. Peter möchte eine dritte Variante, die die Geschichte von Jana & Claudio beim Scrollen erzählt, ähnlich wie https://moon-project.webflow.io/: nummerierte Vollbild-Kapitel, fixierte Abschnitte, Bildwechsel, Zähler und Text-Einblendungen, gedacht fürs Handy im Hochformat.

**Approach:** Ein neuer statischer Prototyp `bootstrap/wedding3` (in Code, nicht in Webflow) mit GSAP + ScrollTrigger. Er nutzt die bestehende gemeinsame Logik in `bootstrap/shared/` unverändert: Login, Sichtbarkeit der Bereiche, DE/FR/AR, RSVP, Wunschliste und Galerie. Kapitelfolge: Hero → Unsere Geschichte → Apéro → Hochzeit → Ferien → Trauzeugen & Familie → Wunschliste.

## Boundaries & Constraints

**Always:**
- Login, Codes (APERO/HOCHZEIT/FERIEN), `data-access`-Filter, `?g=`, Abmelden, RSVP pro Anlass (`data-rsvp="<id>"`), Wunschliste (`data-wishlist`), Galerien (`data-gallery`) und Mail-Vorschau laufen über die bestehenden Module `shared/*.js`. `body[data-wedding="wedding3"]` trennt die Antworten von den anderen Templates.
- Kapitelnummern (001, 002 …) werden **nach** dem Zugangsfilter lückenlos vergeben. Ein APERO-Gast sieht keine Lücke.
- Alle sichtbaren Texte kommen aus den Wörterbüchern (neue Keys in `content.js` → `texts.de/fr/ar`). AR mit RTL. Animationen nutzen nur vertikale Bewegung, Deckkraft, Skalierung und symmetrisches `clip-path`, damit RTL ohne Spiegel-Logik funktioniert.
- `prefers-reduced-motion: reduce` heisst: kein Pinning, kein Scrub. Alles ist sofort sichtbar und Zähler zeigen den Endwert.
- Ohne GSAP (Datei fehlt oder Fehler) bleibt die Seite vollständig lesbar und bedienbar (Progressive Enhancement).
- GSAP 3.12.5 (`gsap.min.js`, `ScrollTrigger.min.js`) wird lokal in `wedding3/js/vendor/` abgelegt. Die Seite läuft per `file://` und per Static Server.
- Mobile-first: Ab 375 px Breite gibt es keinen horizontalen Scroll. Ab ca. 992 px ist das Layout zweispaltig (Text + fixiertes Bild).

**Never:** Keine Änderung an `wedding1/`, `wedding2/` und `/Fotos`. Keine Verhaltensänderung in `shared/*.js`. In `shared/` sind nur zusätzliche Text-Keys in `content.js` erlaubt. Kein Bootstrap, kein jQuery, kein Webflow, keine Build-Pipeline, kein WebGL/3D.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| APERO-Gast | Code APERO | Kapitel Hero, Geschichte, Apéro, Trauzeugen, Wunschliste mit Nummern 001–005; Menü ohne Hochzeit/Ferien | N/A |
| FERIEN-Gast | Code FERIEN | alle 7 Kapitel, Nummern 001–007, Fortschrittsanzeige stimmt | N/A |
| Sprachwechsel | DE → AR mitten auf der Seite | Texte arabisch, RTL, ScrollTrigger neu berechnet (`refresh`), Pin-Abstände stimmen | N/A |
| Reduced Motion | OS-Einstellung aktiv | keine Pins/Scrubs, alle Inhalte sichtbar, Zähler im Endwert | N/A |
| GSAP fehlt | `gsap` undefined | statische Seite, alles sichtbar, keine JS-Fehler | Guard `if (!window.gsap)` |
| RSVP im Kapitel | Zusage Apéro, Reload | Status bleibt erhalten; Layout-Verschiebung durch Formularhöhe → `ScrollTrigger.refresh()` | N/A |

</frozen-after-approval>

## Code Map

- `bootstrap/wedding2/everly/index.html` -- Vorlage für die Script-Reihenfolge (content → i18n → responses → access → gallery → main) und das Markup (`data-i18n`, `data-c`, `data-c-list`, `data-fdate`, `data-access`, `data-greeting`, `data-lang-switch`, `data-logout`, `data-rsvp-link`). Inhalte der Kapitel 1:1 von dort übernehmen: Keys `story.*`, `apero.*`, `hochzeit.*`, `ferien.*`, `party.*`, `wish.*`, `travel.apero/hochzeit.*`.
- `bootstrap/wedding2/everly/js/main.js` -- Countdown-Logik (`WeddingContent.date`) und das Muster `W.onReady(init)` wiederverwenden.
- `bootstrap/shared/access.js` -- `W.onReady`, `W.hasAccess`, `filterAccess` (entfernt Elemente aus dem DOM). Login-Overlay kommt von dort.
- `bootstrap/shared/i18n.js` -- `W.translate`, `W.t`, `W.img(name)`, `W.formatDate`, Event `wedding:langchange`. `swapBootstrap` ist ohne `link[data-bs-css]` wirkungslos (gewollt).
- `bootstrap/shared/responses.js` / `gallery.js` -- rendern nach `onReady` in `[data-rsvp]`, `[data-wishlist]`, `[data-gallery]`. Bei `wedding:langchange` wird neu gerendert, dadurch ändern sich Höhen.
- `bootstrap/shared/wedding.css` -- Variablen `--w-*`, Formular- und Wunschlisten-Stile (`wr-*`, `ww-*`, `wl-*`). In wedding3 über Variablen anpassen, nicht kopieren.
- `bootstrap/shared/img/` -- `hero-1..3`, `couple`, `jana`, `claudio`, `story-1..4`, `venue-apero`, `venue-hochzeit`, `ferien`, `gallery-01..12`.

## Tasks & Acceptance

**Execution:**
- [x] `bootstrap/wedding3/js/vendor/{gsap.min.js,ScrollTrigger.min.js}` -- GSAP 3.12.5 von jsDelivr herunterladen -- offline/`file://` lauffähig
- [x] `bootstrap/shared/content.js` -- neue Keys `w3.*` (de/fr/ar) ergänzen: Scroll-Hinweis, Kapitel-Label, Zähler-Beschriftungen (Tage bis zum Fest, Nächte Toskana, Programmpunkte), Menü öffnen/schliessen, Fortschritt -- nur ergänzen, nichts ändern
- [x] `bootstrap/wedding3/index.html` -- Kapitel als `<section class="ch" data-chapter>` mit `data-access` wie bei Everly; fixer Header (Monogramm, Kapitelzähler „003 / 007“, Fortschrittsbalken, Sprachwahl, Menü-Button); Overlay-Menü mit Kapitel-Links und Abmelden; Hero mit Begrüssung, Countdown, Scroll-Hinweis; Story als fixierter Bereich mit 4 Bild/Text-Schritten; Event-Kapitel mit Bild-Reveal, Zählern, Programm, Anreise-Text, RSVP und Galerie; Footer
- [x] `bootstrap/wedding3/css/style.css` -- Look „Nacht & Kerzenlicht“ (dunkles Blau/Tinte, warmes Gold, Cormorant + Jost), logische Properties für RTL, heller Karten-Hintergrund für Formulare und Wunschliste, `@media (prefers-reduced-motion)`, Layout ab 375 px
- [x] `bootstrap/wedding3/js/main.js` -- nach `W.onReady`: Kapitel nummerieren, Menü aufbauen, Countdown starten, dann (falls `gsap` vorhanden und keine reduzierte Bewegung) über `gsap.matchMedia` einrichten: Hero-Parallax, Story-Pin mit Crossfade, Bild-Reveals per `clip-path`, Zähler, Text-Reveals; Fortschritt/aktives Kapitel; `ScrollTrigger.refresh()` bei `wedding:langchange`, nach RSVP-Absenden und bei Bild-`load`
- [x] `bootstrap/wedding3/README.txt` -- Zweck, Start, Codes, GSAP-Version/Lizenz

**Acceptance Criteria:**
- Given ein beliebiger Code, when die Seite gescrollt wird, then sind Kapitelnummern, Menü und Fortschrittsanzeige lückenlos und passen zum sichtbaren Kapitel.
- Given 375 px, 768 px und 1440 px in DE/FR/AR, when ganz durchgescrollt wird, then gibt es keinen horizontalen Scroll und keinen überlappenden Text.
- Given wedding3 und Everly mit demselben Code, when in beiden geantwortet wird, then sind die Antworten getrennt gespeichert und die sichtbaren Bereiche sind gleich.
- Given die Seite geladen, when die Konsole geprüft wird, then gibt es keine JS-Fehler. Die Dateien in `wedding1/` und `wedding2/` sind unverändert.

## Review Triage Log

Durchlauf 1 (2026-11-08) – Layer: Blind (B), Edge Case (E), Verification Gap (V).

| # | Befund | Verdikt | Evidenz | Route |
|---|---|---|---|---|
| V1 | E2E-Prüfung (Nummerierung, Reduced Motion, ohne GSAP) nur als Skript im Scratchpad, nicht im Repo | medium | `w3test.py` liegt ausserhalb des Repos; kein Test führt `main.js` aus | patch |
| V2 | Zähler fallen bei kaputten Daten still auf 0 | low | aktuelle Daten gültig (7 Nächte, 4 Programmpunkte); Fix = zusätzliche Guards | reject |
| E1/B6/V3 | Menü-Overlay nicht modal: `html.w3-menu-open` ohne CSS (Seite scrollt dahinter), Tab läuft in verdeckte Seite | low | grep `w3-menu-open` nur in `main.js`; Fix: CSS-Regel + `inert` auf main/footer | patch |
| B6b | Fokus bleibt nach Menü-Klick auf verstecktem Link | low | selten bemerkt; Fix bräuchte Fokus-Logik zum Ziel | reject |
| E2/E3/B7 | `autoAlpha` setzt `visibility:hidden` → Tab überspringt Kartenlinks in `.rv`, Screenreader/Suche erreichen Story-Schritte 2–4 nicht | medium | `main.js` `textReveals`/`storyMotion` nutzen `autoAlpha`; Steps enthalten keine Bedienelemente | patch |
| B7b | Zähler zeigen „000“ vor der Animation | low | kosmetisch, Endwert nach Sichtbarkeit | reject |
| B8 | Fortschrittsbalken: `aria-valuenow` ändert sich bei jedem Scroll-Frame | low | rein dekorativ; Fix = `aria-hidden="true"` (direkte Korrektur) | patch |
| B2 | README: „alle Texte in content.js“ falsch | low | UI-Keys stehen in `shared/i18n.js`; Textkorrektur | patch |
| B9 | README: „ohne GSAP voll lesbar“ zu weit (ohne JS leer) | false | README spricht von fehlendem GSAP, das stimmt; JS-aus ist bekannt (B11 im Vorgänger-Spec) | reject |
| B1 | `w3.menu.open/close`, `w3.count.days` duplizieren `nav.menuOpen/Close`, `cd.chip` | low | identische Texte in allen 3 Sprachen; Fix = vorhandene Keys nutzen, Duplikate löschen | patch |
| B3 | „Tage bis zum Fest“ 4×, im Ferien-Kapitel irreführend | low | Ferien-Stat zählt bis zur Hochzeit, nicht bis `ferien.from`; Fix = Stat dort entfernen | patch |
| B4 | Arabische/deutsche Pluralformen der Zähler | low | wie B8 im Vorgänger-Spec; braucht `Intl.PluralRules`-Logik | reject |
| B5/E6 | Kein Zustand nach dem Hochzeitstag, Intervall läuft weiter | low | Datum 2027; Fix bräuchte neue Zweige/Texte | reject |
| B10 | Ferien-Datumsbereich in AR ohne Bidi-Isolation | low | gleiches Markup wie Everly, dort unauffällig | reject |
| B11 | FR-Scroll-Hinweis ohne „entdecken“ | low | Textkorrektur | patch |
| B12 | Menü „Trauzeugen“ statt „Trauzeugen & Familie“ | low | identisch mit Everly-Navigation | reject |
| B13 | Bilder ohne width/height, kein `fetchpriority` | low | Refresh-Hooks fangen Layoutverschiebung ab | reject |
| B14 | README ohne GSAP-Quelle/Prüfsumme, Browser-Annahmen | low | Quelle-URL ist Einzeiler | patch |
| E4 | Laden mit Hash landet im Pin-Bereich | low | wie Everly (Inhalt vor Login versteckt); seltener Fall | reject |
| E5 | Tage-Zähler über Mitternacht veraltet | low | Seite tagelang offen unwahrscheinlich | reject |
| E7 | `WeddingContent` undefined → TypeError in `initCountdown` | false | ohne content.js gibt es keinen Gast, `onReady` feuert nie | reject |
| E8 | Ungenutzte `wide`-Bedingung: beim Überschreiten von 992 px startet Hero-Intro neu, Zähler springen auf 0 | low | `mm.add({motion, wide})` re-runt bei jedem Wechsel; Fix = `wide` löschen | patch |
| E9 | Gepinnte Story auf niedrigem Viewport (Handy quer, lange AR/FR-Texte): Text überläuft Bühne | medium | `.w3-motion .story-step` Zeile `auto` + `height:100svh`; Implementer meldete schrumpfendes Foto bei AR | patch |

## Design Notes

Story-Pin (nur bei Bewegung erlaubt): ein Container mit 4 übereinanderliegenden Bildern und 4 Textblöcken. Eine Timeline mit `scrollTrigger: { trigger, pin: true, scrub: true, end: '+=300%' }` blendet Bild/Text n aus und n+1 ein. Ohne GSAP oder bei reduzierter Bewegung werden die 4 Schritte per CSS untereinander gestapelt (Klasse `html.w3-motion` nur setzen, wenn Animationen aktiv sind).

Zähler: `<b data-count="42" data-count-pad="3">` zählt von 0 hoch, sobald das Element sichtbar wird. Endwert immer aus `content.js` ableiten (Tage bis `date`, Nächte aus `ferien.from/to`, Anzahl `program`-Einträge), nichts hart codieren.

## Verification

**Commands:**
- `npx --yes serve bootstrap -l 5173` -- expected: `http://localhost:5173/wedding3/index.html?g=FERIEN` lädt ohne Konsolenfehler
- Playwright-Skript im Scratchpad: pro Code × Sprache × Breite (375/1440) Kapitelnummern prüfen, `scrollWidth <= innerWidth`, Konsole fehlerfrei, Reduced Motion emuliert, RSVP absenden + Reload

**Manual checks (if no CLI):**
- Durchscrollen auf Handy-Breite: Wirkung der Animationen beurteilen (Screenshots an mehreren Scroll-Positionen).
