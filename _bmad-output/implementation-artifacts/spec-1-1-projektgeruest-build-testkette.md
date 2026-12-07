---
title: 'Story 1.1: Projektgerüst mit Build- und Testkette'
type: 'chore'
created: '2026-12-07'
status: 'done'
baseline_commit: 'e9d2b25826ab6ece25788cd21374aaea0ccd8809'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-1-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Es gibt noch keine Anwendung. Alle folgenden Stories brauchen ein geprüftes Gerüst, das Architektur-, Datenbank- und Coverage-Regeln von Anfang an durchsetzt.

**Approach:** Greenfield-Maven-Projekt im Repo-Root (Spring Boot 4.2.0, Java 25, Maven Wrapper) mit leerer Paketstruktur pro Fachbereich, den Enums `Rolle`/`Anlass`, einer ersten portablen Flyway-Migration, ArchUnit-Regeln, Testcontainers-Integrationstests gegen MariaDB 10.11 und PostgreSQL sowie einem JaCoCo-Gate von 80 %.

## Boundaries & Constraints

**Always:**
- Versionen aus dem Boot-4.2.0-BOM (Flyway 12.11, Hibernate 7.4, JUnit Jupiter 6.1, Testcontainers 2.0.5); ausserhalb des BOM: ArchUnit 1.5.1, JaCoCo 0.8.16, Maven 3.9.16 im Wrapper.
- Boot-4-Modulstarter: `spring-boot-starter-webmvc`, `-thymeleaf`, `-data-jpa`, `-flyway` plus `flyway-mysql` und `flyway-database-postgresql`; JDBC-Treiber MariaDB und PostgreSQL.
- Testcontainers-2-Koordinaten `testcontainers-mariadb` / `testcontainers-postgresql`, Images `mariadb:10.11` und `postgres:17-alpine`, Anbindung über `@ServiceConnection`.
- Deutsche Paketnamen ohne Umlaute; `common` importiert keinen Fachbereich.
- Hibernate `ddl-auto=validate`; Schema nur aus `db/migration`, nur portables SQL.
- Secrets und Verbindungsdaten nur über Env-Variablen; `.env.example` nennt nur Namen.

