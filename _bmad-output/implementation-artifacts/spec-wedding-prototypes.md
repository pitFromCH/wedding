---
title: 'Hochzeits-Website-Prototypen (Everly + wedding1) mit Gäste-Login, DE/FR/AR und eigenen Fotos'
type: 'feature'
created: '2026-11-07'
status: 'done'
baseline_commit: 'NO_VCS'
route: 'dispatch'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Für die Hochzeit von Peters Tochter gibt es zwei unangepasste englische Demo-Templates. Es fehlen eigene Inhalte und Fotos, Mehrsprachigkeit und eine Gästeführung, die jedem Gast nur die Anlässe zeigt, zu denen er eingeladen ist.

**Approach:** Zwei statische Prototypen, je einer pro Template (`bootstrap/wedding2/everly` = Hauptvariante, `bootstrap/wedding1`), mit dem Look „modern + vintage“ und voll responsiv. Beide nutzen ein gemeinsames, framework-freies JS-Modul (Gästeliste, Zugang, Sprachen) und gemeinsam aufbereitete Fotos aus `/Fotos`.

**Entscheide (Peter, 2026-11-07):**
- Inhalte: Paar **Jana & Claudio**, Hochzeitsdatum **07.08.2027**. **Apéro** im Schloss Hünegg in Hilterfingen, **Hochzeit** in der Trinkhalle Matten („Drinkhalle Matten“). Zeiten, Texte und Wunschliste werden plausibel erfunden. Alles steht in `bootstrap/shared/content.js`.
- **Ferien** = Hochzeitsreise in ein Resort in der Toskana, bei der alle eingeladenen Gäste mitkommen können: Infos zu Ort, Zeitraum, Unterkunft und Anreise sowie Anmeldung zur Teilnahme. Das Resort ist erfunden und klar als Platzhalter erkennbar.
- **Sicherheit:** Der Prototyp ist nur die Website. Die Gästeliste steht lesbar im Client-JS. Eine korrekte Absicherung folgt später als eigene Arbeit.
- **An- und Abmelden** (pro freigegebenem Anlass, inkl. Ferien) und **Reservieren von Wunschlisten-Geschenken** sind als echte Abläufe implementiert, nicht nur als Demo-Meldung.
- **Speicherung:** Antworten und Reservierungen werden im Browser des Gasts gespeichert (`localStorage`, also änderbar und rücknehmbar). Zusätzlich gibt es eine Benachrichtigung an Jana & Claudio per E-Mail. Diese darf gemockt sein: Eine Vorschau zeigt Empfänger, Betreff und Text, und ein optionaler Button „Per Mail senden“ (`mailto:`) geht an eine Platzhalter-Adresse aus `content.js`. Der Versand läuft über eine einzige Funktion `notify()`, damit später ein Server angebunden werden kann.

## Boundaries & Constraints

**Always:**
- Zugang per persönlichem Link (`?g=<code>`) oder per Code-Eingabe auf einem Login-Screen. Der Code wird in `localStorage` gemerkt. Ein „Abmelden“-Link ist vorhanden.
- Pro Gast eine beliebige Kombination der Bereiche `apero`, `hochzeit`, `ferien`, `wunschliste`. Nicht freigegebene Bereiche und ihre Menülinks sind entfernt (nicht nur unsichtbar).
- Sprachen DE (Standard), FR und AR. Bei AR gilt `dir="rtl"` mit gespiegeltem Layout. Die Sprachwahl bleibt erhalten und alle sichtbaren Texte kommen aus Wörterbüchern.
- Fotos werden verkleinert (max. 1920 px, JPEG q≈80, EXIF-Rotation korrigiert) nach `bootstrap/shared/img/` kopiert. Die Originale in `/Fotos` bleiben unverändert.
- Lauffähig per Doppelklick (`file://`) und über einen lokalen Static Server. Keine Build-Pipeline.
- Template-Credits im Footer bleiben erhalten (uiCookies-Lizenz).

