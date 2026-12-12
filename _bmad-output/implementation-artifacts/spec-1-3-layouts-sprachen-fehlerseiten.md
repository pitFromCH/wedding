---
title: 'Story 1.3: Layouts, Sprachen und Fehlerseiten'
type: 'feature'
created: '2026-12-11'
status: 'done'
baseline_commit: '626b9d98dee9c7c17d0d4bba9f0fb84424d99b9a'
route: 'dispatch'
review_loop_iteration: 1
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-1-context.md'
  - '{project-root}/_bmad-output/planning-artifacts/ux-designs/ux-wedding-2026-11-29/DESIGN.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Die App hat noch keine einzige Seite: kein Layout, keine Texte, keine Sprachwahl, und Fehler zeigen die Spring-Whitelabel-Seite. Story 1.4 (Login, Admin-Sidebar) und 1.5 (Vorschau-Login) brauchen diesen Rahmen.

**Approach:** Zwei Thymeleaf-Layouts in `common` (Gast = Bootstrap 5.3 im Look des Live-Platzhalters `platzhalter/index.html`, Admin = Tabler), gesteuert über zwei Theme-Dateien mit CSS Custom Properties; alle Assets selbst ausgeliefert. i18n DE/FR/IT/EN (Browsersprache → Cookie → Umschalter), Fehlerseiten 403/404/500 sowie Datenschutz/Impressum als Platzhalter im Gästedesign; Startseite wie der Platzhalter inkl. Countdown.

## Boundaries & Constraints

**Always:**
- Kein Text in Templates oder Java-Code, nur Message-Keys; Gästetexte in `messages_de/fr/it/en.properties` mit identischen Schlüsseln; Schweizer Schreibweise (ss), Gäste mit „ihr“.
- Templates ohne Hex-Farbwerte, ohne `style`-Attribute, ohne Schriftnamen, ohne Inline-Script/Inline-Handler; alle Links über `@{...}` (Kontextpfad-tauglich).
- Gästedesign nur über `static/css/theme-guest.css` (`--guest-*`-Tokens aus DESIGN.md), Admin über `static/css/theme-admin.css` (`--admin-*`); Komponenten-CSS referenziert nur Variablen.
- Bootstrap, Tabler und die Schriften Cormorant Garamond (400, 500, 400 kursiv), Great Vibes (400), Jost (300, 400) als woff2 liegen im Repo unter `static/vendor/` mit Lizenzdatei; keine Anfrage an Drittserver zur Laufzeit.
- Statische Assets mit Content-Hash im URL und langem Cache.
- Sprache: erster Besuch nach `Accept-Language` (de/fr/it/en, sonst DE); Umschalter DE · FR · IT · EN auf jeder Gästeseite inkl. Fehlerseiten, aktive Pille mit `aria-pressed="true"`; Wahl im Cookie gemerkt; `<html lang>` = `de-CH`/`fr-CH`/`it-CH`/`en`.
- Fehlerseiten: echter Statuscode, ein Satz, eine Aktion „Zur Homepage“, Sprachumschalter, keine Stacktraces, Exception-Namen oder Pfade.