**Entscheide (Peter, 2026-12-07):**
- Basispaket `ch.janaclaudio.hochzeit`, groupId `ch.janaclaudio`, artifactId `hochzeit`, Version `0.1.0`.
- JDK 25 (Temurin) installiert Peter selbst; Voraussetzung für den Build, kein Bestandteil der Story.
- Spec-Umfang bleibt ganz (eine zusammenhängende Story, ~2'000 Tokens akzeptiert).

**Never:**
- Keine Security, kein Actuator, kein Dockerfile/Compose (Stories 1.2–1.5); keine Entities oder Fachtabellen.
- Kein Spring Session, kein externer Cache, keine Datei-Logs.
- Kein Vintage-/JUnit-5-API-Code, keine alten Testcontainers-Koordinaten.

</frozen-after-approval>

## Code Map

- `D:\Projects\wedding` (Repo-Root) -- Hier entstehen `pom.xml`, `mvnw`, `src/`; Quellbaum gemäss Architektur-Spine › Quellbaum.
- `platzhalter/`, `bootstrap/`, `Anforderungen/`, `Fotos/`, `tools/` -- bestehend, **nicht anfassen**; dürfen den Maven-Build nicht beeinflussen.
- `.gitignore` -- um `target/` und `.env` ergänzen, Rest unverändert lassen.
- Umgebung: Docker Desktop muss für Testcontainers laufen (aktuell gestoppt); Maven ist nicht installiert, nur der Wrapper wird verwendet.

## Tasks & Acceptance

**Execution:**
- [x] `pom.xml` -- Parent `spring-boot-starter-parent:4.2.0`, `java.version` 25, Abhängigkeiten gemäss Always, Test-Starter der Module, `spring-boot-testcontainers`, `archunit` (Kern, kein JUnit-5-Engine-Modul); JaCoCo `prepare-agent` + `report` + `check` (LINE ≥ 0.80, Bundle) in `verify`; Failsafe für `*IT`.
- [x] `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties` -- Wrapper 3.3.4, Maven 3.9.16.
- [x] `src/main/java/ch/janaclaudio/hochzeit/WeddingApplication.java` -- Boot-Hauptklasse.
- [x] `src/main/java/ch/janaclaudio/hochzeit/{common,zugang,gaeste,rueckmeldung,wunschliste,versand,fotos,inhalte,dashboard}/` -- je `package-info.java`; Fachbereiche zusätzlich `web/`, `service/`, `repository/` mit `package-info.java`.
- [x] `src/main/java/ch/janaclaudio/hochzeit/common/Rolle.java`, `Anlass.java` -- Enums gemäss AC.
- [x] `src/main/resources/application.yaml` -- DB-URL/Benutzer/Passwort aus Env, `ddl-auto: validate`, `open-in-view: false`, JDBC-Zeitzone UTC, Logging nur Konsole; `application-local.yaml` (localhost-Defaults ohne Secrets) und `application-nas.yaml`.
- [x] `src/main/resources/db/migration/V1__basis.sql` -- erste portable Migration (siehe Design Notes).
- [x] `.env.example` -- alle Variablennamen ohne Werte: DB, SMTP, DeepL, Vorschau-Passwort, HMAC-Schlüssel, Admin-E-Mail/-Passwort, Kontextpfad, Basis-URL, Profil.
- [x] `src/test/java/ch/janaclaudio/hochzeit/ArchitekturTest.java` -- Regeln aus AC; `allowEmptyShould(true)`, solange Pakete leer sind.
- [x] `src/test/java/ch/janaclaudio/hochzeit/MariaDbIT.java`, `PostgresIT.java` -- App-Kontext startet, Flyway-Version 1 erfolgreich angewendet.
- [x] `src/test/java/ch/janaclaudio/hochzeit/common/EnumTest.java` -- Werte von `Rolle`/`Anlass` fixiert.
- [x] `.gitignore` -- `target/`, `.env`.

**Acceptance Criteria:**
- Given ein frischer Checkout und laufendes Docker, when `./mvnw verify` läuft, then ist der Build grün mit Java 25 und Boot 4.2.0.
- Given die Paketstruktur, when der ArchUnit-Test läuft, then werden `web` → `repository`, Zugriff auf fremde `repository`-Pakete, Imports von `common` in einen Fachbereich und Zyklen zwischen Bereichen als Verstoss erkannt; ein absichtlich eingebauter Verstoss lässt den Build scheitern.
- Given MariaDB 10.11 und PostgreSQL 17 per Testcontainers, when die IT laufen, then wendet Flyway `V1__basis.sql` auf beiden erfolgreich an.
- Given Coverage unter 80 %, when `verify` läuft, then scheitert der Build am JaCoCo-Check.
- Given das Repo, when man es durchsucht, then gibt es keine Werte für Secrets, nur `.env.example` und die Profile `local`/`nas`.

## Implementation Notes

## Spec Change Log

## Review Triage Log

| # | Quelle | Befund | Verdikt | Evidenz | Route |
|---|---|---|---|---|---|
| 1 | blind, edge | Leere Werte aus `.env.example` (`APP_CONTEXT_PATH=`, `DB_URL=`) überschreiben die YAML-Defaults | medium | `${X:default}` greift nur, wenn X fehlt; leerer Wert ergibt Kontextpfad `/` statt `/produktion`, Routing des Platzhalter-nginx bricht | patch |
| 2 | blind | Docker-Secrets werden versprochen, aber nicht gelesen (kein `configtree`) | medium | Kein `spring.config.import` vorhanden; Mounts unter `/run/secrets` kommen mit Story 1.2 | defer |
| 3 | blind | Variablen aus `.env.example` noch nicht in der Konfiguration verdrahtet | false | Gewollt: Spec verlangt alle Namen, Verdrahtung gehört zu den jeweiligen Stories | reject |
| 4 | blind | Nur `web`→`repository` geprüft, nicht `service`→`web`, `repository`→`service`/`web` | medium | AC verlangt Schichtregeln `web`→`service`→`repository`; Rückwärtszugriffe passieren heute den Build | patch |
| 5 | blind, verif, edge | `FACHBEREICHE` nicht an echte Pakete gebunden; falsches `BASIS` lässt alle Regeln leer durchlaufen | medium | Liste nur im Test; `allowEmptyShould(true)` macht Regeln bei leerem Import grün | patch |
| 6 | blind, edge | Fixture-Tests mit `anyMatch` beweisen nur irgendeine Bereichsregel | low | Direkte Korrektur: gezielt die `gaeste`-Regel prüfen | patch |
| 7 | blind | Kein Negativ-Fixture für erlaubte Zugriffe | low | Produktivcode (`Rolle`, `Anlass`, App-Klasse) wirkt bereits als Negativfall; Fix fügt Struktur hinzu | reject |
| 8 | blind, edge | Entity-Regel erkennt nur `@Entity`, nicht `@Embeddable`/`@MappedSuperclass` | low | Direkte Erweiterung des Prädikats | patch |
| 9 | blind | PostgreSQL-Minimum 14 nicht getestet | low | Spec (frozen) legt `postgres:17-alpine` fest | reject |
| 10 | blind | `MariaDbIT`/`PostgresIT` duplizieren sich | low | Kosmetisch, Refactoring statt Korrektur | reject |
| 11 | blind | Falsch benannte Migrationen werden still übersprungen | medium | Flyway `validate-migration-naming` ist standardmässig aus | patch |
| 12 | blind | Typliste in V1 enthält Fallen (`TEXT` scheitert an `ddl-auto: validate` gegen `String`, ID-Satz unklar) | low | V1 ist noch nirgends angewendet, Korrektur jetzt gratis, später Checksummenbruch | patch |
| 13 | blind | Kein `maven-enforcer-plugin` | low | Falsches JDK scheitert bereits laut am Compiler (`release 25`) | reject |
| 14 | blind, edge | `.gitignore` ignoriert `.env.*`-Varianten nicht | low | Direkte Korrektur, `.env.nas` ist naheliegend | patch |
| 15 | blind | Javadoc `Rolle` nennt `RoleHierarchy`, die noch fehlt | low | Beschreibt die festgelegte Architektur (AR-17), kein Fehlverhalten | reject |
| 16 | blind | `namenSindPersistenzstabil` redundant | low | Kosmetisch | reject |
| 17 | verif | Fehlerpfad des JaCoCo-Gates nicht automatisiert geprüft | low | Manuell belegt (0.77 → BUILD FAILURE); Fix wäre Spec-Änderung | reject |
| 18 | verif | Profil-Defaults (`nas` → `/produktion`) ungetestet | medium | Kein Test mit `@ActiveProfiles("nas")`; passt zu Stories 1.2–1.5 | defer |
| 19 | edge | Ohne Docker scheitern die IT mit undurchsichtiger Meldung | false | Lautes Scheitern ist korrekt, Docker ist Voraussetzung | reject |
| 20 | edge | `-DskipTests` umgeht das Coverage-Gate | false | Maven-Standard; `build-release` ruft `verify` ohne Skip auf | reject |
| 21 | edge | `DB_USERNAME`/`DB_PASSWORD` fehlen → Startfehler | false | Lautes Scheitern beim Start ist gewollt | reject |
| 22 | edge | `APP_CONTEXT_PATH` ohne führenden `/` → Startfehler | false | Scheitert laut beim Start | reject |
| 23 | edge | `forward-headers-strategy` erlaubt gefälschte Header bei Direktzugriff | false | Ports nur auf `127.0.0.1` (AR-33), Entscheid AD-9 | reject |
| 24 | edge | Kein Fail-fast bei fehlendem Profil | low | Ohne Profil fehlt `DB_URL` → Start scheitert ohnehin; Fix fügt Guard hinzu | reject |
| 25 | edge | Wrapper ohne `distributionSha256Sum` | low | Direkte Ergänzung einer Zeile | patch |
| 26 | edge | Fixtures beweisen nicht, dass ein Verstoss den Build bricht | false | Produktivprüfung nutzt `check()` (wirft), Fixtures belegen die Erkennung; zusätzlich manuell belegt | reject |

## Design Notes

- **V1-Migration:** Story 1.1 besitzt noch keine Fachtabelle (Konto kommt mit 1.4). `V1__basis.sql` enthält deshalb nur einen Kommentar-Kopf mit den Portabilitätsregeln; die IT prüft über `Flyway.info()`, dass Version 1 auf beiden DBs `SUCCESS` ist. So entsteht keine Platzhalter-Tabelle, die später wieder weg muss.
- **ArchUnit:** Kern-Bibliothek mit normalen Jupiter-Tests (`ClassFileImporter`), weil das ArchUnit-JUnit-Engine-Modul an die JUnit-5-Plattform gebunden ist. Fremdzugriff: Klassen in `<bereich>..` dürfen nur `<bereich>.repository..` desselben Bereichs nutzen; Zyklen über `slices().matching("ch.janaclaudio.hochzeit.(*)..")`.
- **Coverage:** Gemessen über Unit- und IT-Läufe zusammen (`jacoco:merge` oder ein Agent über Surefire+Failsafe); `WeddingApplication.main` ist von der Messung ausgenommen.

## Verification

**Commands:**
- `./mvnw verify` -- expected: BUILD SUCCESS, ArchUnit + beide IT grün, JaCoCo-Check bestanden.
- `./mvnw verify` nach temporärem Einbau eines `web`→`repository`-Zugriffs -- expected: BUILD FAILURE durch ArchUnit (Verstoss danach wieder entfernen).
- `git grep -nE "(PASSWORD|SECRET|KEY)=.+" -- .env.example src` -- expected: keine Treffer mit Werten.
