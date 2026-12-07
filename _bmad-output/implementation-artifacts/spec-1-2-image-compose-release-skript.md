---
title: 'Story 1.2: Image, Compose und Release-Skript'
type: 'chore'
created: '2026-12-07'
status: 'done'
baseline_commit: '8f9b84d6d0d3fee07345c9218c93b108c2f05206'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-1-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Das Gerüst aus Story 1.1 lässt sich nur per Maven starten. Es gibt kein Image, keinen lokalen Containerbetrieb und keinen reproduzierbaren Weg, ein getestetes Release als tar auf die NAS zu bringen.

**Approach:** Ein mehrstufiges `Dockerfile` (jlink-Runtime auf `alpine:3.24`, non-root), ein `compose.yaml` für App + MariaDB 10.11 + Mailpit, ein Bash-Skript `build-release` (erst `./mvnw verify`, dann `docker buildx` → tar) sowie Actuator-Health auf separatem Management-Port und Einlesen von Docker-Secrets.

## Boundaries & Constraints

**Always:**
- Basis-Images fix: Build `eclipse-temurin:25-jdk-alpine-3.24`, Runtime `alpine:3.24`, `mariadb:10.11`, `axllent/mailpit:v1.34`; nie `latest` oder gleitende Major-Tags.
- Dockerfile baut das Jar selbst ohne Tests (`package -DskipTests`), damit `docker compose up --build` auf frischem Checkout läuft; Maven-Stage auf `$BUILDPLATFORM`, jlink-Stage auf der Zielplattform.
- Container: non-root (feste UID), read-only Root-FS, `/tmp` als tmpfs, `/data` als Volume (im Image dem App-User gehörend), `-XX:MaxRAMPercentage=75`, Memory-Limit 768 MB, `restart: unless-stopped`, Log-Rotation `json-file` mit `max-size`/`max-file`.
- Ports nur auf `127.0.0.1`: App `8086:8080`, Mailpit-UI `8025`; Management-Port `8081` wird nie publiziert.
- `/actuator/health` nur auf `management.server.port` 8081, nur `health` exponiert, ohne Details; Docker-Healthcheck nutzt diesen Port.
- Secrets: nie im Image, im Repo oder im Build-Kontext; zur Laufzeit aus Env oder Docker-Secret (`spring.config.import: optional:configtree:/run/secrets/`).
- `build-release <version> [amd64|arm64]`: `./mvnw verify` zuerst, nur bei Erfolg `docker buildx build --platform linux/<arch> --provenance=false --sbom=false --output type=docker,dest=release/wedding-<version>-<arch>.tar -t wedding:<version>`; Abbruch mit Exit-Code ≠ 0 bei jedem Fehler.

