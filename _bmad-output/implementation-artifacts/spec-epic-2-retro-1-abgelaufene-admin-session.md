---
title: 'Abgelaufene Session: Formular-POST im Admin- und Gästebereich führt zum Login statt 403'
type: 'bugfix'
created: '2026-12-20'
status: 'ready-for-dev'
route: 'dispatch'
review_loop_iteration: 0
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
- [ ] `common/SicherheitsKonfiguration.java` -- `zielFuer`: `/admin`, `/admin/…`, `/gast/…` → `/login?abgelaufen`. Geprüftes Referer-Ziel (normalisierter Pfad ohne `..`, ohne Query-Pflicht) als Session-Attribut merken; `ZielNachRolle` nutzt es, wenn vorhanden, und entfernt es danach. Gespeicherte Requests (`SavedRequest`) haben Vorrang. -- Kern des Fixes.
- [ ] `common/LoginController.java`, `templates/login.html`, `messages*.properties` (4 Sprachen) -- Hinweis `login.abgelaufen` anzeigen, nicht zusammen mit `fehler`.
- [ ] `src/test/java/ch/janaclaudio/hochzeit/common/AbgelaufeneSessionIT.java` (neu, echtes HTTP, MariaDB, Kontextpfad `/produktion`, analog `LoginIT`) -- alle Matrix-Zeilen: Admin einloggen, Token holen, Session-Cookie weglassen. Danach POST auf Gast-Formular, Sperren und Import-Upload (multipart) sowie `/import/uebernehmen`. Prüfen: 302 auf `/login?abgelaufen`, Gast unverändert, Hinweis auf der Login-Seite. Re-Login landet auf der Referer-Seite, ein fremder Referer landet auf `/admin`. Negativfälle 403. Ein Unit-Test für die Referer-Prüfung ist zulässig.

**Acceptance Criteria:**
- Given ein Admin mit abgelaufener Session, when er ein Admin-Formular absendet, then landet er auf der Login-Seite, und es wurde nichts geändert.
- Given ein Re-Login danach, when er sich anmeldet, then landet er auf der Seite mit dem Formular (geprüfter Referer), sonst auf `/admin`.
- Given `./mvnw clean verify`, then alle Tests grün, JaCoCo ≥ 80 %, ArchUnit grün.

## Implementation Notes

## Spec Change Log

## Review Triage Log

## Verification

**Commands:**
- `./mvnw clean verify` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- Lokal: als Admin einloggen, Gast-Formular öffnen, Cookie `JSESSIONID` im Browser löschen, speichern → Login-Seite statt 403.
