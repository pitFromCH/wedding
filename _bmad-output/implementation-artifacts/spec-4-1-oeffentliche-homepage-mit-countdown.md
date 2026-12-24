---
title: 'Story 4.1: Öffentliche Homepage mit Countdown'
type: 'feature'
created: '2026-12-24'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '39974a7e5a8de3d4e1210f5e1172d3e024273f58'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-4-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `/` ist noch eine Platzhalter-Startseite ohne „Anmelden“, und eingeloggte Gäste haben mit `/gast` eine zweite, getrennte Seite. Kein Skript hat einen automatischen Test.

**Approach:** `/` wird die gemeinsame Seite: oben für alle Foto, Namen, Datum und Countdown. Ohne Login folgt „Anmelden“, mit Login folgen Navigation und eigene Bereiche. Dazu kommen Link-Vorschau, ein geprüftes Gewichtsbudget und Browser-Tests für alle drei Skripte.

**Entscheide:**
- Der Look der heutigen Startseite (`guest-start`) bleibt; er löst V1 ab (DESIGN.md).
- Countdown-Ziel 00:00, konfigurierbar; Texte am Tag und danach wie bisher (Peter, 2026-12-12).
- Mit dabei (Peter, 2026-12-24): Browser-Tests (Retro-Item 20) und „Anmelden“ auf „Link nicht mehr gültig“ (Teil von Item 19).
- Link-Vorschau (Peter, 2026-12-24): das Strandfoto der Startseite, auf 1200 × 630 zugeschnitten.
- Satz unter dem Countdown (Peter, 2026-12-24): ohne Login „Ihr habt eine Einladung bekommen? Meldet euch an, dann seht ihr alles Weitere.“, mit Login „Schön, dass ihr da seid!“
- Umfang (Peter, 2026-12-24): alles in einem Spec, trotz Überlänge.

## Boundaries & Constraints

**Always:**
- Der Server liefert Bereiche nur an berechtigte Konten, über `Berechtigung`. Ohne Login steht nichts davon im HTML.
- Ohne Login keine Ortsangabe in Seite, `<title>`, Meta-Angaben und Bild-Alternativtext, in allen vier Sprachen (Trinkhalle, Matten, Interlaken, Hünegg, Toskana samt Übersetzungen).
- Gäste landen nach Login und Passwort-Setzen auf `/`, der Admin auf `/admin`. Gemerkte Zielseiten behalten Vorrang.
- CSP bleibt unverändert, kein Inline-Script. Farbwerte nur in `theme-guest.css`. Texte in vier Sprachen, Ton „ihr“.
- Absolute Adressen (Open Graph) kommen aus `app.basis-url` und Kontextpfad, nie aus dem Request.

**Never:**
- Keine persönliche Begrüssung, kein „Brautpaar“, keine Navbar-Animation (Story 4.2); keine Info-Karten (4.3). Keine Migration.
- Platzhalter unter `platzhalter/` nicht ändern.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Anonym | `GET /` | Namen, Datum, Countdown, „Anmelden“ → `/login`; keine Navigation, keine Bereiche | – |
| Gast | APERO, `GET /` | gleicher Kopfteil, Navigation, nur Apéro, „Abmelden“, kein „Anmelden“ | – |
| Ohne Rolle | `GET /` | Kopfteil, Hinweis aus Story 3.3, „Abmelden“ | – |
| Admin | `GET /` | alle Bereiche, Link „Admin“, Hinweisleiste | – |
| Alte Adresse | angemeldet, `/gast` | 302 auf `/` | anonym: zuerst Login |
| Alter Bereich | `/gast/hochzeit` | 302 auf `/#hochzeit` | ohne Rolle 403, unbekannt 404, anonym: zuerst Login |
| Session abgelaufen | Gast, `GET /` | Seite wie ohne Login, mit „Anmelden“ | – |
| Ohne JavaScript | `GET /` | Datum lesbar | – |

</frozen-after-approval>

## Code Map

