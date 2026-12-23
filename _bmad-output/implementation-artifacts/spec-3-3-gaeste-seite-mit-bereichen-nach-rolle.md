---
title: 'Story 3.3: Gäste-Seite mit Bereichen nach Rolle'
type: 'feature'
created: '2026-12-23'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '300ec6060ddbea5124b328185704249db89db737'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** `/gast` zeigt allen Angemeldeten dieselbe Begrüssungskarte. Gäste sehen nicht, wozu sie eingeladen sind, es gibt keine zentrale Prüfung pro Bereich, und die „Gästeansicht“ des Admins führt auf die Homepage.

**Approach:** Ein zentraler Berechtigungs-Service entscheidet pro Bereich (Apéro, Hochzeit, Ferien, Wünsche) anhand der Rollen. `/gast` wird zum One-Pager mit Navigation und Gerüst-Sektionen nur für die eigenen Bereiche. `/gast/{bereich}` springt zur Sektion oder antwortet mit 403.

**Entscheide (Planung):**
- Genau vier Bereiche: `apero`, `hochzeit`, `ferien`, `wunschliste` (URL-Segment = Anker-ID). „Brautpaar“ folgt mit Story 4.2, „Rückmeldung“ mit Story 5.2.
- `/gast/hochzeit` ist keine eigene Seite: mit Rolle 302 auf `/gast#hochzeit`, ohne Rolle 403, unbekanntes Segment 404.
- Es gibt noch keinen API-Pfad je Bereich. Spätere API-Routen nutzen denselben Service.
- Ohne jede Rolle (Peter): Begrüssung plus „Für euch ist noch kein Bereich freigeschaltet. Meldet euch bei uns, wenn ihr das nicht erwartet.“ Wer nur WUNSCHLISTE hat, sieht den Bereich Wünsche.
- Navigation (Peter): schlichte elfenbeinfarbene Leiste, immer sichtbar. Animation und Markierung des aktiven Bereichs folgen mit dem Hero in Story 4.2.
- Gerüst-Sektion (Peter): Überschrift plus „Hier findet ihr bald mehr.“

## Boundaries & Constraints

**Always:**
- Nur der Berechtigungs-Service bildet Rollen auf Bereiche ab. Controller, Template-Modell und `@PreAuthorize` im Service nutzen ihn. Der Admin kommt über die `RoleHierarchy` hinein, nicht über eine Sonderregel.
- Bereiche ohne Rolle stehen weder als Navigationspunkt noch als Sektion im HTML.
- Navigation auf `/gast`: Marke, eigene Bereiche, für den Admin zusätzlich „Admin“ (→ `/admin`), Sprachumschalter, Abmelden (POST mit CSRF). Unter 992 px Hamburger-Menü, das nach dem Tippen auf einen Bereich schliesst. Tippziele mindestens 44 px, per Tastatur bedienbar, Sprungziele nicht von der Navigation verdeckt.
- Weiches Scrollen nur ohne `prefers-reduced-motion`.
- Der Admin sieht auf `/gast` alle Bereiche und eine dezente Leiste „Du siehst die Seite wie ein Gast mit allen Rollen.“
- Die 403-Seite heisst „Kein Zugriff“. Angemeldete bekommen den Knopf „Zur Gäste-Seite“ (`/gast`), alle anderen „Zur Homepage“.
- Gast-Texte in allen vier Sprachen, Ton „ihr“, Schweizer Schreibweise; Admin-Texte nur DE in `admin.properties`.

**Never:**
- Keine Inhalte der Sektionen, kein Hero, kein Countdown (Epic 4–7). Keine Migration.
- Keine Navbar-Animation, kein Scrollspy (Story 4.2).
- Kein Inline-Script oder -Style, keine Farbwerte ausserhalb von `theme-guest.css`.
- `GaesteSeitenIT` nicht erweitern.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Teil-Rollen | APERO + WUNSCHLISTE, `GET /gast` | Navigation und Sektionen nur Apéro und Wünsche; kein Hinweis auf Hochzeit/Ferien im HTML | – |
| Ohne Rolle | Konto ohne Rolle, `GET /gast` | 200, Begrüssung und Hinweis, keine Bereiche in Navigation und HTML | – |
| Direktaufruf mit Rolle | HOCHZEIT, `GET /gast/hochzeit` | 302 auf `/gast#hochzeit` inkl. Kontextpfad | – |
| Direktaufruf ohne Rolle | APERO, `GET /gast/hochzeit` | 403 „Kein Zugriff“, Knopf „Zur Gäste-Seite“ | – |
| Unbekannter Bereich | angemeldet, `GET /gast/irgendwas` | 404 | – |
| Anonym | `GET /gast/hochzeit` | Login, danach Sprung zum Bereich | – |
| Admin | `GET /gast` | alle vier Bereiche, Link „Admin“, Leiste | – |

</frozen-after-approval>

## Code Map

