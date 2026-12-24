---
title: 'Story 4.2: Begrüssung und Kurzvorstellung des Brautpaars'
type: 'feature'
created: '2026-12-24'
status: 'done'
baseline_commit: '56b672fab40db930a57ecc02eb20d5e29d83b82e'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-4-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Eingeloggte Gäste sehen auf der Startseite nur den allgemeinen Kopfteil. Nichts spricht sie persönlich an, und das Brautpaar wird nicht vorgestellt.

**Approach:** Der Kopfteil begrüsst den Haushalt mit Namen. Zwischen Kopfteil und Apéro kommt die Sektion „Brautpaar“ mit zwei Porträts, Rolle, Name und kurzem Text, in vier Sprachen, dazu ein Navigationspunkt. Die Navigation hebt beim Scrollen den aktuellen Bereich hervor.

**Entscheide (Peter, 2026-12-24):**
- Begrüssung „Willkommen, Anna!“ mit dem erfassten Vornamen, über den Namen des Brautpaars an der Stelle von „Wir heiraten“. FR „Bienvenue, Anna !“, IT „Un caloroso benvenuto, Anna!“, EN „Welcome, Anna!“. „Schön, dass ihr da seid!“ bleibt darunter.
- Porträts aus Prototyp V1, bis die endgültigen Fotos da sind.
- Navigation: Markierung des aktiven Bereichs; die Leiste bleibt immer sichtbar.

## Boundaries & Constraints

**Always:**
- Ohne Login und ohne Rolle steht nichts vom Brautpaar-Abschnitt im HTML, auch kein Navigationspunkt.
- Ein Konto liest nur den eigenen Haushaltsnamen. Name nie in Logs, `<title>` oder Meta-Angaben.
- `inhalte` liest den Namen nur über einen Service von `gaeste`; keine Zyklen.
- Texte nur in den vier Message-Bundles: Deutsch und Französisch wörtlich aus Prototyp V1, Italienisch und Englisch neu übersetzt.
- Farben und Bildbehandlung (Sepia) nur in `theme-guest.css`. CSP unverändert.
- Porträts ohne Ortsbezug in Dateiname, Motiv und Metadaten; sie sind wie alle statischen Bilder ohne Login abrufbar.

**Never:**
- Keine transparente oder ausblendende Navigation. Keine Info-Karten (4.3), kein Anmeldeschluss (Epic 5), keine Pflege im Admin, keine Migration.
- Das Startfoto bekommt keine Sepia-Behandlung (DESIGN.md).

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Gast | beliebige Rolle, auch nur WUNSCHLISTE | persönliche Begrüssung; „Brautpaar“ als erste Sektion und erster Navigationspunkt | – |
| Ohne Rolle | Login ohne Rolle | persönliche Begrüssung und bisheriger Hinweis, kein „Brautpaar“ | – |
| Admin | kein Haushalt | bisheriger Kopfteil ohne Namen, „Brautpaar“ und alle Bereiche | kein Fehler |
| Anonym | `GET /` | unverändert | – |
| Name geändert | Admin ändert den Vornamen | nächster Aufruf zeigt den neuen Namen | – |
| Scrollen | Sektion erreicht den oberen Bereich des Fensters | genau dieser Navigationspunkt ist markiert, auch für Screenreader (`aria-current`); im Kopfteil keiner | ohne JavaScript keine Markierung |
| Sonderzeichen, 100 Zeichen | `<b>`, `{0}`, `’` im Namen | unverändert als Text, bricht um, kein seitliches Scrollen | – |

</frozen-after-approval>

## Code Map

