---
title: 'Abgelaufene Session: Formular-POST im Admin- und Gästebereich führt zum Login statt 403'
type: 'bugfix'
created: '2026-12-20'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '8cf050ac2a9be2a17bd53e7ba565372460c7e145'
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Läuft die Session eines Admins ab, liefert jedes Absenden eines Admin-Formulars (Gast speichern, Sperren/Reaktivieren/Löschen bestätigen, Import hochladen, Import übernehmen) die nackte 403-Seite „nicht freigeschaltet“. Grund: Das alte CSRF-Token passt zu keiner Session mehr (`MissingCsrfTokenException`). `AbgelaufenesFormular.zielFuer` leitet nur `/login`, `/logout` und `/vorschau` weiter (Retro Epic 2, X1, Action item 1).

**Approach:** `AbgelaufenesFormular` leitet einen POST mit `_csrf`-Parameter und fehlendem Token-Gegenstück auch unter `/admin/**` und `/gast/**` auf `/login?abgelaufen` weiter, statt 403 zu liefern. Ein IT über echtes HTTP hält das für die Admin-Formulare fest.

**Entscheide (Peter, 2026-12-20):**
1. **Hinweis anzeigen:** `/login?abgelaufen` zeigt „Eure Sitzung ist abgelaufen. Bitte meldet euch neu an.“ (DE/FR/IT/EN, `role="status"`, gleich gestaltet wie „abgemeldet“).
2. **Zurück auf die Formularseite:** Nach dem erneuten Login geht es auf die Seite, auf der das Formular stand. Sie wird aus dem `Referer` genommen und geprüft: gleicher Host, Pfad unter Kontextpfad + `/admin` bzw. `/gast`. Ein ADMINISTRATOR landet ohne gültiges Ziel auf `/admin`, alle anderen auf `/`. Ein `/admin`-Ziel gilt nur für einen ADMINISTRATOR; ein anderes Konto landet dann auf `/`. Die eingegebenen Daten sind weg, eine Import-Datei muss neu hochgeladen werden.

## Boundaries & Constraints

**Always:**
- Weiterleitung nur bei `MissingCsrfTokenException` + POST + vorhandenem `_csrf`-Parameter (wie bisher). Ein falsches Token in einer gültigen Session (`InvalidCsrfTokenException`) und ein POST ohne `_csrf` bleiben 403.
- Die POST-Aktion selbst läuft nie aus. Nichts wird gespeichert, gesperrt, gelöscht oder importiert.
- Die bestehenden Ziele bleiben: `/login`, `/logout` und `/vorschau`.
- Das gilt auch für den multipart-Upload `POST /admin/gaeste/import`.

**Never:**
- Kein Weiterleiten unter `/api/**` (bleibt 403) und auf öffentlichen Pfaden (z. B. `/datenschutz` bleibt 403, wie im bestehenden `LoginIT`).
- CSRF-Schutz nicht lockern. Kein Wiederholen des POST nach dem Login.
- Kein offener Redirect: Ein Ziel nach dem Login (falls gewählt) nur als Pfad innerhalb der App, nie aus einem fremden Host.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Admin-POST, Session weg | `POST /admin/gaeste/42/sperren` mit altem `_csrf`, kein/ungültiges Session-Cookie, Referer `/produktion/admin/gaeste/42/sperren` | 302 → `/login?abgelaufen`, Gast nicht gesperrt; Re-Login → 302 auf `/produktion/admin/gaeste/42/sperren` | – |
| Import-Upload, Session weg | multipart `POST /admin/gaeste/import` mit `_csrf` | 302 → `/login?abgelaufen`, kein Import | – |
| Gast-POST, Session weg | `POST /gast/irgendwas` mit `_csrf` | 302 → `/login?abgelaufen` | – |
| Referer fremd/fehlt | Referer `https://boese.example/admin`, `/produktion/datenschutz`, `/produktion/admin/../login` o. ä. oder keiner | 302 → `/login?abgelaufen`; Re-Login Admin → `/admin` | Ziel verworfen |
| Login-Seite | `/login?abgelaufen` (bzw. mit `fehler`) | Hinweis sichtbar; bei `fehler` nur Fehler, kein Hinweis | – |
| Ohne Token | `POST /admin/gaeste/neu` ohne `_csrf`, ohne Session | 403 | Standard |
| Falsches Token, Session gültig | eingeloggter Admin, `_csrf=falsch` | 403 | Standard |
| API | `POST /api/x` mit altem `_csrf` | 403 | Standard |
| Öffentlich | `POST /datenschutz` mit altem `_csrf` | 403 | Standard |

</frozen-after-approval>

## Code Map