- `common/Rolle.java`, `common/Anlass.java` -- vorhandene Enums. Neu in `common`: Enum `Bereich` (Rolle, Pfad) und Service `Berechtigung` (Bean-Name `berechtigung`), weil alle Fachbereiche ihn brauchen und `common` keinen Fachbereich importieren darf (ArchitekturTest).
- `common/SicherheitsKonfiguration.java` -- Bean `RoleHierarchy` wiederverwenden. `/gast/**` verlangt schon eine Anmeldung, die URL-Regeln bleiben. `@EnableMethodSecurity` ist aktiv; eine `AccessDeniedException` aus dem Service ergibt über `AbgelaufenesFormular` die 403-Seite.
- `inhalte/web/GastController.java` -- `GET /gast`, neu `GET /gast/{bereich}`. Neuer Service in `inhalte/service` mit `@PreAuthorize("@berechtigung.darf(#bereich)")`.
- `templates/gast/start.html` -- wird ersetzt. `LinkSeitenIT` l.214-222 erwartet Titel „Willkommen · Jana & Claudio“, `>Willkommen</h1>`, `>Jana &amp; Claudio</p>`, Logout-Formular und `>Abmelden</button>`.
- `templates/common/layout-gast.html` -- Kopf `gast-kopf` (Marke, Sprachumschalter); auf `/gast` tritt die Navigation an seine Stelle. Die übrigen Seiten bleiben gleich. Footer mit Abmelden bleibt.
- `templates/common/fragmente.html` -- `sprachumschalter`, `ornament`, `fehlerkarte(titel, text)` (fester Knopf auf `/`; auch von 404, 500, `link/*` genutzt, dort unverändert).
- `templates/error/403.html`; `sec:authorize` funktioniert auf Fehlerseiten bereits (Footer).
- `templates/common/layout-admin.html` l.40, `templates/admin/platzhalter.html` l.11, Testkopie `src/test/resources/templates/test/admin-layout.html` -- „Gästeansicht“ von `/` auf `/gast`.
- `static/css/guest.css`, `theme-guest.css` -- nur `var(--guest-*)`; `--guest-nav-size/-spacing` existieren. Bootstrap setzt `scroll-behavior: smooth` bereits nur ohne reduced motion, kein eigenes Scroll-Skript.
- `static/js/` -- neu kleines Skript zum Schliessen des Menüs (Bootstrap Collapse), Muster `countdown.js`.
- `messages*.properties` -- `fehler.403.titel` „Kein Zugang“ → „Kein Zugriff“; neue Keys. `BundleTest` prüft alle vier Sprachen.
- Tests: `common/RollenmatrixIT.java` (`ROUTEN`, `Zugriff`, `gastUndApiNurEingeloggt` bleibt gültig), `common/Browser.java`, `testbasis/MariaDbKontext`, `testbasis/Testdaten`; Muster `zugang/LinkSeitenIT.java`.

## Tasks & Acceptance

**Execution:**
- [x] `common/Bereich.java`, `common/Berechtigung.java` -- Bereich, `darf(Bereich)`, sichtbare Bereiche des angemeldeten Kontos in fester Reihenfolge -- eine Quelle für alle Prüfungen.
- [x] `inhalte/service/` + `GastController.java` -- `/gast` mit Bereichen, `/gast/{bereich}` mit 302/403/404.
- [x] `layout-gast.html`, `fragmente.html`, `gast/start.html`, CSS, JS -- Navigation, Sektionen, Admin-Leiste.
- [x] `error/403.html`, Admin-Templates, `messages*.properties`, `admin.properties` -- 403-Knopf, Ziel der Gästeansicht, Texte.
- [x] `RollenmatrixIT` -- `GET /gast/{bereich}` für jeden Bereich × jede Rolle, ohne Rolle, anonym und als Admin.
- [x] Tests -- Unit-Test `Berechtigung`; Seiten-IT in `inhalte` über echtes HTTP unter `/produktion` für alle Matrix-Zeilen, FR-Texte und den direkten Service-Aufruf ohne Rolle (`AccessDeniedException`).

**Acceptance Criteria:**
- Given ein neuer Wert in `Rolle` oder `Bereich`, when der Rollenmatrix-Test läuft, then prüft er ihn ohne Anpassung mit.
- Given der Admin auf einer Admin-Seite, when er „Gästeansicht“ wählt, then landet er auf `/gast` und kommt über „Admin“ zurück.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests grün, JaCoCo liegt bei mindestens 80 % und ArchUnit ist grün.

## Implementation Notes

- Unter 992 px liegt das Menü über dem Inhalt, damit das Schliessen das Sprungziel nicht verschiebt.
- `fehlerkarte-mit-ziel` ist die allgemeine Fehlerkarte; `fehlerkarte` ruft sie mit „Zur Homepage“ auf.
- FR/IT/EN-Texte sind neu formuliert und noch nicht gegengelesen.
- `./mvnw clean verify` nach den Review-Korrekturen: 439 Tests, 0 Fehler, 0 übersprungen.
- Nach dem Browser-Check (2026-12-23): Die Gäste-Seite erschien in der Browser- statt in der Profilsprache. Neu gilt nach dem Einlösen des Links die Sprache der Link-Seite, und der Login übernimmt die Profilsprache, solange kein Sprach-Cookie besteht (AR-23). Danach 441 Tests grün.