**Never:** Kein Backend, keine Datenbank, kein Deployment oder Domain-Setup. Kein jQuery und kein zusätzliches Framework. Keine Änderung an `/Fotos`.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Link-Login | `index.html?g=ABC123` (Gast: apero+hochzeit) | Seite mit Begrüssung „Liebe/r …“, nur Apéro + Hochzeit + gemeinsame Bereiche; Code gespeichert, Query aus URL entfernt | N/A |
| Code-Login | Code im Login-Feld (Gross/Klein egal, Leerzeichen getrimmt) | wie oben | N/A |
| Falscher Code | unbekannter Code | Login bleibt, Meldung in aktueller Sprache | kein Inhalt sichtbar |
| Kein Code | direkter Aufruf | nur Login-Screen (Hero-Bild, Namen, Sprachwahl) | N/A |
| Sprache AR | Klick „ع“ | Texte arabisch, RTL, Menü/Grid gespiegelt, Countdown-Ziffern lesbar | fehlender Key → DE-Fallback |
| Alle vier Bereiche | Gast mit allen Flags | alle Bereiche + Menülinks, Scrollspy korrekt | N/A |
| Anmelden | Gast sagt Apéro zu (2 Pers.), Hochzeit ab | Status pro Anlass gespeichert und nach Reload sichtbar; Mail-Vorschau ans Paar | Pflichtfelder validiert, Meldung in aktueller Sprache |
| Antwort ändern | bestehende Antwort, Gast ändert Zusage | neuer Status überschreibt alten; erneute Mail-Vorschau | N/A |
| Geschenk reservieren | Gast reserviert „Kaffeemaschine“ | Eintrag „von dir reserviert“, Button „Freigeben“; Mail-Vorschau | Anlass nicht freigegeben → kein Formular |
| Speicher blockiert | `localStorage` wirft Fehler (privater Modus) | Abläufe laufen für die Sitzung weiter, Hinweis „wird nicht gespeichert“ | try/catch, kein Absturz |

</frozen-after-approval>

## Code Map

- `bootstrap/wedding2/everly/index.html` -- echte ids: `#home` L53 (Countdown `#countdown[data-date]` L61 → Datum aus content.js), `#story` L79, `#details` L141 (→ **hochzeit**), `#gallery` L209, `#party` L231 (→ Trauzeugen/Familie, alle), `#rsvp` L282 (→ An-/Abmeldung pro Anlass), `#registry` L374 (→ **wunschliste**), `#travel` L407 (bleibt „Anreise“ für alle). **Neu:** `#apero` vor `#details`, `#ferien` nach `#travel` (Layout wie Travel-Karten). Header-Nav `ul#navMenu` (ohne Registry-Link) und Footer-Nav L462–469 brauchen beide `data-access`.
- `bootstrap/wedding2/everly/js/main.js` -- Sticky Header, Mobile-Nav, Countdown (+ `#chipDays`), Scrollspy aus Nav-Links, `.reveal`, RSVP-Handler (ersetzen durch responses.js). Englische Strings L30, L144 → i18n. Boot in eine Funktion `init()` legen, die über `Wedding.onReady()` startet.
- `bootstrap/wedding2/everly/css/style.css` -- `.hero__bg` L298–300; Mobile-Nav L739–756 (`inset:0 0 0 auto`, `translateX(105%)`) und Timeline (`left`/`margin-left`) → `[dir=rtl]`-Overrides.
- `bootstrap/wedding1/index.html` -- Sections über `[data-section]`, Nav `<a href="#" data-nav-section>`: Slider L42 (Inline-BGs L52–54), Countdown L58/63 (leer, ohne Styles), groom-bride L69, when-where L101 (→ **hochzeit**), Galerie L122–224, RSVP L226 (ohne Handler, Checkboxen), Registry L265 (**ohne** `data-section` und ohne Nav-Link → `data-section="wunschliste"` + Nav ergänzen), Footer L284/L288 Credits. Neu: Apéro- und Ferien-Section. Nutzt `ms-auto`, `offset-md-3`.
- `bootstrap/wedding1/js/custom.js` -- Init auf `DOMContentLoaded` L242 → auf `Wedding.onReady()` umstellen; Smooth-Scroll L77–103, Scrollspy L109 (`offsetTop` → Sections entfernen, nicht verstecken), Lightbox über `a.image-popup` (Liste erst nach dem Filter sammeln), `.probootstrap-animate`-Observer. Countdown neu.
- `bootstrap/wedding1/css/wedding-modern.css` -- eigene Overrides (vintage-modern, RTL). `style.min.css` und `vendor/*` nicht anfassen.
- `*/css/vendor/bootstrap.min.css` -- LTR-Build. Für AR `bootstrap.rtl.min.css` (5.3.8) lokal danebenlegen und per JS das `<link>` tauschen.
- `Fotos/` -- 47 Fotos, 5–12 MB. Nur lesen. Pillow 13 unter Python 3.15 per `uv` geprüft.

