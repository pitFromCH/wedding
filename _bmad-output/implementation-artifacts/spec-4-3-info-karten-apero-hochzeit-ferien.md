---
title: 'Story 4.3: Info-Karten zu Apéro, Hochzeit und Ferien'
type: 'feature'
created: '2026-12-24'
status: 'done'
baseline_commit: 'f7671633a2183ba6d7abf6f3f319194760782cb0'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-4-context.md'
  - '{project-root}/_bmad-output/implementation-artifacts/spec-4-3-texte.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Die Sektionen Apéro, Hochzeit und Ferien zeigen nur „Hier findet ihr bald mehr.“ Gäste wissen nicht, wann sie wo sein müssen.

**Approach:** Jede Sektion bekommt Eyebrow, Titel, kurzen Text, Foto und Info-Karte: bei Apéro und Hochzeit mit Datum, Ort, Adresse, Programm, Hinweis und „Karte öffnen“, bei Ferien mit einer Faktenliste. Texte in vier Sprachen gemäss `spec-4-3-texte.md`.

**Entscheide (Peter, 2026-12-24):**
- Zeiten, Programm, Kleidung und Shuttle aus V1 sind nicht bestätigt: Sie erscheinen, und auf den Karten Apéro und Hochzeit steht „Vorläufiges Programm – Änderungen möglich“.
- Ferien: Zeitraum und Anreise aus V1; Unterkunft „Noch nicht gebucht – wir melden uns, sobald wir mehr wissen.“ Kein Name, kein Preis.

## Boundaries & Constraints

**Always:**
- Inhalte einer Sektion liefert der Server nur mit der passenden Rolle, zusätzlich mit `@PreAuthorize` am Service. Ohne Rolle steht nichts davon im HTML, auch kein Ort, Foto oder Kartenlink.
- Datum von Apéro und Hochzeit ist der Tag aus `HochzeitsZiel`, im Format der Sprache; Uhrzeiten 24 h.
- Karte nur als Link zu Google Maps (wie V1) in neuem Tab, ohne Weitergabe der Herkunftsseite. Nichts von Dritten wird geladen, CSP unverändert.
- Fotos aus Prototyp V1. Dateinamen und Metadaten ohne Ort, leichtes Sepia aus `theme-guest.css`.
- Navigationspunkte und Anker bleiben gleich.

**Never:**
- Kein „Jetzt antworten“ (Epic 5), keine Galerie (Epic 7), keine Pflege im Admin, keine Migration. „Wünsche“ bleibt, wie es ist.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Apéro-Gast | APERO | Karte Apéro mit Hinweis „vorläufig“; keine Angaben zu Trinkhalle oder Ferien im HTML | – |
| Ferien-Gast | FERIEN | Faktenliste mit „Noch nicht gebucht“, kein Kartenlink | – |
| Admin | alle Bereiche | alle drei Karten | – |
| Nur WUNSCHLISTE oder ohne Rolle | Login | keine Karte, kein Ort im HTML | – |
| Karte öffnen | Klick | neuer Tab, Startseite bleibt offen | – |
| Handy 390 px | längster Text (FR) | einspaltig, Foto über der Karte, kein seitliches Scrollen | – |
| Ab 992 px | drei Sektionen | Foto und Karte nebeneinander, Hochzeit gespiegelt | – |

</frozen-after-approval>

## Code Map

- `inhalte/service/GastSeite.java` -- Muster `@PreAuthorize("@berechtigung.darf(#bereich)")` in `anker`; hier oder daneben die Inhalte als DTO.
- `inhalte/web/StartController.java` -- `start` baut das Modell; `ziel.tag()` und `sprache.datumsformat()` vorhanden.
- `templates/start.html:92-99` -- gemeinsame Gerüst-Sektion aller Bereiche; `gast.bereich-folgt` braucht danach nur noch „Wünsche“.
- `messages*.properties` -- `gast.bereich.<pfad>` bleibt Navigationstext, der Sektionstitel wird eigen. `BundleTest` erkennt zusammengesetzte Schlüssel nicht: fehlende Texte müssen die ITs über `??` finden.
- `static/css/guest.css` -- `.gast-eyebrow` (Gold, nur dekorativ), `.gast-titel`, `.gast-bereich`, `.gast-knopf`; `theme-guest.css` -- `--guest-portrait-filter` als Muster für Sepia.
- `static/js/gast-navigation.js` -- Markierung; nicht ändern, höhere Sektionen verbessern sie.
- `bootstrap/shared/img/venue-apero.jpg`, `venue-hochzeit.jpg`, `ferien.jpg` -- 3:2, 200–276 KB.
- Tests: `inhalte/GastSeitenIT` (erwartet Titel „Apéro“ und „Hier findet ihr bald mehr.“), `inhalte/StartseiteBrowserIT` (Markierung mit kurzen Sektionen), `common/RollenmatrixIT`, `common/SeitenIT` (Ortsliste).

## Tasks & Acceptance

