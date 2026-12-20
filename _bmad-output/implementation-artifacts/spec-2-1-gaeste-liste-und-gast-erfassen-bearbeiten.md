---
title: 'Story 2.1: Gäste-Liste und Gast erfassen/bearbeiten'
type: 'feature'
created: '2026-12-19'
status: 'done'
baseline_commit: 'eff4f08b870d90f639cd0f704dff60c6eae05569'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-2-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Peter kann noch keine Gäste in der App pflegen; `/admin/gaeste` ist ein Platzhalter, das Konto kennt weder Sprache noch `@Version`.

**Approach:** `gaeste` bekommt den Haushalt (Name, Vorname, Einladungsstatus, `konto_id`) und die Admin-Seiten Liste/Erfassen/Bearbeiten; `zugang` erweitert das Konto um Sprache und `@Version` und bietet einen Service mit DTOs zum Anlegen, Ändern und Lesen von Konten. Rollenänderungen beenden die Sessions des Kontos.

**Entscheide zu offenen UX-Punkten (Peter, 2026-12-19):**
- Formular als **eigene Seite** (`/admin/gaeste/neu`, `/admin/gaeste/{id}`), kein Seitenpanel – ohne JavaScript, später umstellbar.
- ADMINISTRATOR-Vergabe nur mit zusätzlich angehakter Bestätigung „Ja, voller Zugriff auf alles“; fehlt sie, Feldfehler, Eingaben bleiben.
- Tab „Gesperrt“ ist da, zählt bis Story 2.2 (Sperrfeld) immer 0.

## Boundaries & Constraints

**Always:**
- Flyway `V3__gaeste.sql` portabel (Regeln aus `V1__basis.sql`): `konto` + `sprache VARCHAR(2) NOT NULL DEFAULT 'DE'`, `version BIGINT NOT NULL DEFAULT 0`; neue Tabelle `haushalt` (id per Sequenz, `name`, `vorname` je VARCHAR(100) NOT NULL, `einladungsstatus VARCHAR(30) NOT NULL`, `konto_id` NOT NULL UNIQUE mit FK auf `konto`, `version`, `erstellt_am`). Bestehendes Admin-Konto bekommt DE.
- `gaeste` nutzt nur `zugang/service` (DTOs/IDs), nie `Konto`/`KontoRepository`; `zugang` kennt `gaeste` nicht.
- Anlegen: Haushalt + Konto (ohne Passwort, Status `NICHT_EINGELADEN`) in **einer** Transaktion. E-Mail normalisiert (`Konto.normalisiereEmail`), eindeutig ohne Gross-/Kleinschreibung → Feldfehler.
- Pflicht: Name, Vorname, E-Mail (gültig), ≥ 1 Rolle, Sprache. Fehler: Eingaben bleiben, Zusammenfassung oben + Fehler am Feld.
- Bearbeiten trägt die Versionen von Haushalt und Konto im Formular; veraltete Version → „Jemand hat diesen Gast inzwischen geändert. Lade die Seite neu.“, nichts gespeichert.
- Rollenänderung beendet alle Sessions dieses Kontos (Spring `SessionRegistry` + `HttpSessionEventPublisher` in `common`, Ablauf per Principal-Name = E-Mail).
- Liste: Spalten Haushalt („Name Vorname“) · E-Mail · Sprache · Rollen (Kürzel A/H/F/W/AD, `aria-label` voller Name) · Einladung (Chip „Nicht eingeladen“) · ⋯ (nur „Bearbeiten“). Tabs Alle / Nicht eingeladen / Gesperrt mit Trefferzahl per `?filter=`; Suche `?q=` über Name, Vorname, E-Mail (ohne Gross-/Kleinschreibung); Sortierung `?sort=&richtung=` serverseitig mit ▲/▼ und `aria-sort`. Bis ~200 Haushalte: Filtern/Sortieren im Service im Speicher.
- Leer: „Noch keine Gäste. Importiere deine Gästeliste oder erfasse einen Gast.“ + „+ Gast“; Filter ohne Treffer: „Keine Haushalte in diesem Filter.“ + „Filter zurücksetzen“. Sidebar zeigt Anzahl Haushalte neben „Gäste“.
- POST + CSRF + Post/Redirect/Get mit Flash („Gast Anna Muster erfasst.“ / „… gespeichert.“). Texte als `admin.*`-Keys in `admin.properties`; keine Inline-Styles/-Scripts.
- Services mit `@PreAuthorize("hasRole('ADMINISTRATOR')")` (`@EnableMethodSecurity` aktivieren). Keine E-Mail im Log.
- Neue ITs nutzen eine **gemeinsame Test-Basis** (eine `@TestConfiguration` mit MariaDB-Container, eine für PostgreSQL) statt eigener Kopien.