- `common/StartController.java` (`GET /`), `inhalte/web/GastController.java`, `inhalte/service/GastSeite.java` -- zusammenführen in `inhalte/web`; `common` darf keinen Fachbereich importieren (ArchitekturTest). Der Modellwert `bereiche` schaltet im Layout die Navigation ein und bleibt ohne Login `null`.
- `common/SicherheitsKonfiguration.java` -- `GAST_START` ist Startziel und zugleich Pfad-Präfix (`imBereich`, `gepruefterReferer`, `zielFuer`). Trennen: Startziel `/`, Präfix `/gast` bleibt. `startseite()` nutzt auch `LinkController`.
- `templates/start.html` (bleibt), `templates/gast/start.html` (Sektionen übernehmen, dann löschen), `common/layout-gast.html`, `common/fragmente.html` (`gast-navigation`), `link/ungueltig.html`.
- Verweise auf `/gast`: `error/403.html`, `admin/platzhalter.html`, `layout-admin.html`, Testkopie `test/admin-layout.html` → `/`.
- `static/css/guest.css` -- `.gast:has(.gast-start) .gast-marke` blendet auch die Marke der Navigation aus: auf `.gast-kopf` einschränken. Höhe von `.gast-start` um `--guest-nav-height` kürzen, wenn die Navigation da ist.
- `static/js/countdown.js`, `gast-navigation.js`, `versand-fortschritt.js` -- nur ändern, wenn ein Test einen Fehler zeigt.
- `static/img/jana-claudio.jpg` -- 1920 × 1280, 351 KB, auch auf dem Handy geladen. `application.yaml` hat keine Kompression.
- Tests: `SeitenIT`, `GastSeitenIT`, `RollenmatrixIT` (`ROUTEN`), `LinkSeitenIT`, `LoginIT`, `AbgelaufenesFormularTest`, `AbgelaufeneSessionIT` und weitere mit `/gast`; `testbasis/`, Lauf-Aufbau in `MassenversandIT`.

## Tasks & Acceptance

**Execution:**
- [x] `inhalte/web`, `inhalte/service`, `SicherheitsKonfiguration` -- gemeinsame Startseite, Weiterleitungen, Startziel `/`.
- [x] Templates, `guest.css`, `messages*.properties` -- Matrix umsetzen, „Anmelden“ auch auf `link/ungueltig.html`, ungenutzte Texte löschen.
- [x] `start.html`, Layout -- Open Graph (Titel, Beschreibung, Bild mit Massen, URL), nur auf der Startseite.
- [x] `static/img`, `application.yaml` -- kleineres Foto unter 900 px per `<picture>`; Kompression nur für CSS, JS und SVG (HTML trägt CSRF-Tokens).
- [x] `pom.xml`, `testbasis/` -- Playwright für Java (1.66.1, Scope test) mit headless Chromium; nur Chromium installieren, läuft in `./mvnw verify` mit.
- [x] Browser-ITs -- Countdown: Ticken, Nullauffüllung, Wechsel Heute/Danach, reduced motion, ohne JavaScript. Navigation bei 390 px: Menü schliesst nach Tippen, Escape und Tippen daneben, Sprungziel sichtbar. Versand: Nachladen, Pause, Ende, Neuladen bei abgelaufener Session, Fehlerliste mit Fokus.
- [x] Budget-Test -- erster Aufruf von `/` bei 390 px überträgt höchstens 400 KB (bei 1.6 Mbit/s rund 2 s, plus Verbindungsaufbau unter 3 s).
- [x] Bestehende ITs anpassen; Ortsprüfung für alle vier Sprachen; `docs/betrieb.md` (Chromium für den Build, Lighthouse-Lauf vor Go-live).

**Acceptance Criteria:**
- Given eine der drei Skriptdateien hat eine verdrehte Bedingung, when `./mvnw verify` läuft, then schlägt ein Browser-Test fehl.
- Given die Seite „Link nicht mehr gültig“, when ein Gast mit Passwort dort landet, then führt „Anmelden“ zum Login.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests, ArchUnit und JaCoCo ≥ 80 % grün.

## Implementation Notes

- `./mvnw clean verify` am 2026-12-24 nach dem Review grün: 259 Unit-Tests, 479 ITs, 0 Fehler, Abdeckungsprüfung bestanden. Erster Aufruf bei 390 px: 313 KB.
- Skript-Proben: Bedingungen in `target/classes/static/js` einzeln verdreht, dann die passende Browser-IT. Drei Lücken wurden danach geschlossen (Escape, Fokus am Ende des Versands, endloses Warten in `laden()`), alle Proben erneut bzw. erstmals geprüft und erkannt. Nicht erkannt bleibt nur `laeuft !== "true"` → `false`: Die Seite bindet das Skript ohne laufenden Versand gar nicht ein.
- Foto am Handy niedriger (Entscheid Peter, 2026-12-24): Es füllt neu, was der Text übrig lässt, mindestens 34 svh. „Anmelden“ ist bei 390 × 844 und 390 × 664 ohne Scrollen sichtbar, mit Browser-Test in vier Sprachen.
- Offen für den Browser-Check: neue Sätze in FR, IT und EN gegenlesen.

## Spec Change Log

## Review Triage Log

