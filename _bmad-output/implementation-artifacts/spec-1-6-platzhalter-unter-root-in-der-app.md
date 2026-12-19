---
title: 'Story 1.6: Platzhalter unter / in der App'
type: 'feature'
created: '2026-12-19'
status: 'done'
baseline_commit: '043dc88a337903c43183f97e841767501ba218c4'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-1-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Unter `https://janaundclaudio.andreses.ch:8086/` antwortet heute nichts, weil die App nur ihren Kontextpfad `/produktion` bedient; der Platzhalter läuft separat auf 8085. FR-45 verlangt den Platzhalter unter `/` derselben Adresse. Zudem führt eine abgelaufene Session beim Absenden des Vorschau-Formulars auf die 403-Seite statt zurück aufs Formular (Retro Epic 1, F1).

**Approach:** Ist der Kontextpfad nicht `/`, bekommt der eingebettete Tomcat einen zweiten, rein statischen Kontext auf `/` mit einem kleinen Servlet, das den unveränderten Platzhalter aus `platzhalter/` ausliefert. `AbgelaufenesFormular` kennt zusätzlich `/vorschau`.

## Boundaries & Constraints

**Always:**
- Platzhalter-Bereich nur bei Kontextpfad ≠ `/`; bei `/` existiert er nicht (Go-live ohne Code-Änderung, FR-48).
- Inhalt 1:1 aus `platzhalter/index.html` und `platzhalter/img/` (eine Quelle, beim Build in den Classpath übernommen, keine Kopie im Repo).
- Pfad existiert als Datei → diese Datei; sonst → `index.html` (wie nginx `try_files $uri /index.html`). Nur GET/HEAD; andere Methoden → 405 ohne Body-Details.
- Header wie nginx: `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, kein `Server`; `index.html` `Cache-Control: no-cache`, Bilder `max-age=604800`; korrekter `Content-Type` (`text/html;charset=UTF-8`, `image/jpeg`).
- Kein Spring, kein Gate, keine Session, kein Cookie im Platzhalter-Kontext.
- `/produktion` und alles darunter beantwortet weiterhin nur die App; TLS gilt über denselben Connector auch für `/`.
- Abgelaufene Session + POST `/vorschau` mit CSRF-Parameter → Redirect auf `/vorschau` (wie `/login`).

**Never:** keine Änderung an Dateien unter `platzhalter/`; keine strikte CSP für den Platzhalter; kein Reverse-Proxy, kein nginx; kein HSTS; `platzhalter/*.tar` nie ins Image oder den Build-Kontext; `platzhalter/compose.yaml` und der 8085-Container bleiben unberührt.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Startseite | Kontext `/produktion`, GET `/` | 200, Platzhalter-HTML, Header wie oben, kein `Set-Cookie` | N/A |
| Bild | GET `/img/jana-claudio.jpg` | 200, `image/jpeg`, 7 Tage Cache | N/A |
| Unbekannt | GET `/irgendwas/tief` | 200, Platzhalter-HTML | N/A |
| App | GET `/produktion/` (Gate an) | Redirect auf `/produktion/vorschau` | N/A |
| Präfix-Falle | GET `/produktionX` | Platzhalter (nicht App) | N/A |
| Methode | POST `/` | 405 | kein Stacktrace, kein Server-Info |
| Go-live | Kontext `/`, GET `/irgendwas` | 404-Seite der App, kein Platzhalter | N/A |
| F1 | Kontext `/produktion`, Session abgelaufen, POST `/produktion/vorschau` mit `_csrf` | Redirect auf `/produktion/vorschau` | statt 403 |

</frozen-after-approval>

## Code Map

- `pom.xml` -- `<resources>` ergänzen: Standard `src/main/resources` behalten, zusätzlich `${project.basedir}/platzhalter` mit `includes` `index.html`, `img/**` nach `targetPath` `platzhalter` (kein Filtering). Damit haben Tests und Image dieselben Dateien.
- `.dockerignore` -- Whitelist um `!platzhalter/index.html` und `!platzhalter/img/` erweitern (Tars bleiben draussen).
- `Dockerfile` -- Build-Stage: `COPY platzhalter/index.html platzhalter/` und `COPY platzhalter/img/ platzhalter/img/` vor dem Maven-Build (Zeile 8–10).
- `common/` neu: `PlatzhalterKonfiguration` (Bean nur wenn `server.servlet.context-path` nicht leer/`/`; fügt per eigenem `TomcatServletWebServerFactory`-Subtyp bzw. passendem Hook in `getTomcatWebServer(Tomcat)` einen Kontext `""` hinzu, Cookies aus) und `PlatzhalterServlet` (reines `HttpServlet`, liest `platzhalter/**` vom Classpath, Pfad-Normalisierung gegen `..`). Bei eigenem Factory-Bean prüfen, dass Boot-Customizer (Port, SSL-Bundle aus `TlsKonfiguration`, Kontextpfad, Session-Cookie) weiter greifen; Boot 4: Paket `org.springframework.boot.tomcat.servlet`.
- `common/SicherheitsKonfiguration.java:135-141` -- `zielFuer`: Fall für `/vorschau` → `/vorschau`.
- `common/VorschauFilter.java`, `SicherheitsHeaderFilter.java` -- nicht ändern; sie sehen den Platzhalter-Kontext nicht.
- Tests: Muster `KontextpfadProduktionIT`/`KontextpfadWurzelIT` + `KontextpfadPruefung`, `GateTestKontext`, `Browser` (1.5) wiederverwenden; `LoginIT.abgelaufeneSessionFuehrtZurueckZumLogin` (LoginIT.java:142) als Vorlage für F1.
- `ArchitekturTest` -- neue Klassen liegen in `common`, importieren keinen Fachbereich.
- `compose.yaml` (Kopfkommentar), `docs/betrieb.md` (Tabelle Zeile 9–10, Abschnitt Lokal ~129) -- neue Aufteilung `/` = Platzhalter, `/produktion` = App; 8085 läuft bis Go-live parallel.

## Tasks & Acceptance

**Execution:**
- [x] `pom.xml`, `.dockerignore`, `Dockerfile` -- Platzhalter-Dateien in Classpath und Image -- eine Quelle.
- [x] `common/PlatzhalterServlet.java`, `common/PlatzhalterKonfiguration.java` -- zweiter Tomcat-Kontext -- FR-45.
- [x] `common/SicherheitsKonfiguration.java` -- `/vorschau` in `zielFuer` -- F1.
- [x] `PlatzhalterServletTest` (Unit: Datei, Fallback, `..`, Methode, Header), `PlatzhalterIT` (Kontext `/produktion`, Gate an, RANDOM_PORT: I/O-Matrix Zeilen 1–6, kein `Set-Cookie`), Go-live-Fall in `KontextpfadWurzelIT` (Zeile 7), F1-Test in `VorschauIT` -- Matrix abdecken.
- [x] `compose.yaml`, `docs/betrieb.md` -- Doku.

**Acceptance Criteria:**
- Given `./mvnw clean verify` mit laufendem Docker, then BUILD SUCCESS, Coverage ≥ 80 %, ArchUnit grün.
- Given lokales `docker compose up --build -d` mit `APP_CONTEXT_PATH=/produktion`, when ich `http://127.0.0.1:8086/` öffne, then erscheint der Platzhalter mit Bild, und `/produktion/` führt zum Vorschau-Gate.
- Given `TlsIT`-Aufbau mit Kontext `/produktion`, when GET `/` per HTTPS, then 200 Platzhalter.

## Implementation Notes

- Boot baut die Factory des Management-Servers (eigener Port) aus derselben Factory-Klasse wie die App. `MitPlatzhalter` legt den Platzhalter-Kontext darum nur an, wenn `/` auf dem Host noch frei ist (sonst `Child name [] is not unique` im Management-Kindkontext).
- `PlatzhalterKonfiguration` uebernimmt wie die Auto-Konfiguration alle `Tomcat*Customizer`-Beans; Port, SSL-Bundle, Kontextpfad und Session-Cookie kommen weiter ueber die `WebServerFactoryCustomizer` (TlsIT, KontextpfadProduktionIT gruen).
- Servlet laedt nur Pfade aus sauberen Segmenten (`[A-Za-z0-9_-][A-Za-z0-9._-]*`) mit bekannter Endung (html, jpg/jpeg, png, webp, svg, ico); alles andere, auch Verzeichnisse und `..`, gibt `index.html`. 405 wird per `flushBuffer()` festgeschrieben, damit Tomcats `ErrorReportValve` keine Seite mit Server-Info rendert.
- `HealthIT.healthAufAppPortGibtEs404` angepasst: `/actuator/health` auf dem App-Port ausserhalb von `/produktion` ist jetzt der Platzhalter (200 HTML, kein Health-JSON); `/produktion/actuator/health` bleibt 404.

## Spec Change Log

## Review Triage Log

| # | Quelle | Fund | Verdikt | Evidenz / Route |
|---|--------|------|---------|-----------------|
| 1 | VG, BH, ECH | Fehlt `classpath:platzhalter/index.html` (Dockerfile/.dockerignore/pom auseinander), startet das Image `healthy`, jede Anfrage auf `/` endet in 500; Header fehlen dann. | medium | `PlatzhalterServlet.finde` wirft erst pro Request; Healthcheck auf 8081 berührt den Kontext nicht; Image-Build mit `-DskipTests`. → **patch**: beim Start prüfen und abbrechen. |
| 2 | BH | Kopfkommentar `deploy/nas/compose.yaml:2-3` nennt nur `/produktion` und 8085. | low | Zeilen geprüft; direkte Korrektur. → **patch** |
| 3 | ECH | Fehlendes Bild unter `/img/` → 200 HTML statt 404 wie nginx (`location /img/` ohne `try_files`). | low | stimmt; kein Gast ruft fehlende Bilder auf, Fix braucht neuen Zweig → reject |
| 4 | BH, ECH | Kein `ETag`/`Last-Modified`/`Expires`, keine 304. | low | stimmt; nur Bandbreite bei einer Seite, Fix fügt Logik hinzu → reject |
| 5 | BH | Kein gzip mehr für HTML. | low | stimmt (~10 kB); `server.compression` beträfe auch die App → reject |
| 6 | BH | Datei wird pro Request aus dem Jar gelesen. | low | stimmt, vernachlässigbar → reject |
| 7 | BH | Gross-/Kleinschreibung unter Windows-Tests anders als im Jar. | low | nur Testumgebung, kein Nutzer betroffen → reject |
| 8 | BH, ECH | Eigene Factory/`wurzelBelegt`-Heuristik fragil; `management.server.base-path` ≠ leer → Platzhalter auf 8081. | low | base-path wird nicht gesetzt; Management nur 127.0.0.1; `HealthIT` startet Management + `/produktion` ohne Fehler → reject |
| 9 | BH, ECH | `ziel` geht nach abgelaufener Session verloren. | low | stimmt; nach Passwort Startseite statt Ziel, Fix braucht validierte Weitergabe → reject |
| 10 | BH | Testlücken: `/produktion` ohne Slash, Query, `%2e%2e`. | false | Servlet nutzt dekodierten, normalisierten `servletPath` + Segment-Regex; Tomcat leitet `/produktion` auf `/produktion/` (App-Kontext) → reject |
| 11 | BH | Go-live-Test prüft App-404 schwach. | low | CSP-Header belegt App-Fehlerseite → reject |
| 12 | BH | Doku: fehlendes `frame-ancestors` unter `/` nicht erwähnt. | low | gleiches Verhalten wie nginx heute → reject |
| 13 | ECH | Relatives Bild bei tiefem Pfad lädt nicht. | false | identisch mit nginx `try_files` (Spec verlangt Parität) → reject |
| 14 | ECH | Neue Dateitypen/Umlaute in `img/` würden still als HTML beantwortet. | low | hypothetisch, heute nur ein JPG → reject |
| 15 | ECH | TRACE nur im Mock getestet. | maybe-false | Tomcat lehnt TRACE vor dem Servlet ab; Boot-ErrorReportValve ohne Server-Info – prüfbar per IT; wäre low → reject |
| 16 | ECH | Platzhalter-Kontext startet fehl → still 404. | maybe-false | nur bei Tomcat-interner Störung; wäre low → reject |
| 17 | ECH | `<resources>` im pom ersetzt Parent-Filterung (`@..@`) für `application*.yaml`. | low | aktuell keine `@..@`-Tokens (grep leer); latent, Fix grösser als direkte Korrektur → reject |

## Design Notes

- **Warum zweiter Tomcat-Kontext:** AD-15 verbietet Proxy/nginx; Tomcat bedient ausserhalb des Kontextpfads sonst nichts. Ein eigener Kontext hält Spring Security, Gate und CSP vollständig aus dem Platzhalter heraus, und mit Kontextpfad `/` entfällt er von selbst.
- **Eigenes Servlet statt DefaultServlet:** Classpath-Ressourcen aus dem Boot-Jar, `try_files`-Verhalten und exakte Header sind so in wenigen Zeilen kontrollierbar und unit-testbar.

## Verification

**Commands:**
- `./mvnw clean verify` -- expected: BUILD SUCCESS, alle Tests grün (Docker muss laufen).
- `docker compose up --build -d` und `curl -sI http://127.0.0.1:8086/`, `curl -sI http://127.0.0.1:8086/img/jana-claudio.jpg`, `curl -sI http://127.0.0.1:8086/produktion/` -- expected: 200 Platzhalter, 200 `image/jpeg`, 302 auf `/produktion/vorschau`.