- `common/KontoBenutzer.java` -- Principal mit E-Mail und Sprache; um die Konto-ID ergänzen. Erzeugt nur in `zugang/service/KontoDetailsService.benutzer` (Form-Login und Magic Link). Gleichheit bleibt über den Namen (SessionRegistry).
- `gaeste/repository/HaushaltRepository.java` -- `findByKontoIdIn` vorhanden. `GaesteVerwaltung` ist nur für den Admin: neuen kleinen Service in `gaeste/service` anlegen, der die Konto-ID selbst aus dem `SecurityContext` nimmt.
- `inhalte/service/GastSeite.java`, `inhalte/web/StartController.java` -- Modell der Startseite; `bereiche` ist ohne Login `null`, ohne Rolle leer.
- `templates/start.html`, `templates/common/fragmente.html` (`gast-navigation`) -- Kopfteil, Sektionen, Navigation. „Brautpaar“ ist kein `Bereich` (keine eigene Rolle, kein `/gast/brautpaar`).
- `static/css/guest.css` -- Umbruch der Navigation bei 992 px (`navbar-expand-lg`, zwei Media Queries); ein Punkt mehr braucht 1200 px (`deferred-work.md`). `.gast-start__text > :nth-child` steuert die Einblendung.
- `static/js/gast-navigation.js` -- Menü schliessen; Kommentar nennt 992 px. Hier kommt die Markierung dazu; sie muss auch beim letzten, kurzen Bereich am Seitenende stimmen.
- `bootstrap/shared/img/jana.jpg`, `claudio.jpg` -- 800 × 800, je 93 KB. `bootstrap/shared/content.js:169-172, 273-276` -- Texte DE/FR. Neu:
  - IT „La sposa“: „Ride più forte di tutti, adora pianificare viaggi e trova ovunque un caffè con vista.“ „Lo sposo“: „Tranquillo, curioso e sempre con un thermos di tè nello zaino, per ogni evenienza.“
  - EN „The bride“: „Laughs the loudest, loves planning trips and finds a café with a view wherever she goes.“ „The groom“: „Calm, curious and always with a thermos of tea in his backpack – just in case.“
- Tests: `inhalte/GastSeitenIT` (`navigation`, `sektionen` erwarten heute genau die Bereiche), `inhalte/StartseiteBrowserIT`, `common/SeitenIT`, `common/RollenmatrixIT`.

## Tasks & Acceptance

**Execution:**
- [x] `KontoBenutzer`, `KontoDetailsService`, neuer Service in `gaeste/service` -- Vorname des eigenen Haushalts, leer ohne Haushalt.
- [x] `GastSeite`, `StartController`, `start.html`, `messages*.properties` -- Begrüssung und Sektion „Brautpaar“ gemäss Matrix.
- [x] `static/img` -- zwei Porträts, höchstens 720 × 720 und 80 KB, ohne EXIF, mit `loading="lazy"`, Massen und Alt-Text.
- [x] `theme-guest.css`, `guest.css` -- Porträts mit Goldring, höchstens 360 px, „&“ dazwischen; am Handy untereinander.
- [x] `fragmente.html`, `guest.css`, `gast-navigation.js` -- Navigationspunkt „Brautpaar“, Umbruch erst ab 1200 px, Markierung nicht nur über Farbe.
- [x] ITs und Browser-ITs -- Matrix, Markierung beim Scrollen in beide Richtungen; Navigation einzeilig bei 1200 px in vier Sprachen mit allen Punkten; kein seitliches Scrollen bei 390 px.

**Acceptance Criteria:**
- Given ein Gast mit Rolle, when er die Sprache wechselt, then erscheinen Begrüssung, Rollen und Texte des Brautpaars in dieser Sprache.
- Given das Handy-Menü, when der Gast „Brautpaar“ antippt, then schliesst es und der Titel der Sektion ist sichtbar.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests, ArchUnit, JaCoCo ≥ 80 % und das Gewichtsbudget grün.

## Implementation Notes

- `./mvnw clean verify -DforkCount=3` am 2026-12-24 nach dem Review grün: 259 Unit-Tests, 492 ITs, 0 Fehler, Abdeckungsprüfung bestanden.
- Die Begrüssung hat einen eigenen Stil (kursiv, dunkles Gold) statt der Versalien der Eyebrow: Namen erscheinen genau wie erfasst und sind gut lesbar.
- Ein sehr langer Vorname lässt den Startteil am Desktop wachsen (Mindesthöhe statt fester Höhe).
- Markierung: Ein Bereich gilt ab 80 px unter der Navigation als erreicht. Am Seitenende gilt das angetippte Ziel, sonst der letzte Bereich.
- Eigene Wortwahl, nicht aus V1: „Gli sposi“, „The couple“ und die Alt-Texte („Porträt von …“). Offen für den Browser-Check: IT und EN gegenlesen.

## Spec Change Log

## Review Triage Log