| Prüfer | Fund | Urteil | Weg | Beleg |
|---|---|---|---|---|
| Testlücke | Datum in `og:description` auf FR/IT/EN nicht geprüft | medium | patch | `SeitenIT` prüft die Beschreibung nur auf Deutsch, `BundleTest` prüft keine Platzhalter. |
| Testlücke | Marke und Höhe des Startteils mit Login nicht im Browser geprüft | medium | patch | `gast-marke` kommt in keinem Test vor. Beim Beheben gezeigt: Der alte Selektor allein verbirgt die Marke nicht, eine spätere Regel setzt `inline-flex`; der Test greift, sobald die Marke wirklich verborgen ist. |
| Testlücke | Desktop lädt grosses Foto: ungeprüft | low | patch | Browser-Tests kennen nur 390 px. |
| Testlücke | Ortsprüfung übersieht „Italia“ vor Satzzeichen | low | patch | Eintrag `"Italia "` mit Leerzeichen. |
| Blind | Link-Vorschau nach der Hochzeit noch „Wir heiraten am …“ | low | patch | Beschreibung ist für alle Phasen gleich. Titel und Eyebrow „Wir heiraten“ bestanden schon vorher und bleiben. |
| Randfall | Beschreibung in der Phase DANACH im Präsens | low | patch | Gleiche Ursache wie oben. |
| Blind | „Anmelden“ auf „Link nicht mehr gültig“ auch für Eingeloggte | low | patch | Kein `sec:authorize`; `/login` leitet Eingeloggte nicht weiter. |
| Randfall | „Anmelden“ auf der Link-Seite ohne Bedingung | low | patch | Gleiche Ursache wie oben. |
| Blind | Feste Desktop-Höhe läuft über | false | reject | Gemessen bei 900–1280 px Breite und 580–800 px Höhe in vier Sprachen: mindestens 70 px frei. |
| Blind | Hinweisleiste des Admins nicht in der Höhe eingerechnet | low | patch | Gemessen: 36 px höher als das Fenster, nichts verdeckt, nur für den Admin. Es genügt, den falschen CSS-Kommentar zu berichtigen. |
| Randfall | Startteil des Admins endet 36 px unter dem Fenster | low | patch | Gleiche Ursache wie oben. |
| Blind | Grosse Handys im Querformat laden das grosse Foto | low | patch | Gemessen bei 932 × 430: 559 KB statt 313 KB. |
| Blind | Chromium-Installation hängt nur an `skipTests` | low | reject | Stimmt, aber `-DskipITs` und `-Dmaven.test.skip` nutzt hier kein Ablauf; die Lösung bräuchte zusätzliche Profile. |
| Randfall | Installation trotz `-DskipITs` | low | reject | Wie oben. |
| Blind | Docker-Build lädt die Playwright-Bibliotheken, nicht dokumentiert | low | patch | `package -DskipTests` löst auch Test-Abhängigkeiten auf; ein Satz in `betrieb.md` genügt. |
| Blind | Countdown bei reduzierter Bewegung bis 59 s ungenau | low | defer | `setInterval` ab Ladezeitpunkt; Skript stammt aus Story 1.3. |
| Blind | Feste Wartezeiten in den Browser-Tests | low | reject | Unter Last (vier parallele Läufe) blieben alle nicht verdrehten Tests grün; ein beobachtbarer Zustand bräuchte Haken im Skript. |
| Blind | `betrieb.md`: Titel kommt nicht aus `APP_BASIS_URL` | low | patch | Titel und Beschreibung stehen in den Message-Bundles. |
| Blind | Fehlende `APP_BASIS_URL` bleibt unbemerkt | false | reject | `deploy/nas/compose.yaml` bricht mit `:?APP_BASIS_URL fehlt` ab; der Standardwert gilt nur lokal. |
| Blind | `og:locale`, `twitter:card`, `canonical` fehlen | low | reject | Nicht verlangt; Titel, Beschreibung, Bild mit Massen und URL sind vollständig. |
| Blind | Kein Entscheid zu Suchmaschinen (`robots`) | medium | defer | Das Gäste-Layout hatte nie eine Angabe; wird erst mit dem Go-live wirksam. Entscheid von Peter nötig. |
| Blind | `nurCssJsUndSvgKomprimiert` prüft kein SVG | low | patch | Einziges SVG ist 169 Bytes gross; Testname berichtigen. |
| Blind | `Chromium`: `NullPointerException` im `@AfterAll` nach Startfehler | low | reject | Der eigentliche Fehler wird trotzdem gemeldet; nur aus der IDE ohne installiertes Chromium. |
| Blind | Veralteter Testname, Kommentar und Leerzeile | low | patch | `LoginIT`, `LinkSeitenIT`, `GastSeitenIT`. |

## Verification

**Commands:**
- `./mvnw clean verify` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- `docker compose up --build -d`: `/` ohne Login, als Gast mit zwei Rollen und als Admin, am Handy-Format und am Desktop; `/gast/hochzeit` direkt aufrufen.