**Execution:**
- [x] `inhalte/service`, `StartController` -- Inhalte je Anlass mit Rollenprüfung.
- [x] `start.html`, `messages*.properties` -- Sektionen mit Karte bzw. Faktenliste; Programm als Liste mit `<time>`, Fakten als `<dl>`.
- [x] `static/img` -- drei Fotos, höchstens 1200 × 800 und 130 KB, ohne EXIF, `loading="lazy"`, Masse, Alt-Text.
- [x] `theme-guest.css`, `guest.css` -- Karte im heutigen Look (Papier, feine Innenlinie), Zickzack ab 992 px.
- [x] ITs und Browser-ITs -- Matrix, alle Texte in vier Sprachen, bestehende Erwartungen anpassen.
- [x] `DESIGN.md`, `deferred-work.md` -- `guest-section-title` und `guest-info-card` nachführen; Eintrag: unbestätigte Angaben vor dem ersten echten Einladungsversand bestätigen lassen und den Hinweis entfernen.

**Acceptance Criteria:**
- Given ein Gast, when er die Sprache wechselt, then erscheinen Titel, Programm und Hinweise in dieser Sprache und das Datum in deren Format.
- Given jede Kombination aus Rolle und Anlass, when die Startseite gerendert wird, then steht der Ort eines Anlasses nur mit dessen Rolle im HTML.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests, ArchUnit, JaCoCo ≥ 80 % und das Gewichtsbudget grün.

## Implementation Notes

- Karten-URLs und Adressen stehen in den Bundles, weil `TemplateRegelnTest` Hosts in Templates und Java verbietet.
- Der Eyebrow der Sektionen nutzt die Primärfarbe; Gold ist nur dekorativ (Kontrast).
- Französisch mit geschützten Leerzeichen vor Doppelpunkten.

## Spec Change Log

## Review Triage Log

| Prüfer | Fund | Urteil | Weg | Beleg |
|---|---|---|---|---|
| Blind | Prüfung der FR/IT/EN-Texte nicht vermerkt | low | patch | Das Epic verlangt sie vor dem Go-live; `deferred-work.md` nannte nur die unbestätigten Angaben. |
| Blind | Vermerk nennt für Zeiten nur `GastSeite` | low | patch | 02:00 und 02:15 stehen als Text in den vier Bundles. |
| Blind | Ferien ohne Hinweis „vorläufig“ | low | reject | Peter hat Zeitraum und Anreise aus V1 so entschieden, der Hinweis gilt für Apéro und Hochzeit. Peter gemeldet; der Bundle-Kommentar wird ergänzt. |
| Blind | Ferien-Zeitraum fest in vier Bundles | low | reject | Der Zeitraum hängt nicht vom Hochzeitstag ab, sondern von der Buchung; der Hochzeitstag steht fest. |
| Randfall | Ferien-Zeitraum folgt `hochzeit.ziel` nicht | low | reject | Gleiche Ursache wie oben. |
| Blind | Adresse der Trinkhalle ohne Strasse | medium | patch | V1 nennt nur „Matten bei Interlaken“, eine bestätigte Strasse fehlt. Als offener Punkt vermerkt und Peter gemeldet. |
| Blind | Weg vom Apéro zur Hochzeit, Parkplätze fehlen | low | reject | Die Karten sind bewusst knapp (FR-14); V1 hat dafür eine eigene Sektion „Anreise“, die nicht zur Story gehört. Peter gemeldet. |
| Blind | Karten-URL und Adresse viermal gleich | low | reject | `TemplateRegelnTest` verbietet Hosts in Templates und Java; eine Ausnahme wäre mehr Aufwand als Nutzen. |
| Blind | Zwei Links mit gleichem Namen für Screenreader | low | patch | Admin und Gäste mit beiden Rollen hören zweimal „Karte öffnen (neuer Tab)“. |
| Blind | Programm verliert in Safari die Listenrolle | low | patch | `list-style: none` ohne `role="list"`. |
| Blind | Eyebrow am Handy in Desktop-Grösse | low | reject | 0,9 statt 0,82 rem, besser lesbar; Aussehen ist vorläufig. |
| Blind | Kein `srcset` für Handys | low | reject | Fotos laden erst beim Scrollen, höchstens 130 KB wie in der Spec; der erste Aufruf bleibt im Budget. |
| Blind | Zickzack hängt an `#hochzeit` | false | reject | Die Spec verlangt „Hochzeit gespiegelt“, genau so umgesetzt. |
| Blind | `Anlass` erzwingt Programm oder Fakten nicht | low | reject | Drei feste Konstanten, alle durch Tests geprüft; eine Prüfung wäre zusätzliche Logik. |
| Blind | Status verschieden, Grund für 1600 px fehlt | low | patch | Der Status folgt dem Ablauf; der Kommentar zur Höhe im Test kommt dazu. |
| Randfall | Nach dem 07.08.2027 weiter „Vorläufiges Programm“ | low | reject | Der Hinweis fällt vor dem Einladungsversand weg; danach zeigt die Karte vergangene Angaben. Peter gemeldet. |
| Randfall | `DESIGN.md` nennt für Info-Karten noch 14 px Radius | low | patch | Zeile 447 widerspricht dem nachgeführten Eintrag. |
| Testlücke | Sepia der Fotos ungeprüft | low | patch | Ein fehlendes Token bliebe unbemerkt. |

## Verification

**Commands:**
- `./mvnw clean verify -DforkCount=3` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- `docker compose up --build -d`: als Gast mit einer und mit allen Rollen, Handy und Desktop, vier Sprachen; „Karte öffnen“ zeigt den richtigen Ort.