**Never:** kein Löschen/Sperren (2.2), kein Import (2.3), kein Mailversand/Link (Epic 3); keine Pagination; Admin-Konto aus der Konfiguration erscheint nie in der Liste; bestehende ITs nicht auf die neue Test-Basis umbauen.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Erfassen | gültige Daten, Rollen APERO+HOCHZEIT, FR | Haushalt + Konto, Status Nicht eingeladen, Redirect Liste + Flash | N/A |
| E-Mail doppelt | `Anna@X.ch` existiert als `anna@x.ch` | keine Speicherung | Feldfehler, Eingaben bleiben |
| Admin-E-Mail | E-Mail des Admin-Kontos | wie doppelt | Feldfehler |
| Ohne Rolle / ungültig | keine Rolle, E-Mail `abc` | keine Speicherung | Feldfehler je Feld |
| ADMINISTRATOR | Rolle gewählt, ohne Bestätigung | keine Speicherung | Feldfehler; mit Bestätigung gespeichert |
| Konflikt | Version veraltet | nichts geändert | Konfliktmeldung |
| Rollen geändert | Gast eingeloggt (später), Rollen geändert | dessen Sessions ungültig | N/A |
| Unbekannte ID | GET/POST `/admin/gaeste/999` | 404-Seite | N/A |
| Filter/Suche | `?filter=nicht-eingeladen&q=mus` | nur Treffer, Tab-Zahlen ohne Suche | ungültiger Filter/Sort → Standard |

</frozen-after-approval>

## Code Map

- `zugang/repository/Konto.java` -- `@Version`, `Sprache sprache` (`@Enumerated(STRING)`), Methoden zum Ändern von E-Mail/Rollen/Sprache; Konstruktor um Sprache erweitern (`AdminKontoAnlage` → DE).
- `zugang/service/` neu `KontoVerwaltung` (+ Records `KontoDaten`, `KontoAnsicht`): anlegen, ändern (mit erwarteter Version), `fuer(Collection<Long>)`, `emailVergeben(email, ausserId)`; bei Rollenänderung Sessions per `SessionRegistry` beenden.
- `gaeste/repository/` neu `Haushalt` (+`@Version`), `HaushaltRepository`, `Einladungsstatus`-Enum (`NICHT_EINGELADEN`, erweiterbar).
- `gaeste/service/` neu `GaesteVerwaltung`: erfassen/ändern (eine Transaktion über beide Bereiche), Liste mit Filter/Suche/Sortierung, Anzahl; Konflikt als eigene Exception → Formularmeldung.
- `gaeste/web/` neu `GaesteController` (GET Liste, GET/POST `/admin/gaeste/neu`, GET/POST `/admin/gaeste/{id}`), Formular-Record mit Bean Validation; `@ControllerAdvice` für die Sidebar-Zahl auf `/admin/**`. `dashboard/web/AdminSeitenController.gaeste()` entfernen.
- `templates/gaeste/liste.html`, `templates/gaeste/formular.html` -- über `common/layout-admin :: seite`, `fragmente :: leerzustand`; Sidebar-Eintrag in `layout-admin.html`/`fragmente.html` um Zahl erweitern.
- `common/SicherheitsKonfiguration.java` -- `SessionRegistry`, `HttpSessionEventPublisher`, `sessionManagement(... maximumSessions(-1).sessionRegistry(...))`, `@EnableMethodSecurity`.
- `db/migration/V3__gaeste.sql`; `MariaDbIT`/`PostgresIT` -- V3 angewendet.
- Tests: neue Test-Basis z. B. `src/test/java/.../testbasis/MariaDbKontext` + `PostgresKontext` (`@TestConfiguration`, `@ServiceConnection`); `GaesteVerwaltungIT` auf beiden DBs (anlegen, doppelt, Konflikt per veralteter Version, Liste/Filter/Sort); `GaesteSeitenIT` (HTTP mit `Browser`: Formular, Fehler, Flash, Empty State, Sidebar-Zahl, 404); Session-Ende nach Rollenänderung; `RollenmatrixIT` um neue Routen (POST-Routen: Admin erhält Redirect statt 200 – Zugriffsart ergänzen; `{id}` mit echter ID); `ArchitekturTest` bleibt grün.

## Tasks & Acceptance

**Execution:**
- [x] `V3__gaeste.sql`, `Konto.java`, `AdminKontoAnlage.java` -- Schema und Konto-Erweiterung.
- [x] `zugang/service/KontoVerwaltung.java` + DTOs, `common/SicherheitsKonfiguration.java` -- Kontodienst, Sessions, Method Security.
- [x] `gaeste/repository/*`, `gaeste/service/GaesteVerwaltung.java` -- Haushalt und Logik.
- [x] `gaeste/web/*`, Templates, `admin.properties`, `admin.css`, `AdminSeitenController` -- Oberfläche.
- [x] Test-Basis + Tests wie im Code Map; `deferred-work.md`: Eintrag „bestehende ITs auf die Test-Basis umstellen“.