## Spec Change Log

## Review Triage Log

| # | Quelle | Ort | Befund | Verdikt | Route | Beleg |
|---|--------|-----|--------|---------|-------|-------|
| 1 | blind, edge | `fragmente.html` / `gast-navigation.js` | Ohne JavaScript öffnet das mobile Menü nicht; Kommentar im Skript behauptet das Gegenteil | low | patch | Stimmt unter 992 px. Behoben wird nur der falsche Kommentar; ein No-JS-Menü wäre zusätzliche Komplexität, Sektionen und Footer-Abmelden bleiben erreichbar. |
| 2 | blind, edge | `gast-navigation.js` | Offenes Menü schliesst weder mit Escape noch beim Tippen daneben | low | patch | Kein Handler vorhanden, das Menü verdeckt den Inhalt; auf dem Handy alltäglich. Kleine Ergänzung im bestehenden Skript. |
| 3 | blind | `error/403.html` | Admin mit 403 landet auf der Gäste-Seite statt im Admin | low | reject | So festgelegt: „Angemeldete bekommen den Knopf Zur Gäste-Seite“. Der Admin kommt von dort über „Admin“ zurück. |
| 4 | blind | `error/404.html` | 404 unter `/gast/…` führt zur Homepage, 403 zur Gäste-Seite | low | reject | Nur bei vertippter Adresse; 404 soll laut Spec unverändert bleiben. |
| 5 | blind | `gast/start.html` | Begrüssungstext und Hinweis ohne Rolle wirken widersprüchlich | low | reject | Entscheid Peter: Begrüssung plus Hinweis. „bald“ und „noch kein Bereich“ schliessen sich nicht aus. |
| 6 | blind, edge | `sprachumschalter` | Sprachwechsel verliert den Anker (`#ferien`) | low | reject | Stimmt, aber die Seite ist mit den Gerüsten kurz, und ein Tipp führt zurück; bräuchte ein weiteres Skript. |
| 7 | blind | `GastSeite.anker` | `@PreAuthorize` sitzt auf einem Getter, spätere Inhalte sind nicht erzwungen geprüft | false | reject | Heute gibt es keine geschützten Inhalte; `/gast` rendert nur `sichtbareBereiche()`. AR-17 und das Javadoc von `Berechtigung` geben die Regel für spätere Services vor. |
| 8 | blind | `GastSeite.bereiche` | `isAuthenticated()` ohne eigenen Test | low | reject | Ohne die Annotation bliebe die Liste für Anonyme leer (`BerechtigungTest`), `/gast` schützt die URL-Regel (Rollenmatrix). |
| 9 | blind | `GastSeitenIT` Logout-Muster | `\|` auf oberster Ebene, die zweite Alternative prüft Methode und Aktion nicht | low | patch | Nachgelesen, stimmt; direkte Korrektur. |
| 10 | blind | `GastSeitenIT` Sprachen | EN/IT-Beschriftungen nur auf Anzahl und `??` geprüft | low | reject | Der Test würde nur die Message-Datei wiederholen; Schlüssel prüft `BundleTest`, die Texte liest ein Mensch gegen. |
| 11 | blind | JS/CSS | Schliessen, Tippziele, Versatz ohne automatischen Test; Breite um 992 px knapp | gap | defer | Kein Browser-Testsetup im Projekt; vom Umsetzer im Browser geprüft (390/992/1200 px). Breite reicht für 4.2/5.2 nicht, siehe deferred-work. |
| 12 | blind | `start.html`, `Berechtigung` | Klasse `gast-seite` ungenutzt; `ROLE_` mehrfach | low | patch | Klasse ohne Regel, wird gelöscht. `ROLE_` ist die feste Spring-Konvention, bleibt. |
| 13 | verif | `fragmente.html` Hamburger | Kein Test prüft, dass Knopf und Menü zusammengehören | gap | patch | Vorgeprüft: Umbenennen der ID bricht keinen Test, das Handy-Menü wäre tot. |
| 14 | verif | `gast-navigation.js`, `scroll-padding-top` | Schliessen nach Tippen und sichtbares Sprungziel ohne automatischen Test | gap | defer | Vorgeprüft; gleiche Ursache wie die JS/CSS-Zeile oben. Abgedeckt durch den Browser-Check. |

## Verification

**Commands:**
- `./mvnw clean verify` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- `docker compose up --build -d`: als Gast mit zwei Rollen `/gast` am Handy-Format öffnen, Menü antippen → scrollt, Menü schliesst, Überschrift sichtbar. Fremden Bereich direkt aufrufen → „Kein Zugriff“. Als Admin über „Gästeansicht“ hin und über „Admin“ zurück.