- `src/main/java/ch/janaclaudio/hochzeit/common/SicherheitsKonfiguration.java:139-173` -- `AbgelaufenesFormular` / `zielFuer`. Hier die Präfixe `/admin/` (inkl. `/admin`) und `/gast/` ergänzen. Das Javadoc anpassen. `ZielNachRolle` (179-190): Ziel aus einem Session-Attribut, wenn vorhanden. Die Session-ID wechselt beim Login per `changeSessionId`, die Attribute bleiben dabei.
- `src/main/java/ch/janaclaudio/hochzeit/common/LoginController.java` -- Parameter `abgelaufen` → Model `abgelaufen` (nicht zusammen mit `fehler`).
- `src/main/resources/templates/login.html:15` -- Vorlage für den Hinweis (`gast-login__hinweis`).
- `src/main/resources/messages*.properties` (4 Sprachen, Zeile ~43) -- Key `login.abgelaufen`.
- `src/test/java/ch/janaclaudio/hochzeit/common/LoginIT.java:160-178` -- bestehender Test `abgelaufeneSessionFuehrtZurueckZumLogin` mit Helfern `get/post/csrf/ort/login`. Die Assertion `POST /datenschutz → 403` muss bleiben.
- `src/test/java/ch/janaclaudio/hochzeit/common/RollenmatrixIT.java` -- nicht ändern. Anonym ohne `_csrf` → `/login` läuft dort über MockMvc und bleibt gültig.
- `UploadGrenzeFilter` -- parst multipart nur für eingeloggte Benutzer, nicht ändern. Für Anonyme liest `request.getParameter("_csrf")` den multipart-Teil über die Servlet-Multipart-Config.

## Tasks & Acceptance

**Execution:**
- [x] `common/SicherheitsKonfiguration.java` -- `zielFuer`: `/admin`, `/admin/…`, `/gast/…` → `/login?abgelaufen`. Geprüftes Referer-Ziel (normalisierter Pfad ohne `..`, ohne Query-Pflicht) als Session-Attribut merken; `ZielNachRolle` nutzt es, wenn vorhanden, und entfernt es danach. Gespeicherte Requests (`SavedRequest`) haben Vorrang. -- Kern des Fixes.
- [x] `common/LoginController.java`, `templates/login.html`, `messages*.properties` (4 Sprachen) -- Hinweis `login.abgelaufen` anzeigen, nicht zusammen mit `fehler`.
- [x] `src/test/java/ch/janaclaudio/hochzeit/common/AbgelaufeneSessionIT.java` (neu, echtes HTTP, MariaDB, Kontextpfad `/produktion`, analog `LoginIT`) -- alle Matrix-Zeilen: Admin einloggen, Token holen, Session-Cookie weglassen. Danach POST auf Gast-Formular, Sperren und Import-Upload (multipart) sowie `/import/uebernehmen`. Prüfen: 302 auf `/login?abgelaufen`, Gast unverändert, Hinweis auf der Login-Seite. Re-Login landet auf der Referer-Seite, ein fremder Referer landet auf `/admin`. Negativfälle 403. Ein Unit-Test für die Referer-Prüfung ist zulässig.

**Acceptance Criteria:**
- Given ein Admin mit abgelaufener Session, when er ein Admin-Formular absendet, then landet er auf der Login-Seite, und es wurde nichts geändert.
- Given ein Re-Login danach, when er sich anmeldet, then landet er auf der Seite mit dem Formular (geprüfter Referer), sonst auf `/admin`.
- Given `./mvnw clean verify`, then alle Tests grün, JaCoCo ≥ 80 %, ArchUnit grün.

## Implementation Notes

- `zielFuer` leitet `/admin`, `/admin/…`, `/gast` und `/gast/…` auf `/login?abgelaufen` (auch `/gast` selbst, analog `/admin`; Spring matcht `/gast/**` ebenfalls darauf).
- Referer-Pruefung (`AbgelaufenesFormular.gepruefterReferer`): Schema http/https, ohne User-Info, Host = `request.getServerName()` (Port wird nicht verglichen), Pfad beginnt mit Kontextpfad + `/`, Rest nur `(/[A-Za-z0-9._~-]+)+` (damit keine kodierten Zeichen, kein `;`, keine leeren Segmente), keine `.`/`..`-Segmente, unter `/admin` bzw. `/gast`. Query und Fragment werden verworfen ("ohne Query-Pflicht" als "Pfad genuegt" gelesen).
- Das Ziel steht als Session-Attribut `ZIEL_NACH_LOGIN` in der (ggf. neu angelegten) Session; ohne gueltigen Referer wird ein altes Attribut entfernt. `ZielNachRolle.onAuthenticationSuccess` nimmt es immer aus der Session (auch wenn ein `SavedRequest` Vorrang hat) und reicht es per Request-Attribut an `determineTargetUrl`.
- Beobachtung: Direkt nach einem Login steht noch kein CSRF-Token in der Session (Spring erzeugt es erst beim naechsten Rendern). Ein POST mit altem Token in diesem Zustand ist `MissingCsrfTokenException` und fuehrt jetzt ebenfalls zu `/login?abgelaufen` statt 403 (harmlos, Aktion laeuft nicht). Der IT laedt fuer den Fall "falsches Token, Session gueltig" deshalb erst eine Formularseite.
- Neu: `AbgelaufenesFormularTest` (Unit, Referer-Pruefung und `ZielNachRolle`), `AbgelaufeneSessionIT` (echtes HTTP, MariaDB, `/produktion`).