**Entscheide (Peter, 2026-12-11):**
- `/` zeigt bis Epic 3 eine schlichte Platzhalter-Startseite im Gästelayout („Jana & Claudio · 07.08.2027“, ein Satz „Hier entsteht unsere Hochzeitsseite“, Umschalter, Footer); Ziel von „Zur Homepage“.
- Admin-Layout wird gebaut, aber nur über Test-Template/Test-Controller geprüft; `/admin` entsteht erst in 1.4 geschützt. Nie ein offener Admin-Bereich.
- Spec-Umfang bleibt ganz (~2'600 Tokens akzeptiert).

**Entscheide (Peter, 2026-12-12) — ersetzen den Startseiten-Entscheid und den V1-Look oben:**
- Gästelook = Live-Platzhalter (`platzhalter/index.html`, janaundclaudio.andreses.ch:8085): Elfenbein/Papier/Tinte/Gold, Cormorant Garamond, Great Vibes (Namen), Jost (Eyebrows, Labels), Gold-Herz-Ornament, Strandfoto `platzhalter/img/jana-claudio.jpg`. Gilt für den ganzen Gästebereich (Start, Fehler, Rechtliches, Kopf, Footer); Alice/Zilla Slab/Pinyon Script und `hero-1.jpg` entfallen.
- `/` sieht aus wie der Platzhalter (Desktop Foto links/Text rechts, mobil Foto oben, weicher Übergang ins Papier): Eyebrow „Wir heiraten“, Namen, Ornament, Datum „Samstag, 7. August 2027“ im Format der aktiven Sprache, Countdown, Satz „Unsere Hochzeitswebsite entsteht gerade – schaut bald wieder vorbei.“; alles viersprachig. Sprachumschalter und Footer dezent dabei. Bleibt Ziel von „Zur Homepage“.
- Countdown schon jetzt (vorgezogen aus Story 4.1, ohne „Anmelden“-Button und ohne Ort-Test): Tage/Stunden/Minuten/Sekunden bis zum Ziel in `Europe/Zurich`; Ziel konfigurierbar (`hochzeit.ziel`, Vorgabe `2027-08-07T00:00`); am Tag selbst „Heute ist unser grosser Tag!“, danach „Wir haben Ja gesagt.“; Skript in eigener Datei, Daten über `data-*`; ohne JavaScript ist das Datum lesbar; bei `prefers-reduced-motion` nur minütliche Aktualisierung und keine Einblend-Animationen.

**Never:**
- Kein Spring Security, kein Login, keine Rollen, kein Vorschau-Gate, keine Security-Header ausser Cache-Control der Assets (Stories 1.4/1.5); keine Entities oder Migrationen.
- Keine echten Rechtstexte (Platzhalter, offen); kein Erhalten von Formulareingaben beim Sprachwechsel; keine Profilsprache.
- Keine Prototyp-Template-Dateien (uiCookies-CSS, icomoon, `custom.js`) übernehmen, nur die Designsprache; `bootstrap/` und `platzhalter/` nicht anfassen.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Browsersprache FR | kein Cookie, `Accept-Language: fr-CH,fr;q=0.9` | Seite französisch, `lang="fr-CH"` | N/A |
| Unbekannte Sprache | kein Cookie, `Accept-Language: es` | DE, `lang="de-CH"` | N/A |
| Umschalter | `?lang=it` | IT angezeigt, Cookie gesetzt; nächster Aufruf ohne Parameter bleibt IT | N/A |
| Cookie vor Browser | Cookie `en`, `Accept-Language: fr` | EN | N/A |
| Ungültiger Wert | `?lang=xx` oder manipuliertes Cookie | DE (bzw. bisherige Sprache), kein 500 | still ignorieren |
| Unbekannter Pfad | `GET /gibtsnicht` | HTTP 404, Gästefehlerseite in aktiver Sprache | N/A |
| Interner Fehler | Exception im Controller | HTTP 500, „Da ist etwas schiefgelaufen …“, keine Details | Log mit Stacktrace |
| Kontextpfad | App unter `/produktion` | alle Links, Assets, Umschalter und Cookie-Pfad mit `/produktion` | N/A |
| Countdown vorher | Uhr vor dem Ziel | Startseite mit Datum in aktiver Sprache und Countdown-Element mit `data-ziel` = Ziel als ISO-Zeitpunkt mit Zürcher Offset (`2027-08-07T00:00+02:00`) und Labels in aktiver Sprache | N/A |
| Countdown am Tag | Uhr am Zieltag (Europe/Zurich) | statt Countdown „Heute ist unser grosser Tag!“ (bzw. Übersetzung) bereits serverseitig | N/A |
| Countdown danach | Uhr nach dem Zieltag | „Wir haben Ja gesagt.“ (bzw. Übersetzung) bereits serverseitig | N/A |

</frozen-after-approval>

## Code Map

- `pom.xml` -- Thymeleaf, webmvc, Testcontainers vorhanden; keine neuen Abhängigkeiten nötig (Assets vendored, keine WebJars, kein Layout-Dialect).
- `src/main/resources/application.yaml` -- hier `spring.messages.*`, `spring.web.resources.chain.strategy.content` und Cache-Control ergänzen. Kontextpfad `${APP_CONTEXT_PATH:/}`.
- `src/main/java/ch/janaclaudio/hochzeit/common/` -- nur `Rolle`, `Anlass`, `package-info`; neue Klassen hierhin (ArchUnit: `common` → kein Fachbereich).
- `src/test/java/ch/janaclaudio/hochzeit/HealthIT.java` -- Muster für RANDOM_PORT-IT mit `mariadb:10.11` und `HttpClient`.
- `src/test/java/ch/janaclaudio/hochzeit/KonfigurationTest.java` -- Muster zum Lesen von `application.yaml`.
- DESIGN.md (Frontmatter Z. 10–348) -- Tokens: guest-Farben Z. 36–59, Typo Z. 98–163, Radii/Spacing Z. 164–193; Komponenten guest-lang-switch Z. 329/501, guest-footer Z. 346/505, guest-error-page Z. 506, guest-login-card Z. 332/502, admin-sidebar Z. 196/458, admin-empty-state Z. 479; Schatten Z. 443.
- `bootstrap/wedding1/css/wedding-modern.css` -- Referenz für Look (nur lesen, nicht kopieren).
- `bootstrap/shared/img/hero-1.jpg` -- Hintergrundfoto für die Fehlerkarte (abgedunkelt), nach `static/img/` kopieren.
- Bezugsquellen (einmalig per npm-Registry-Tarball): `bootstrap@5.3.9`, `@tabler/core@1.8.2`, `@fontsource/alice|zilla-slab|pinyon-script@5.3.1` (latin + latin-ext woff2, OFL).
- Umgebung: Docker Desktop muss für `./mvnw verify` laufen; Git Bash.
- **Look-Wechsel 2026-12-12:** `platzhalter/index.html` -- Referenz für Farben, Typo, Layout, Ornament, Countdown-Kacheln und Animationen (nur lesen; Werte als `--guest-*`-Tokens in `theme-guest.css` übernehmen, keine Google-Fonts-Links). `platzhalter/img/jana-claudio.jpg` -- nach `static/img/` kopieren (Original bleibt). Schriften per npm-Tarball `@fontsource/cormorant-garamond`, `@fontsource/great-vibes`, `@fontsource/jost` (latin + latin-ext woff2, OFL); alte Alice/Zilla/Pinyon-Dateien und `static/img/hero-1.jpg` löschen.
- Bestehender Stand (Commit `ae9d08a`) bleibt Basis: Layout-Struktur, Fragmente, Sprachlogik, Bundles, Tests weiterverwenden; nur Look, Startseite und Countdown ändern.

## Tasks & Acceptance

**Execution:**
- [x] `src/main/resources/static/vendor/` -- `bootstrap/` (css+bundle.js), `tabler/` (css+js), `fonts/` (woff2 + `OFL.txt`), je `LICENSE` -- selbst ausgeliefert.
- [x] `src/main/resources/static/css/theme-guest.css`, `theme-admin.css` -- nur Tokens als Custom Properties inkl. `@font-face`; `guest.css`, `admin.css` -- Komponenten (Umschalter, Footer, Fehlerkarte, Sidebar, Empty State, Fokusring in Primärfarbe), nur `var(--…)`.
- [x] `src/main/resources/templates/common/layout-gast.html`, `layout-admin.html` -- Fragment-Layouts mit Parametern (Titel, Inhalt); Gast: Header mit Umschalter, Footer (Namen · Datum, Datenschutz, Impressum); Admin: Tabler `navbar-vertical` 232 px, Top-Nav mit Hamburger unter `lg`, Inhalt max. 1200 px, Sidebar-Einträge laut Epic-Kontext (Links vorerst `#`/deaktiviert ausser Gästeansicht).
- [x] `src/main/resources/templates/common/fragmente.html` -- Sprachumschalter (Links auf aktuelle URL mit `lang`), Empty State.
- [x] `src/main/resources/templates/error/403.html`, `404.html`, `500.html` (+ `error.html` als Fallback = 500-Text) -- Gästefehlerkarte.
- [x] `src/main/resources/templates/rechtliches/datenschutz.html`, `impressum.html` -- Platzhaltertext je Sprache.
- [x] `common/SprachKonfiguration.java` -- `CookieLocaleResolver` (Cookie `sprache`, 1 Jahr, `SameSite=Lax`, HttpOnly, Default DE, unterstützt de/fr/it/en mit Accept-Language-Fallback), `LocaleChangeInterceptor` (`lang`, ungültige Werte ignoriert); Modellattribut für `lang`-Tag (de-CH…).
- [x] `common/RechtlichesController.java` -- `GET /datenschutz`, `GET /impressum`; `GET /` Platzhalter-Startseite (Template `start.html`).
- [x] `src/main/resources/messages*.properties` -- Basis `messages.properties` = DE; `_fr`, `_it`, `_en`; Admin-Texte in eigenem Bundle `admin.properties` (nur DE).
- [x] `application.yaml` -- `spring.messages.basename: messages,admin`, `fallback-to-system-locale: false`; Resource-Chain Content-Strategie für `/**`; Asset-Cache 365 Tage.
- [x] Tests: `common/TemplateRegelnTest` (alle `templates/**/*.html`: kein `#[0-9a-fA-F]{3,8}`-Farbwert, kein `style=`, kein `<script>` ohne `src`, kein `on*=`; CSS ausserhalb der Theme-Dateien ohne Hex), `common/BundleTest` (gleiche Schlüssel, keine leeren Werte in allen vier Bundles; keine Template-Message-Keys ohne Eintrag), `common/SeitenIT` (RANDOM_PORT, MariaDB, Kontextpfad `/produktion`: Matrix oben, Footer-Links, Asset-URL mit Hash und Cache-Header, keine externe URL in HTML), Test-Controller für 403/500 und Admin-Layout im Testpaket.

- [x] Look-Wechsel: Vendor-Schriften tauschen, `theme-guest.css` (Tokens aus dem Platzhalter), `guest.css` (Startseite geteilt Foto/Text, Ornament, Countdown-Kacheln, Fehler-/Rechtsseiten und Kopf/Footer im Elfenbein-Gold-Look, Animationen mit `prefers-reduced-motion: reduce` aus), Templates `start.html`, Fehlerseiten, Rechtsseiten, `fragmente.html` anpassen; `TemplateRegelnTest`-Schriftnamen auf die neuen Schriften umstellen; `SeitenIT`-Erwartungen (Texte, Font-Datei) nachziehen.
- [x] Countdown: `common/HochzeitsZiel` o. ä. (`@ConfigurationProperties` `hochzeit.ziel`, `LocalDateTime`, Zone `Europe/Zurich`, `Clock`-Bean injizierbar) liefert Ziel-Zeitpunkt und Phase (VORHER/HEUTE/DANACH); Startseiten-Controller legt Phase, ISO-Ziel und das per Locale formatierte Datum (FormatStyle.FULL; EN britisch, z. B. „Saturday 7 August 2027“) ins Modell; `static/js/countdown.js` (über `@{}` mit Hash, `defer`) liest `data-ziel` und `data-text-heute`/`data-text-danach`, tickt sekündlich (minütlich bei reduced motion), wechselt am Tag/danach den Text; ohne JS bleiben Datum und Platzhalter-Kacheln „–“ lesbar. `application.yaml`: `hochzeit.ziel: 2027-08-07T00:00`.
- [x] Tests: Unit-Test für Phase und Zürcher Offset (Sommerzeit, Tagesgrenze 00:00 und 24:00 Zürich), `SeitenIT` für die drei Countdown-Matrixzeilen (Clock per Test-Konfiguration fixiert oder eigener Kontext), Datum in allen vier Sprachen; `BundleTest`/`TemplateRegelnTest` grün.
- [x] `DESIGN.md` -- Abschnitt Gäste-Look kurz auf den Platzhalter-Look umstellen (Farben, Schriften, Komponenten Start/Countdown/Fehlerkarte), V1-Hinweise als abgelöst markieren; keine neuen Annahmen erfinden.

**Acceptance Criteria:**
- Given die laufende App, when man eine Gästeseite und die Admin-Testseite rendert, then nutzen sie die beiden Layouts, alle `link`/`script`/`@font-face`-URLs zeigen auf die eigene Origin.
- Given ein Template mit `style="…"` oder `#c48a5a`, when `./mvnw verify` läuft, then schlägt `TemplateRegelnTest` fehl.
- Given ein Schlüssel nur in `messages_fr.properties`, when `verify` läuft, then schlägt `BundleTest` fehl.
- Given eine beliebige Gästeseite, when man in den Footer schaut, then führen „Datenschutz“ und „Impressum“ auf eigene Seiten (HTTP 200) in der aktiven Sprache.
- Given die Startseite mit JavaScript, when man sie im Browser öffnet, then sieht sie aus wie `janaundclaudio.andreses.ch:8085` (Foto, Namen in Great Vibes, Ornament, Datum, laufender Countdown, Satz), ergänzt um Umschalter und Footer, und der Countdown zählt sekündlich herunter.
- Given `docker compose up --build`, when man `http://127.0.0.1:8086/gibtsnicht` und den Umschalter im Browser nutzt, then erscheint die gestaltete 404-Seite in der gewählten Sprache, ohne Konsolenfehler wegen CSP oder fehlender Assets.

## Implementation Notes

- **Unterbrochen 2026-12-11 (auf Wunsch Peter):** Umsetzungs-Subagent mitten in den Tests gestoppt. Stand ungeprüft und nicht committed: Vendor-Assets, Theme-/Komponenten-CSS, Layouts, Fragmente, Fehlerseiten, Start-/Rechtsseiten, `SprachKonfiguration`, `Sprache`, `SeitenModell`, `RechtlichesController`, Bundles, `application.yaml` vorhanden; begonnen: `SeitenIT`, Test-Template `admin-layout.html`. Fehlen: Test-Controller (403/500/Admin), `TemplateRegelnTest`, `BundleTest`, `./mvnw clean verify`. Fortsetzung: vorhandenen Stand prüfen und vervollständigen, nicht neu anfangen.

## Spec Change Log

- **2026-12-12, Peter nach Browser-Check:** Startseite entsprach nicht dem gewünschten Einstieg (Live-Platzhalter). Geändert: Intent-Approach, Schriften-Constraint, neuer Entscheid-Block (Platzhalter-Look für den ganzen Gästebereich, Startseite wie Platzhalter, Countdown vorgezogen aus 4.1), drei Countdown-Matrixzeilen, neue Tasks/AC. Vermiedener Zustand: App-Startseite im V1-Herbstlook mit brauner Karte. KEEP: gesamte Sprachlogik (`SprachKonfiguration`, `Sprache`, `SeitenModell` inkl. Review-Fixes), Bundles-Struktur, Fragment-Layouts, Fehlerseiten-Mechanik, Admin-Layout, Asset-Hashing/Cache, alle bestehenden Tests und das Triage-Log; pom-`argLine` mit `en_US`.

## Review Triage Log

| # | Quelle | Fund | Verdict | Route | Evidenz |
|---|--------|------|---------|-------|---------|
| 1 | verification-gap | Locale-Guards (`fallback-to-system-locale`, Zweig ohne Header) im IT nicht wirksam geprüft, weil Test-JVM de-CH | medium | patch | Gap vorverifiziert; failsafe ohne `argLine`/`user.language`, Prod-JVM (Alpine) nicht deutsch. |
| 2 | edge-case | `Accept-Language` vorhanden aber leer/`*`/unparsebar → `getLocales()` liefert JVM-Default (Prod: EN) | medium | patch | `browserSprache` prüft nur `== null`; Tomcat gibt ohne parsebare Sprache `Locale.getDefault()` zurück. |
| 3 | verification-gap, blind | `pfadOhneKontext` (Schutz gegen `//host`, `/\host`) ohne Test | medium | patch | Keine Referenz in `src/test`; Entfernen der Faltung bleibt grün. |
| 4 | verification-gap, blind | `cookiePfad` nur mit `/produktion` geprüft | low | patch | Keine Referenz in `src/test`; Unit-Test trivial. |
| 5 | blind | `aria-label` ersetzt sichtbares „FR“ durch „Français“ (WCAG 2.5.3) | low | patch | `fragmente.html` Sprachpille; Fix: `title` statt `aria-label`. |
| 6 | blind | `server.error.include-*` nicht explizit `never` | low | patch | Nur Boot-Defaults; Design Notes verlangen `never`; Fix ist reine Konfiguration. |
| 7 | blind | `/produktionX` würde Kontextpfad fälschlich kürzen | false | — | Tomcat ordnet `/produktionX` nicht dem Kontext `/produktion` zu; die App sieht solche URIs nie. |
| 8 | blind | Vendor-/Binärdateien fehlen im Diff | false | — | Bewusst aus dem Review-Diff ausgeschlossen; Dateien samt LICENSE/OFL liegen auf Platte. |
| 9 | blind | `role="button"` + `aria-pressed` auf Links | false | — | Frozen Intent verlangt `aria-pressed="true"` auf der aktiven Pille; Fix wäre Spec-Änderung. |
| 10 | blind, edge-case | Umschalter verwirft Query-String | low | reject | Heute keine Gästeseite mit Query; Fix fügt Logik hinzu. Bei Epic 3 (Token-Links) beachten. |
| 11 | blind | Kein `Vary`/`Cache-Control` auf HTML | low | reject | Dynamische Seiten ohne Validatoren, DSM-Proxy cached nicht; Spring Security (1.4) setzt `no-cache`. |
| 12 | blind | Sprach-Cookie ohne `Secure` | low | reject | Spec fordert HttpOnly/SameSite; lokal läuft http; Cookie nicht sensitiv. |
| 13 | blind | Fallback `error.html` zeigt 500-Text auch für 4xx | low | reject | Laut Task bewusst so; 405/400 für Gäste praktisch nicht erreichbar. |
| 14 | blind | Admin-Sidebar: aktiver Eintrag `disabled` + `aria-current`, kein `<nav>` | low | reject | Admin-Layout bis 1.4 nur Testseite; Einträge werden in 1.4/Folgestories aktiv. |
| 15 | blind | Datum viermal als Freitext | low | reject | Bewusst lokalisiert formatiert; feststehendes Datum, kein Drift zu erwarten. |
| 16 | blind | Kein `noindex`/`robots.txt` | false | — | Epic 4 plant eine öffentliche Homepage; Vorschau-Gate kommt in 1.5. |
| 17 | blind, edge-case | 365-Tage-Cache auch für ungehashte URLs | low | reject | Alle Templates/CSS referenzieren gehashte URLs; ungehashte nur bei Direktaufruf. |
| 18 | blind | CSP-Header fehlt | false | — | Frozen Never: Security-Header erst in 1.5. |
| 19 | edge-case | `X-Forwarded-Prefix` verdoppelt Pfad auf Fehlerseiten / Cookie-Pfad | low | reject | DSM/nginx setzen laut Architektur nur Proto/For; selbst gesendeter Header trifft nur die eigene Antwort. |
| 20 | edge-case | `;jsessionid` im URI landet in Umschalter-Links | low | reject | 1.3 hat keine Sessions; erst mit 1.4 relevant, nur wenn Client es selbst sendet. |
| 21 | edge-case | `aktuellerPfad` null bei Handlern ohne ControllerAdvice | false | — | Keine View-Controller vorhanden; Fehlerseiten laufen über `BasicErrorController` mit Advice. |
| 22 | edge-case | `leerzustand` mit null-`ziel` | false | — | Einziger Aufrufer übergibt `'/'`. |
| 23 | verification-gap | `hochzeit.ziel` nie mit anderem Wert als dem Default getestet | medium | patch | `@DefaultValue` = yaml = IT-Erwartung; kaputtes Binding bliebe grün. |
| 24 | verification-gap | Startfoto-Auslieferung ungetestet | low | patch | Kein Test holt `/img/jana-claudio-<hash>.jpg`; Fix analog `countdown.js`-Test. |
| 25 | verification-gap, blind, edge-case | `countdown.js`-Logik läuft in keinem Test | medium | defer | Kein JS-/Browser-Testsetup im Projekt; serverseitige Phase ist abgedeckt. |
| 26 | edge-case | Offene Seite wechselt am Tag nach Mitternacht nicht von „Heute…“ zu „Ja gesagt“ | low | patch | `tick()` beendet den Timer beim Ziel; Spec verlangt Textwechsel am Tag/danach. |
| 27 | blind, edge-case | Reduced motion: Sekunden-Kachel bis 60 s eingefroren | low | patch | Intervall 60 s, Sekundenfeld wird trotzdem gesetzt; Fix: Sekunden-Kachel ausblenden. |
| 28 | blind | DESIGN.md nur teilweise migriert, EXPERIENCE.md unverändert (Countdown-Band, offene Frage 7) | medium | patch | Reste mit Alice/Zilla/Pinyon und `guest-countdown-band`; Folgestories (Epic 4) lesen widersprüchliche Vorgaben. |
| 29 | blind | `width/height` des Startfotos vertauscht | false | — | Datei ist 1920×1280 (geprüft), Angabe stimmt. |
| 30 | verification-gap, blind | Footer-Datum statisch (`marke.datum`), Start-Datum aus Konfiguration | low | reject | Konfigurierbar ist laut 4.1 die Uhrzeit, nicht der Tag; Footer ist lokalisiert. |
| 31 | edge-case | Fehlendes `data-einheit` → TypeError | false | — | Markup liefert alle vier Felder fest. |
| 32 | edge-case | `hochzeit.ziel` mit Sekundenbruchteilen / in DST-Lücke | low | reject | 00:00 in Zürich nie in einer Lücke; Bruchteile unrealistische Konfiguration. |
| 33 | blind, edge-case | Start-Layout hängt an `:has()` | low | reject | Alle aktuellen Browser unterstützen `:has()`; Fallback bleibt nutzbar. |
| 34 | edge-case | Desktop 100svh-Raster bei grossem Zoom | low | reject | Wie Live-Platzhalter, `min-height` 640 px vorhanden. |
| 35 | edge-case | `StellbareUhr.withZone` verletzt Clock-Vertrag | low | reject | Nur Testcode, Tests laufen nicht parallel. |
| 36 | edge-case | `GET /` liegt in `StartController` statt `RechtlichesController` | false | — | Sinnvolle Trennung; Abweichung nur gegenüber Taskformulierung, kein Fehlverhalten. |
| 37 | blind | Kacheln zeigen „–“ bis JS läuft | low | reject | Spec: ohne JS ist das Datum lesbar; Kacheln sind nach < 1 s gefüllt. |
| 38 | blind | Kleine Labels/Eyebrow-Kontrast | low | reject | Werte aus dem gewünschten Platzhalter; Eyebrow-Kontrast in DESIGN.md als offen markiert, Peter informiert. |
| 39 | blind | Startfoto ohne `srcset`/WebP | low | reject | 351 KB wie Platzhalter; Bildoptimierung kommt mit Epic 7. |
| 40 | blind | Datumstest hängt an JDK-Locale-Daten | low | reject | Erwartete Formate sind gewollt; bei JDK-Änderung fällt der Test sichtbar. |
| 41 | blind | Fertig-Text läuft Einblend-Animation erneut | low | reject | Einmaliges Ereignis, rein kosmetisch. |

## Design Notes

- **Layout ohne Dialect:** `th:replace="~{common/layout-gast :: seite(~{::title}, ~{::main})}"` — kein zusätzliches Plugin, Fragmente reichen.
- **Asset-Hashing:** `spring.web.resources.chain.strategy.content.enabled=true` + `paths=/**`; Thymeleaf schreibt `@{/css/guest.css}` über `ResourceUrlEncodingFilter` (Boot-Autokonfiguration) auf `guest-<md5>.css` um. `url(...)` in CSS (Fonts) wird über `CssLinkResourceTransformer` ebenfalls versioniert.
- **Fehlerseiten:** Boot-`BasicErrorController` + `templates/error/<code>.html` reicht; `server.error.include-*` bleiben `never`. Die Fehlerseite sieht Locale und Umschalter, weil der Locale-Resolver auch im ERROR-Dispatch greift (im IT prüfen).
- **Admin-Bundle:** Admin-Oberfläche ist vorerst nur DE (EXPERIENCE.md offen 5); ein eigenes Bundle hält den Vier-Sprachen-Test für Gästetexte scharf, ohne Admin-Texte zu verdoppeln.
- **Fehlertexte (Vorschlag DE):** 404 „Diese Seite gibt es nicht. Vielleicht hat sich ein Tippfehler eingeschlichen.“; 403 „Diese Seite ist für euch nicht freigeschaltet.“; 500 „Da ist etwas schiefgelaufen. Versucht es bitte in ein paar Minuten nochmals.“

## Verification

**Commands:**
- `./mvnw clean verify` -- expected: BUILD SUCCESS, neue Tests grün, Coverage ≥ 80 %.
- `git grep -nE "https?://" -- src/main/resources/templates src/main/resources/static/css` -- expected: keine Treffer.

**Manual checks (if no CLI):**
- `docker compose up --build -d`, Browser `http://127.0.0.1:8086/`, `/gibtsnicht`, `/datenschutz`: Design wie Prototyp V1 (Schriften, Farben), Umschalter wechselt und bleibt nach Reload; DevTools-Netzwerk zeigt nur `127.0.0.1`.