**Entscheide (Peter, 2026-12-07):**
- Lokale DB-Zugangsdaten für Compose kommen aus einer lokalen `.env` (aus `.env.example` kopiert, gitignored); fehlen `DB_USERNAME`/`DB_PASSWORD`, bricht Compose mit klarer Meldung ab. Keine Secret-Werte im Repo, ohne Ausnahme.
- `build-release <version>` bricht ab, wenn die Version nicht gleich der `pom.xml`-Version ist; Jar-Version und Image-Tag stimmen immer überein.
- Spec-Umfang bleibt ganz (~3'000 Tokens akzeptiert).

**Never:**
- Keine Tests im Dockerfile, keine Registry, kein Push, kein Build auf der NAS.
- Keine Security, kein Vorschau-Gate, kein nginx/Kontextpfad-Routing, kein `docs/betrieb.md` (Story 1.5); keine Entities oder Migrationen.
- `platzhalter/` und dessen tar-Dateien nicht anfassen.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Release ok | `build-release 0.1.0`, Docker läuft | `release/wedding-0.1.0-amd64.tar`, Image `wedding:0.1.0` | N/A |
| arm64 | `build-release 0.1.0 arm64` | `release/wedding-0.1.0-arm64.tar` | N/A |
| Tests rot | `verify` scheitert | kein tar, kein buildx-Aufruf | Exit ≠ 0, Meldung |
| Ungültige Eingabe | keine Version, Version nicht `X.Y.Z`, Arch unbekannt | nichts gebaut | Usage, Exit ≠ 0 |
| Version ≠ POM | `build-release 0.2.0`, POM hat `0.1.0` | nichts gebaut, kein `verify` | Meldung mit beiden Versionen, Exit ≠ 0 |
| `.env` fehlt | `docker compose up` ohne `DB_USERNAME`/`DB_PASSWORD` | kein Start | Compose-Fehlermeldung nennt `.env` |
| Docker aus | Docker-Daemon nicht erreichbar | Abbruch vor `verify` | klare Meldung, Exit ≠ 0 |
| Secret als Datei | `/run/secrets/DB_PASSWORD` gemountet, Env leer | App verbindet sich mit diesem Passwort | N/A |

</frozen-after-approval>

## Code Map

- `pom.xml` -- Story-1.1-Gerüst; nur `spring-boot-starter-actuator` ergänzen (BOM-Version). JaCoCo/Failsafe/ArchUnit unverändert.
- `src/main/resources/application.yaml` -- Basiskonfig mit `${DB_URL}`/`${DB_USERNAME}`/`${DB_PASSWORD}`; hier `spring.config.import` (configtree) und `management.*` ergänzen. `application-local.yaml` (DB-Default `localhost:3306`) wird in Compose per `DB_URL` überschrieben, Datei bleibt.
- `src/test/java/ch/janaclaudio/hochzeit/MariaDbIT.java` -- Muster für Container-IT (`@ServiceConnection`, `mariadb:10.11`); neuer Health-IT nutzt dasselbe Muster.
- `.env.example` -- Namen vorhanden; `DB_URL`/`APP_CONTEXT_PATH` bewusst auskommentiert (leerer Wert überschreibt Default). Keine Werte eintragen.
- `.gitignore` -- `.env`, `.env.*`, `target/` vorhanden; `release/` ergänzen.
- `platzhalter/` -- eigenes Dockerfile/Compose (nginx, `8085`), **nicht anfassen**; Vorbild für `read_only`/`tmpfs`.
- `.gitattributes` -- erzwingt LF; `build-release` muss im Git als ausführbar markiert sein (`git update-index --chmod=+x`).
- Umgebung: Docker 29.3 (amd64, containerd-Store), buildx 0.38, Compose 5.7; Peter startet Skripte aus Git Bash.
- Deferred aus 1.1 (wird hier erledigt): Docker-Secrets per configtree einlesen.

## Tasks & Acceptance

**Execution:**
- [x] `pom.xml` -- `spring-boot-starter-actuator` hinzufügen -- Health-Endpunkt.
- [x] `src/main/resources/application.yaml` -- `spring.config.import: optional:configtree:/run/secrets/`; `management.server.port: 8081`, Exposure nur `health`, `show-details: never` -- Secrets als Datei, internes Health.
- [x] `src/test/java/ch/janaclaudio/hochzeit/HealthIT.java` -- MariaDB-Container, zufällige Ports: Health auf Management-Port `UP`, `/actuator/health` auf App-Port nicht vorhanden (404).
- [x] `src/test/java/ch/janaclaudio/hochzeit/SecretsIT.java` (oder Teil von `HealthIT`) -- configtree-Verzeichnis im Temp-Ordner mit Datei `DB_PASSWORD`, Env ohne Passwort → Kontext startet gegen MariaDB.
- [x] `.dockerignore` -- Whitelist-Ansatz: nur `pom.xml`, `mvnw`, `.mvn/`, `src/main/` in den Kontext; `.env*`, `target/`, `release/` sicher draussen.
- [x] `Dockerfile` -- Stage `build` (`$BUILDPLATFORM`): `./mvnw -B package -DskipTests` mit Cache-Mount für `~/.m2`, Jar per `-Djarmode=tools extract`; Stage `jre` (Zielplattform): `jdeps --print-module-deps` ∪ feste Zusatzmodule → `jlink --strip-debug --no-man-pages --no-header-files`; Stage `runtime` `alpine:3.24`: Runtime + extrahiertes Jar, User `app` (UID 10001), `/data` angelegt und übergeben, `EXPOSE 8080`, `HEALTHCHECK` per busybox-`wget` auf `127.0.0.1:8081/actuator/health`, `ENTRYPOINT` mit `-XX:MaxRAMPercentage=75`.
- [x] `compose.yaml` -- Dienste `app` (Build `.`, Image `wedding:local`, Profil `local`, `DB_URL` auf Dienst `db`, `SMTP_HOST=mailpit`/`SMTP_PORT=1025`, DB-Passwort als Compose-Secret nach `/run/secrets/DB_PASSWORD`, `read_only`, `tmpfs /tmp`, Volume `app-data:/data`, `mem_limit: 768m`, `cap_drop: [ALL]`, `no-new-privileges`, `depends_on db: service_healthy`, Logging-Rotation, `restart: unless-stopped`), `db` (`mariadb:10.11`, DB `hochzeit`, Zufalls-Root-Passwort, Passwort aus `*_FILE`-Secret, Healthcheck `healthcheck.sh --connect --innodb_initialized`, Volume `db-data`), `mailpit` (UI `127.0.0.1:8025`, SMTP nur intern).
- [x] `build-release` -- Bash, `set -euo pipefail`, Eingaben prüfen, `docker info` als Vorprüfung, `./mvnw verify`, `mkdir -p release`, buildx-Aufruf gemäss Always, Abschluss mit Pfad und Grösse des tar; Git-Bit ausführbar.
- [x] `.gitignore` -- `release/` ergänzen.

**Acceptance Criteria:**
- Given ein frischer Checkout mit `.env`, when `docker compose up --build -d` läuft, then sind `app`, `db`, `mailpit` nach spätestens 3 Minuten `healthy` bzw. laufend, und `http://127.0.0.1:8086/` antwortet (HTTP 404 der leeren App, kein Verbindungsfehler).
- Given der laufende App-Container, when man ihn inspiziert, then läuft er als UID 10001, `ReadonlyRootfs` ist `true`, `/tmp` ist tmpfs, `/data` ein Volume, Port 8081 ist nicht publiziert, `RestartPolicy` ist `unless-stopped` und der Log-Treiber hat `max-size`/`max-file`.
- Given das gebaute Image, when man `docker history`/`docker inspect` und `java --list-modules` im Container prüft, then enthält es keine Secrets und nur die gelinkten Module (kein vollständiges JDK).
- Given `build-release 0.1.0`, when man das tar mit `docker load -i` lädt, then erscheint `wedding:0.1.0` und startet.

## Implementation Notes

- **Compose-Secret im read_only-App-Container nicht möglich:** Compose verweigert Secrets mit Quelle `environment` für `read_only`-Dienste (`cannot create secret ... in read-only service app: file is the sole supported option`). Die App bekommt `DB_PASSWORD` lokal deshalb als Env (`${DB_PASSWORD:?…}`, Meldung nennt `.env`); `db` liest es weiter per `MARIADB_PASSWORD_FILE` aus dem Compose-Secret. Der configtree-Weg (`/run/secrets/DB_PASSWORD`) ist per `SecretsIT` abgedeckt und bleibt für die NAS (Datei-Secrets) bereit.
- **Health-Antwort:** enthält neben `status` auch `groups` (liveness/readiness), keine Komponenten oder Details; zusätzlich `show-components: never` gesetzt.
- **jdeps-Ergebnis (amd64 und arm64 gleich):** `java.base, java.compiler, java.desktop, java.instrument, java.management, java.naming, java.net.http, java.prefs, java.rmi, java.scripting, java.security.jgss, java.sql, jdk.jfr, jdk.unsupported` + Zusatzliste; Image ~89 MB.
- **Hinweis:** Wegen `${DB_USERNAME:?}` braucht auch `docker compose down` eine `.env`.

## Spec Change Log

## Review Triage Log

| # | Quelle | Befund | Verdikt | Evidenz | Route |
|---|---|---|---|---|---|
| 1 | blind, verif, edge | Abgebrochenes tar bleibt bei buildx-Fehler liegen | medium | `cmd \|\| fehler` löst kein ERR aus, `exit` nur EXIT; Trap greift nie | patch |
| 2 | blind, edge | Release aus unsauberem Arbeitsbaum nicht erkennbar, Image ohne Revision | medium | Kein `git status`/Label; Tag `0.1.0` kann uncommittete Änderungen enthalten | patch (OCI-Labels Version + Revision, `-dirty` bei Änderungen) |
| 3 | blind | `build-release` ruft `verify` ohne `clean` auf | medium | Veraltete Klassen/Migrationen in `target/` können das Gate grün halten | patch |
| 4 | blind, edge | Management-Port lauscht auf allen Interfaces | low | Andere Container im Netz erreichen 8081; Healthcheck nutzt ohnehin 127.0.0.1; Korrektur eine Zeile | patch |
| 5 | blind | Health bei Kontextpfad `/produktion` ungetestet | low | `HealthIT` läuft nur mit `/`; Story 1.5 baut darauf | patch |
| 6 | blind | Secret-Datei mit Zeilenumbruch ungetestet | low | configtree trimmt (`AUTO_TRIM_TRAILING_NEW_LINE`), Test schreibt aber ohne `
`; direkte Testkorrektur | patch |
| 7 | blind, verif, edge | `SecretsIT` wird bei gesetztem `DB_PASSWORD` still übersprungen | low | `assumeTrue`; direkte Korrektur: scheitern statt überspringen | patch |
| 8 | verif | `SecretsIT` bringt eigenen Import mit, Zeile in `application.yaml` ungetestet | medium | Kommandozeilen-Import ersetzt den Nachweis; Tippfehler im Pfad bliebe grün | patch (Test liest `application.yaml` und prüft Import) |
| 9 | verif | Port 8081 im HEALTHCHECK nicht an Konfiguration gebunden | medium | `HealthIT` überschreibt auf 0; Teilprüfung per Konfigurationstest ist trivial | patch (Test prüft `management.server.port` = 8081) |
| 10 | blind | `build-release` lädt und startet das Image nicht | low | Spec sieht manuelle Prüfung vor; manuell belegt (amd64 geladen und healthy); Fix fügt neuen Ablauf hinzu | reject |
| 11 | blind | `db`/`mailpit` ohne `mem_limit`/`no-new-privileges` | low | Nur lokale Entwicklung; NAS-Betrieb nicht über diese Compose-Datei | reject |
| 12 | blind | Kein `-XX:+ExitOnOutOfMemoryError` | low | Halbtote JVM nach OOM trotz `restart`; ein Flag | patch |
| 13 | blind | Kopfkommentar verschweigt, dass auch `down` eine `.env` braucht | low | `${DB_USERNAME:?}` gilt für alle Compose-Befehle; Kommentar | patch |
| 14 | verif | `build-release`-Prüfungen nur manuell | low | Manuell belegt: Usage-Fälle, Version ≠ POM, Docker aus, verify rot (`MAVEN_OPTS=-Xbogus`), arm64 voll; keine Shell-Test-Infrastruktur | reject |
| 15 | edge | Geänderte `.env`-Zugangsdaten nach erster DB-Initialisierung | low | MariaDB übernimmt `MARIADB_*` nur beim ersten Start; Hinweis im Kommentar | patch |
| 16 | edge | `MANAGEMENT_SERVER_PORT` per Env überschrieben → Healthcheck falsch | false | Niemand setzt die Variable; nicht in `.env.example` | reject |
| 17 | edge | `jdeps` liefert leere Liste → unklarer jlink-Fehler | false | Build scheitert laut, kein stilles Fehlverhalten | reject |
| 18 | edge | App bekommt DB-Passwort als Env statt Compose-Secret | low | Compose verweigert Env-Secrets bei `read_only` (Implementation Notes); Always erlaubt Env; Fix wäre Spec-Änderung | reject |

## Design Notes

- **jdeps auf Spring-Boot-Jars:** `jdeps --ignore-missing-deps --multi-release 25 --print-module-deps --recursive --class-path 'lib/*' app.jar` übersieht reflektiv geladene Module. Die feste Zusatzliste deckt sie ab: `java.naming` (JNDI/Hikari), `java.management` (JMX/Hikari), `jdk.unsupported`, `jdk.localedata` mit `--include-locales=de,fr,it,en` (Datums-/Zahlformat it-CH, fr-CH), `jdk.charsets`, `jdk.crypto.cryptoki` nur falls nötig. Liste im Dockerfile kommentieren.
- **JEP 493:** Temurin 25 hat keine JMODs; jlink linkt aus dem laufenden JDK, darum läuft die `jre`-Stage auf der Zielplattform (arm64 via QEMU in Docker Desktop). Die Maven-Stage bleibt nativ, weil das Jar plattformneutral ist.
- **configtree:** Dateiname = Property-Name (`/run/secrets/DB_PASSWORD` → `DB_PASSWORD`), daher greifen die bestehenden Platzhalter `${DB_PASSWORD}` ohne Umbenennung; `optional:` hält Tests und Profile ohne `/run/secrets` lauffähig. Env hat Vorrang vor configtree.
- **Management-Port:** eigener Port hat keinen Kontextpfad; der Healthcheck bleibt nach Umstellung auf `/produktion` (Story 1.5) unverändert.

## Verification

**Commands:**
- `./mvnw clean verify` -- expected: BUILD SUCCESS inkl. neuer IT, Coverage ≥ 80 %.
- `docker compose up --build -d && docker compose ps` -- expected: alle Dienste up, `app` healthy; `curl -s -o /dev/null -w "%{http_code}" http://127.0.0.1:8086/` → 404.
- `docker inspect` auf den App-Container -- expected: Werte gemäss zweitem AC.
- `./build-release 0.1.0` -- expected: `release/wedding-0.1.0-amd64.tar`; `docker load -i …` liefert `wedding:0.1.0`.
- `./build-release` ohne Argument und `./build-release 1.0` -- expected: Usage, Exit ≠ 0, kein Build.
- `git grep -nE "(PASSWORD|SECRET|KEY)=.+" -- .env.example src compose.yaml Dockerfile` -- expected: keine Werte.