## Spec Change Log

## Review Triage Log

Review-Runde 1 (Blind Hunter, Edge Case Hunter, Verification Gap):

| # | Quelle | Befund | Verdikt | Route | Begründung |
|---|--------|--------|---------|-------|------------|
| 1 | VG, Blind | Pfadgrenze von `zielFuer` (`/administrator`, `/gastx`) ungetestet | low | patch | Stimmt: Kein Test fällt bei `startsWith` statt `imBereich`. Behoben mit einer 403-Assertion im IT. |
| 2 | VG, Blind | `@WithMockUser` am IT wirkt bei echtem HTTP nicht | false | reject | Die Annotation ist nötig. `@BeforeEach` ruft `GaesteVerwaltung.erfassen` direkt auf, und der Dienst ist `@PreAuthorize("hasRole('ADMINISTRATOR')")`. Ein Kommentar dazu ist ergänzt. |
| 3 | Edge, Blind | `/login?abgemeldet&abgelaufen` zeigt zwei Hinweise | low | patch | Stimmt: `LoginController` schliesst sich nicht aus. Behebung ist eine Bedingung. |
| 4 | Blind | Unit-Test für gültige Referer prüft nur die Form | low | patch | Stimmt: Ein falscher Pfad wie `/x` bestünde. Jetzt mit exakten Erwartungen. |
| 5 | Blind | Javadoc „läuft nie aus“ missverständlich; verworfene Query nicht dokumentiert | low | patch | Stimmt. Formulierung korrigiert. |
| 6 | Blind | Abgelaufene Session plus neue Session mit Token (zweiter Tab) gibt weiter 403 | low | reject | Das ist `InvalidCsrfTokenException`, die laut Intent (Always) bewusst 403 bleibt. |
| 7 | Blind, Edge | Gemerktes Ziel bleibt in der Session, wenn später über `/login` ohne `abgelaufen` angemeldet wird | low | reject | Das Ziel ist geprüft (eigener Host, `/admin` nur für Admin). Der Fall ist selten. Eine Korrektur müsste `?fehler` ausnehmen und bräuchte dafür einen zusätzlichen Zweig. |
| 8 | Edge | Eingeloggte Session ohne Token, POST mit altem Token → `/login?abgelaufen` statt 403 | low | reject | Nichts wird ausgeführt, der Fall ist selten (schon in den Implementation Notes). Eine Korrektur bräuchte eine Prüfung auf Anmeldung im Handler. |
| 9 | Edge | Zu grosser Upload mit abgelaufener Session → 413 statt Login | low | reject | `UploadGrenzeFilter` greift ohne Login nicht. Diesen Weg gab es schon vorher, der Fall ist selten, und eine Korrektur bräuchte einen Zweig im Filter. |
| 10 | Edge | Referer auf reine POST-Adresse → nach dem Login 404/405 | false | reject | Jede Admin-POST-Adresse hat eine GET-Seite (`GaesteController`, `GaesteImportController`). Unter `/gast` gibt es noch keine Seiten. |
| 11 | Blind | Host-Vergleich ohne Port; Proxy-Header | false | reject | Als Ziel wird nur der Pfad innerhalb der eigenen App übernommen. Ein anderer Port auf demselben Host kann deshalb nicht auf eine fremde Seite führen. TLS läuft in der App, der Host-Header bleibt erhalten. |
| 12 | Blind | `/gast/**`-Ziel ohne Prüfung der Rolle | low | reject | Unter `/gast` gibt es noch keine rollenbezogenen Seiten. Schlimmstenfalls folgt die normale 403-Seite der Rollenprüfung. |
| 13 | Blind | Test-Konto `hochzeitsgast@example.ch` bleibt nach dem Test liegen | false | reject | `Testdaten.leereGaeste` löscht alle Konten ausser dem Admin. |
| 14 | Blind | `uebernehmen`-„ohne Wirkung“ ist leer geprüft | low | reject | Die Vorschau liegt in der alten Session und ist nie erreichbar. Entscheidend ist der 302 vor dem Controller, und der ist geprüft. |
| 15 | Blind | Test-Strings spröde (HTML, vier Sprachen) | low | reject | Stil wie im bestehenden `LoginIT`. Er fängt genau die Änderungen am Text ab, die er soll. |
| 16 | Blind | Weitere Grenztests (Gast mit falschem Token, anonyme Session ohne Anmeldung) | low | reject | Das deckt dieselbe Logik ab, die schon getestet ist. Kein konkreter Fehler. |
| 17 | Blind | Diff ohne Spec- und Sprint-Status-Änderung | false | reject | Die Spec ist bewusst nicht im Code-Diff. Den Sprint-Status nachzuführen ist Sache des Abschlusses. |

## Verification

**Commands:**
- `./mvnw clean verify` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- Lokal: als Admin einloggen, Gast-Formular öffnen, Cookie `JSESSIONID` im Browser löschen, speichern → Login-Seite statt 403.