## Tasks & Acceptance

**Execution:**
- [x] `tools/prepare_photos.py` -- Kontaktbogen erzeugen, Fotos ansehen, dann **explizites Mapping** im Skript (`quelle → zielname, Seitenverhältnis, Fokuspunkt x/y`) für feste Zielnamen: `hero-1..3` (16:9, 1920 px), `couple`, `jana`, `claudio` (1:1, 800 px), `story-1..4` (9:7), `gallery-01..12` (gemischt), `venue-apero`, `venue-hochzeit`, `ferien` (3:2). EXIF-Rotation, JPEG-Qualität stufenweise senken bis < 600 KB -- einmal für beide Templates
- [x] `bootstrap/shared/content.js` -- `window.WeddingContent`: Paar, Datum (ISO), Anlässe `{id, time, place, mapUrl, text:{de,fr,ar}}`, Ferien-Infos, Wunschliste `{id, title:{…}, price, img?}`, Mail-Platzhalter, Gäste `{code, name, greeting:{de,fr,ar}, maxPersons, sections[]}` mit Testcodes für alle Kombinationen -- eine Datenquelle, übersetzbar
- [x] `bootstrap/shared/i18n.js` -- `Wedding.t(key, lang)` mit DE-Fallback, `[data-i18n]`/`[data-i18n-attr]` anwenden, `lang`/`dir` setzen, Bootstrap-RTL-Link tauschen, Arabisch-Webfont (z. B. Amiri/Noto Naskh via Google Fonts), lateinische Ziffern, Datum per `Intl.DateTimeFormat`, Event `wedding:langchange` -- gemeinsam
- [x] `bootstrap/shared/responses.js` -- RSVP-Formular pro freigegebenem Anlass (Zu-/Absage, Personen 1…maxPersons, Bemerkung), Wunschliste reservieren/freigeben; Speicher mit Präfix `wedding:<template>:<code>:` (Template aus `body[data-wedding]`) und try/catch-Fallback; `notify()` → Mail-Vorschau-Dialog (Text DE, `mailto:` gekürzt < 1800 Zeichen); Neu-Rendern bei `wedding:langchange` -- gemeinsame Logik
- [x] `bootstrap/shared/access.js` -- reine Funktionen `normalizeCode`, `findGuest`, `filterAccess(root, sections)`; Auto-Init nur bei `body[data-wedding]`, auf `DOMContentLoaded`: Code aus URL (dann `history.replaceState` in try/catch) / Storage / Formular → Login-Overlay oder Filter, Begrüssung, `html.authed`, dann `Wedding.ready=true` + Event; `Wedding.onReady(fn)` ruft sofort auf, falls schon bereit; Abmelden = Storage löschen + `location.reload()`
- [x] `bootstrap/shared/wedding.css` -- Login-Overlay, Sprachwahl, Mail-Dialog, Porträt-Rahmen (rund/Bogen), `html:not(.authed) main, html:not(.authed) nav {display:none}` gegen Aufblitzen -- gemeinsames UI
- [x] `bootstrap/wedding2/everly/{index.html,css/style.css,js/main.js}` -- klassische Scripts aus `../../shared/` in Reihenfolge content → i18n → responses → access → main.js; Inhalte/Fotos, neue Sections, `data-access`/`data-i18n`, RTL-Overrides, `init()` über `onReady`
- [x] `bootstrap/wedding1/{index.html,css/wedding-modern.css,js/custom.js}` -- dasselbe mit `../shared/`; Registry-Section/Nav ergänzen, Countdown neu, RSVP-Markup an responses.js angleichen
- [x] `bootstrap/shared/test.html` -- ohne `data-wedding`; Fixtures-Gäste; testet `normalizeCode`, `findGuest`, `filterAccess` (DOM-Fixture), `t()`-Fallback, Speicher-Fallback; zeigt pro Test ✓/✗ und Summe „N/N bestanden“