**Acceptance Criteria:**
- Given `./mvnw clean verify` mit Docker, then BUILD SUCCESS, Coverage ≥ 80 %, ArchUnit grün, Migration auf MariaDB und PostgreSQL.
- Given Login als Admin, when ich einen Gast erfasse und bearbeite, then erscheint er korrekt in Liste, Suche, Filter und Sortierung, und die Sidebar zählt mit.

## Implementation Notes

## Spec Change Log

## Review Triage Log

| # | Quelle | Fund | Verdikt | Evidenz / Route |
|---|--------|------|---------|-----------------|
| 1 | BH, VG, ECH | Sessions enden nur bei Rollenänderung: nach reiner E-Mail-Änderung bleibt die Session mit alter E-Mail als Principal; spätere Rollenänderung sucht die neue E-Mail und beendet nichts → alte Rechte bleiben. Kein Test mit E-Mail- und Rollenänderung zusammen. | medium | `KontoVerwaltung.java:79-86` geprüft. → **patch**: auch bei E-Mail-Änderung Sessions (alte E-Mail) beenden; Test E-Mail+Rollen. |
| 2 | ECH | Suchbegriff mit `+` (z. B. `anna+test@x.ch`) wird in Tab-/Sortier-Links nicht kodiert und als Leerzeichen gelesen. | low | `ListenLinks.java:41,47` (`encode()` kodiert `+` nicht). Direkte Korrektur → **patch** |
| 3 | BH | `aria-label` auf `<span>` ohne Rolle wird nicht vorgelesen. | low | `liste.html:81`. Direkte Korrektur (`role="img"`) → **patch** |
| 4 | BH | Bei Feldfehler fällt der Hinweis aus `aria-describedby` (`sprache`, `adminBestaetigt`). | low | `formular.html:59,89`. Direkte Korrektur (beide IDs) → **patch** |
| 5 | BH | „Bearbeiten“ nur über Dropdown mit JavaScript erreichbar. | low | `liste.html` ⋯-Menü mit `data-bs-toggle`. Direkte Korrektur (Haushaltsname als Link) → **patch** |
| 6 | BH, ECH | Gleichzeitiges Anlegen derselben E-Mail → 500 statt Feldfehler. | low | nur bei Parallelzugriff; ein Admin → reject |
| 7 | BH | Sortierung uneinheitlich (Collator nur bei Haushalt). | low | sichtbar erst mit mehreren Status (Epic 3) → reject |
| 8 | BH | Suche ohne Akzent-Faltung. | low | Fix braucht Normalisierung → reject |
| 9 | BH | Suchformular sendet Standardwerte, URLs nicht kanonisch. | low | kosmetisch → reject |
| 10 | BH | Leermeldung bei Suche ohne Treffer sagt „Filter“. | low | Text laut Spec → reject |
| 11 | BH | `RollenmatrixIT` statische `gastId` könnte veralten. | maybe-false | Tests grün, kein geteilter Kontext gezeigt; wäre low → reject |
| 12 | BH | `ADMINISTRATOR_SCHREIBEND` akzeptiert 200–399. | low | Admin ist eingeloggt, Login-Redirect nicht erreichbar → reject |
| 13 | BH | Listen- und Sidebar-Zahl bei inkonsistenten Daten verschieden. | low | nur bei Haushalt ohne Konto (FK verhindert) → reject |
| 14 | BH | Sidebar-COUNT auch bei POST. | low | vernachlässigbar → reject |
| 15 | BH | `@Email` erlaubt `a@b`. | low | Admin tippt Adressen bewusst → reject |
| 16 | ECH | `liste()` mit `null`-Filter/Sortierung → NPE. | false | Controller übergibt immer Standardwerte (`GaesteController.java:64-71`) → reject |
| 17 | VG | V3-Defaults (`sprache`, `version`) nur gegen leere `konto`-Tabelle getestet. | medium (unverifiziert) | Tests starten leer; Muster „bis V2 migrieren, Daten, weiter“ fehlt → **defer** |

## Verification

**Commands:**
- `./mvnw clean verify` -- expected: BUILD SUCCESS, alle Tests grün (Docker muss laufen).

**Manual checks (if no CLI):**
- `docker compose up --build -d`, `http://127.0.0.1:8086/produktion/admin/gaeste`: Empty State, Gast erfassen, doppelte E-Mail, bearbeiten, Suche/Filter/Sortierung.