| Prüfer | Fund | Urteil | Weg | Beleg |
|---|---|---|---|---|
| Blind | Mittlere kurze Sektionen werden beim Scrollen von Hand nie markiert | low | reject | Stimmt bei hohen Fenstern: Sie erreichen den oberen Bereich nicht, die Matrix verlangt die Markierung nur dort. Betrifft heute die Gerüst-Sektionen; mit den Inhalten von 4.3 werden sie höher. Eine gleitende Grenze wäre zusätzliche Logik. |
| Randfall | Markierung springt am Ende über mittlere Sektionen | low | reject | Gleiche Ursache wie oben. |
| Randfall | Test scrollt nur zu zwei Sektionen und ans Ende | low | patch | Die mittleren Sektionen sind oben beurteilt; der fehlende Fall „antippen, dann ans Ende scrollen“ kommt dazu. |
| Blind | Altes Sprungziel bleibt am Seitenende markiert | medium | patch | `ziel` wird nur beim Verlassen des Seitenendes gelöscht. Nur WUNSCHLISTE: „Brautpaar“ antippen, ans Ende scrollen, „Brautpaar“ bleibt markiert. |
| Randfall | Altes Sprungziel gewinnt am Seitenende | medium | patch | Gleiche Ursache wie oben. |
| Testlücke | `ziel` hängt vom früheren Klick ab | medium | patch | Gleiche Ursache wie oben. |
| Blind | Unter 1200 px Markierung nur im offenen Menü sichtbar | low | reject | Folge des Hamburger-Menüs; ein Bereichsname in der Leiste wäre eine neue Funktion. Peter gemeldet. |
| Blind | Hover und aktueller Bereich sehen ähnlich aus | low | reject | Unterscheiden sich in Strichstärke und Abstand; Aussehen ist vorläufig. |
| Blind | FR: „!“ kann allein umbrechen | low | patch | Normales Leerzeichen in `gast.willkommen`. |
| Randfall | FR: „!“ kann allein umbrechen | low | patch | Gleiche Ursache wie oben. |
| Blind | Namensänderung im Test nur per SQL | low | patch | Die Matrix nennt die Änderung durch den Admin. |
| Blind | „Name nie in Logs“ ohne Test | low | reject | Der neue Code schreibt keine Logs; ein Log-Test für jede Seite wäre unverhältnismässig. |
| Blind | Metadaten-Test erkennt nur drei Kennungen | low | reject | Segmente beider Dateien ausgelesen: nur JFIF, Tabellen und Bilddaten. Ein eigener JPEG-Parser im Test wäre zu viel. |
| Blind | UX-Dokumente widersprechen der Umsetzung | low | patch | `DESIGN.md` und `EXPERIENCE.md` beschrieben die Navigation noch als transparent und ausblendend; nachgeführt. |
| Blind | Platzhalter-Porträts und Platz für „Rückmeldung“ nicht vermerkt | low | patch | Zwei Einträge in `deferred-work.md` ergänzt. |
| Blind | Status von Spec und Sprint verschieden, Notizen leer | false | reject | So sieht der Ablauf es vor: Der Sprint-Status folgt nach dem Review. |
| Blind | Startteil am Desktop auch ohne Login geändert | false | reject | Neu gilt `max(640px, Fensterhöhe)` als Mindesthöhe, vorher als feste Höhe. In Story 4.1 gemessen: Der Inhalt hat überall mindestens 70 px Luft, die Höhe bleibt also gleich. |
| Blind | Überlange Kommentarzeilen | low | patch | Bis 204 Zeichen. |
| Testlücke | Begrüssung nach dem Magic Link ungeprüft | medium | patch | `LinkEinloesung` baut den Principal selbst; ein falscher Typ liesse die Begrüssung still verschwinden. |
| Testlücke | Direktaufruf eines Bereichs am Seitenende ungeprüft | medium | patch | Kein Test lädt die Seite frisch mit Anker. |
| Testlücke | Vertauschte Porträts blieben unbemerkt | medium | patch | Bild, Rolle, Name und Text werden unabhängig voneinander geprüft. |

## Verification

**Commands:**
- `./mvnw clean verify -DforkCount=3` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- `docker compose up --build -d`: als Gast, als Gast ohne Rolle und als Admin; Handy und Desktop; Texte in vier Sprachen lesen.