**Acceptance Criteria:**
- Given ein Gast mit Code für apero+hochzeit, when er `?g=<code>` öffnet, then sieht er Begrüssung, nur Apéro, Hochzeit und gemeinsame Bereiche (inkl. Menü und Footer-Nav), und die URL enthält keinen Code mehr.
- Given kein oder ein falscher Code, when die Seite lädt, then ist ausser Login-Screen nichts sichtbar (auch nicht kurz) und ein falscher Code zeigt eine Meldung in der aktuellen Sprache.
- Given ein angemeldeter Gast, when er für einen Anlass zu- oder absagt bzw. ein Geschenk reserviert/freigibt und neu lädt, then ist der Status erhalten und eine Mail-Vorschau wurde angezeigt.
- Given gesperrter Speicher, when der Gast antwortet, then funktioniert der Ablauf in der Sitzung mit Hinweis und ohne JS-Fehler.
- Given Sprache AR, when die Seite angezeigt wird, then ist sie RTL, arabisch beschriftet, Menü/Mobile-Nav gespiegelt und bedienbar; fehlende Keys erscheinen auf Deutsch.
- Given 375 px, 768 px und 1440 px, when beide Templates in allen drei Sprachen angezeigt werden, then gibt es keinen horizontalen Scroll.
- Given beide Templates, when derselbe Code verwendet wird, then sind dieselben Bereiche sichtbar und die Antworten getrennt pro Template gespeichert.
- Given geladene Seite, when Bilder geprüft werden, then ist keines > 600 KB.

## Implementation Notes

- Foto-Mapping steht in `tools/prepare_photos.py` (`--contact DIR` erzeugt Kontaktbögen). Venue- und Ferienbilder sind Platzhalter aus eigenen Fotos (keine echten Bilder von Schloss Hünegg, Trinkhalle oder Resort).
- Seitentexte stehen in `content.js` (`texts`), UI-Strings in `i18n.js`; beide werden zu einem Wörterbuch pro Sprache zusammengeführt.
- Gespeicherter Code (`wedding:code`) und Sprache (`wedding:lang`) gelten für beide Templates; Antworten sind pro Template getrennt.
- Das Menü braucht viel Platz: Everly-Mobilnavigation und wedding1-Collapse greifen bis 1199 px (statt 767 px). Countdown-Chip im Everly-Header ausgeblendet.
- `bootstrap/serve.json` (`cleanUrls: false`) ist nötig, sonst leitet `serve` `index.html?g=…` ohne Query und ohne Slash um (Code geht verloren, relative Pfade brechen).
- `bootstrap.rtl.min.css` 5.3.8 von jsDelivr in beide `css/vendor/` gelegt.

## Spec Change Log

## Review Triage Log

Durchlauf 1 (2026-11-07) – Layer: Blind (B), Edge Case (E), Verification Gap (V).

| # | Befund | Verdikt | Evidenz | Route |
|---|---|---|---|---|
| B1/E4 | Sprachwechsel verwirft ungesendete RSVP-Eingaben | medium | `responses.js` `wedding:langchange` → `renderResponses()` ersetzt `innerHTML` aller Formulare | patch |
| B2 | Countdown zielt für Nur-Hochzeit-Gäste auf Apéro-Zeit 14:00 | low | `WeddingContent.date` fix; Abweichung 4 h, Fix bräuchte neue Logik | reject |
| B3 | `TEST-*`-Codes und erratbare Codes im Live-Bestand | medium | `content.js` erzeugt 15 Testcodes immer; Sicherheit laut Intent später | defer |
| B4 | Reservationen nicht zwischen Gästen geteilt | false | Intent akzeptiert ausdrücklich Speicherung nur im Browser | reject |
| B5 | `rsvpBy` ungenutzt, Datum mehrfach im Text | low | nur Textpflege, kein Fehlverhalten | reject |
| B6/E11 | wedding1 ohne Anreise/Trauzeugen/Timeline | medium | Original-Template hatte diese Sections nie; gesperrte Bereiche sind identisch (AC 7 erfüllt) | defer |
| B6b | wedding1: `story.lead`/`story.4.text` als Fülltext unter Braut/Bräutigam | low | `wedding1/index.html` Couple-Block; direkte Löschung | patch |
| B7/E7/E10 | Everly `#travel` ohne `data-access` (leeres Grid, „Beide Orte“ für Wunschliste-/Ferien-Gäste); Header-Nav ohne `#party` | low | Info-Karten gegatet, Section nicht; Footer verlinkt `#party`, Header nicht | patch |
| B8 | Arabische Pluralformen fix | low | `rsvp.status.yes`/`cd.chip`; Fix bräuchte `Intl.PluralRules`-Logik | reject |
| B9a | Porträts Jana/Claudio mit `alt=""` | low | beide Templates; direkte Ergänzung `data-i18n-attr` | patch |
| B9b | 12 Galeriebilder mit gleichem Alt-Text | low | 12 neue Keys × 3 Sprachen, kein Funktionsfehler | reject |
| B10 | Mail-Dialog ohne Fokusfalle | low | Fix bräuchte Fokus-Logik; Escape/Schliessen funktionieren | reject |
| B11 | Ohne JS leere Seite | low | JS-Abschaltung unwahrscheinlich; `noscript` würde von `wedding.css` selbst versteckt | reject |
| B12/V2/V3 | `test.html` deckt `W.content`, `translate`/`setLang`-RTL, Speicher-Key via `saveRsvp` und RSVP-Gating nicht ab | medium | grep: keine Aufrufe in `test.html`; E2E nur ausserhalb des Repos | patch |
| B13 | Ferien-Anmeldung fragt keine Buchungsdetails | low | Intent verlangt nur „Anmeldung zur Teilnahme“ | reject |
| B14 | Mail nennt Gastsprache nicht; `mail.intro` mit fixen Namen | low | rein kosmetisch | reject |
| V1 | `access.js`-`init` (URL-Bereinigung, Stored-Code-Löschung) ohne Repo-Test | medium | `init` läuft in `test.html` nie; Abdeckung nur durch Scratchpad-E2E; Fix verlangt neue Helper-API | defer |
| V4 | `test.html` nur manuell, kein Exit-Code | medium | kein Runner im Repo; Spec verbietet Pipeline | defer |
| V5/E1/E12 | `?g=%E0` (kaputte Kodierung) → `URIError` in `init`, leere Seite ohne Login | medium | `decodeURIComponent` ohne try/catch vor `buildLogin`; CSS versteckt alles ohne `html.authed` | patch |
| V6 | Leeres `?g=` zeigt Fehlermeldung statt normalem Login | low | `findGuest('')` → null → `buildLogin('login.error')`; direkte Korrektur | patch |
| E2/E13 | Kürzung des Mail-Texts kann Surrogatpaar teilen → `URIError`, keine Mail-Vorschau | low | `buildMailto` `slice` ohne Surrogat-Prüfung; arabische/Emoji-Notizen > 1800 kodiert erreichbar; Einzeiler | patch |
| E3 | Betreff kann `mailto` über 1800 treiben | false | Betreff = Präfix + Anlass + Gastname, max. ~90 Zeichen | reject |
| E5 | gespeicherte Personenzahl > neues `maxPersons` | low | nur bei nachträglicher Gästelisten-Änderung | reject |
| E6 | korrupter RSVP-Status als „Abgesagt“ | low | nur bei manipuliertem Storage | reject |
| E8 | `main.js` TypeError ohne `content.js` | false | `init` läuft nur nach `onReady`, das einen Gast aus `WeddingContent` braucht | reject |
| E9 | `--contact` ohne DIR baut Bilder neu | low | Neuaufbau ist deterministisch, kein Schaden | reject |

## Design Notes

Bereichs-Markup Everly:
```html
<section id="apero" data-access="apero">…</section>
<li data-access="apero"><a href="#apero" data-i18n="nav.apero"></a></li>
```
Bereichs-Markup wedding1:
```html
<section data-section="apero" data-access="apero">…</section>
<li data-access="apero"><a href="#" data-nav-section="apero" data-i18n="nav.apero"></a></li>
```
Elemente ohne `data-access` sehen alle angemeldeten Gäste. Mehrere Bereiche: `data-access="apero hochzeit"` = sichtbar, wenn mindestens einer freigegeben ist (z. B. RSVP-Section). „Face cut-outs“ = runde bzw. Bogen-Rahmen (Vintage) per CSS um von Hand gewählte Porträt-Ausschnitte. Antworten werden pro Template getrennt gespeichert (Präfix enthält Template-Name), da beide unter `file://` denselben Origin teilen können.

## Verification

**Commands:**
- `uv run --with pillow tools/prepare_photos.py` -- expected: Bilder in `bootstrap/shared/img/`, alle < 600 KB
- `npx --yes serve bootstrap -l 5173` -- expected: beide Seiten erreichbar; `shared/test.html` alles grün

**Manual checks (if no CLI):**
- Login mit Testcodes (je eine Bereichskombination) in beiden Templates, DE/FR/AR umschalten, Mobile-Ansicht.
