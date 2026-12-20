---
title: 'Story 2.2: Gast löschen sowie Konto sperren und reaktivieren'
type: 'feature'
created: '2026-12-20'
status: 'done'
baseline_commit: '7ddf2f2dadf9c0f0290b89cf81eb4e961612d6b5'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-2-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Peter kann Gäste weder löschen noch sperren. Das Konto hat kein Sperrfeld und keinen Fehlversuchszähler, und der Tab „Gesperrt“ zählt immer 0.

**Approach:** In `zugang` bekommt das Konto `gesperrt` und `fehlversuche`. Der Kontodienst kann sperren, reaktivieren und löschen. `gaeste` bietet die drei Aktionen im ⋯-Menü an, jede mit Bestätigung. Beim Löschen veröffentlicht `gaeste` vor dem Entfernen von Haushalt und Konto das Event `KontoWirdGeloescht`.

**Entscheide (Peter, 2026-12-20):**
- Bestätigung als **eigene Seite** ohne JavaScript: `GET /admin/gaeste/{id}/sperren`, `GET /admin/gaeste/{id}/reaktivieren` und `GET /admin/gaeste/{id}/loeschen` zeigen die Frage, die Folgen und die Knöpfe „Abbrechen“ (Link zur Liste, `autofocus`) und den Aktionsknopf (POST auf dieselbe URL). Ein späterer Umbau zum Modal bleibt möglich.
- Die volle Spec bleibt, auch wenn sie über 1'600 Tokens liegt.

## Boundaries & Constraints

**Always:**
- Flyway `V4__konto_sperre.sql` (portabel nach `V1__basis.sql`): `konto` + `gesperrt BOOLEAN DEFAULT FALSE NOT NULL`, `fehlversuche INTEGER DEFAULT 0 NOT NULL`.
- **Sperren:** setzt `gesperrt`. Nach dem Commit sind alle Sessions des Kontos beendet. Ein gesperrtes Konto kann sich nicht einloggen; die Meldung beim Login ist dieselbe wie bei falschem Passwort und verrät die Sperre nicht.
- **Reaktivieren:** hebt die Sperre auf und setzt `fehlversuche` auf 0.
- **Löschen:** in **einer** Transaktion. Zuerst wird `KontoWirdGeloescht(kontoId)` synchron veröffentlicht (Typ in `gaeste/service`, `@EventListener` der späteren Bereiche läuft in derselben Transaktion). Danach werden Haushalt und Konto samt Rollen gelöscht; nach dem Commit sind die Sessions beendet.
- Das Admin-Konto aus der Konfiguration kann im Kontodienst weder gesperrt noch gelöscht werden (zusätzlich zur fehlenden Zeile in der Liste).
- Aktionen arbeiten idempotent, ohne Versionsprüfung. Eine unbekannte Haushalt-ID ergibt 404.
- Die Liste zeigt bei gesperrtem Konto den Chip „Gesperrt“ statt des Einladungsstatus. Der Tab „Gesperrt“ zählt und filtert echt. Im ⋯-Menü steht je nach Zustand „Sperren“ oder „Reaktivieren“; „Löschen“ steht unten und rot.
- Bestätigung: Der Titel ist eine Frage, der Text nennt den Haushalt und die Folgen, und der Fokus startet auf „Abbrechen“. Löschen: „Haushalt und Konto werden endgültig gelöscht. Das lässt sich nicht rückgängig machen.“ Sperren: „… kann sich nicht mehr anmelden, bis du das Konto reaktivierst.“
- POST + CSRF + Post/Redirect/Get mit Flash: „Gast Anna Muster gesperrt.“ / „… reaktiviert.“ / „… gelöscht.“ Die Texte sind `admin.*`-Keys; keine Inline-Styles oder Inline-Scripts. Services tragen `@PreAuthorize`. Keine Namen oder E-Mails im Log.

**Never:** keine Login-Sperre nach Fehlversuchen (Epic 3 nutzt nur den Zähler); keine Hinweise auf Reservationen oder Rückmeldungen im Dialog (kommen mit Epic 5/6); kein Rückgängig; kein `ON DELETE CASCADE`.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Sperren | aktiver Gast, bestätigt | gesperrt, Sessions beendet, Chip „Gesperrt“, Tab zählt 1 | N/A |
| Login gesperrt | Konto mit Passwort, gesperrt | Login schlägt fehl, generische Meldung | N/A |
| Reaktivieren | gesperrt, `fehlversuche=4` | entsperrt, `fehlversuche=0` | N/A |
| Löschen | Gast, bestätigt | Haushalt + Konto + Rollen weg, Event mit kontoId, Liste ohne Zeile | N/A |
| Listener wirft | Listener auf `KontoWirdGeloescht` wirft | nichts gelöscht (Rollback) | Fehlerseite |
| Doppelt sperren | bereits gesperrt | bleibt gesperrt, Flash wie sonst | N/A |
| Unbekannt | POST auf ID 999 | 404 | N/A |
| Admin-Konto | Kontodienst mit Admin-Konto-ID | nichts geändert | `IllegalArgumentException` |

</frozen-after-approval>

## Code Map

- `zugang/repository/Konto.java` -- Felder `gesperrt` und `fehlversuche` mit Gettern, `sperren()` und `reaktivieren()` (setzt den Zähler auf 0).
- `zugang/service/KontoVerwaltung.java` -- neu `sperren(id)`, `reaktivieren(id)`, `loeschen(id)`. `loeschen` und `sperren` beenden die Sessions über die vorhandenen `nachCommit`/`sitzungenBeenden`. Die Admin-Sperre prüft die E-Mail gegen `AdminKontoAnlage.Eigenschaften` (normalisiert). `KontoAnsicht` bekommt `gesperrt` und `fehlversuche` (toString ohne E-Mail).
- `zugang/service/KontoDetailsService.java` -- ein gesperrtes Konto wird wie ein unbekanntes behandelt (`UsernameNotFoundException`, also dieselbe Fehlermeldung).
- `gaeste/service/KontoWirdGeloescht.java` -- neues Record `(long kontoId)`, Javadoc: synchron, in der Transaktion, Listener dürfen werfen.
- `gaeste/service/GaesteVerwaltung.java` -- `sperren(id)`, `reaktivieren(id)`, `loeschen(id)` über `ApplicationEventPublisher`. `passt(GESPERRT)` liest `gast.gesperrt()`. `GastAnsicht` bekommt `boolean gesperrt`. Die Sortierung nach Einladung soll „Gesperrt“ wie den angezeigten Status behandeln.
- `gaeste/service/GaesteFilter.java` -- den Kommentar „bis 2.2 leer“ entfernen.
- `gaeste/web/GaesteController.java` -- GET und POST `/{id}/sperren`, `/{id}/reaktivieren`, `/{id}/loeschen`. GET zeigt die Bestätigungsseite, POST führt die Aktion aus und leitet mit Flash auf die Liste weiter. `GastNichtGefundenException` → 404.
- `templates/gaeste/liste.html` -- Chip „Gesperrt“, ⋯-Menü mit Sperren/Reaktivieren und Löschen (`dropdown-divider`, `text-danger`). Neu `templates/gaeste/bestaetigung.html` (eine Vorlage für alle drei Aktionen über das Layout `common/layout-admin :: seite`; Löschen mit `btn-danger`).
- `admin.properties`, `admin.css` -- Texte und Stil für die Gefahr-Variante.
- `db/migration/V4__konto_sperre.sql`; `MariaDbIT`/`PostgresIT` -- V4 angewendet.
- **Nicht ändern:** bestehende Migrationen, die Methodik von `KontoVerwaltung.aendern`, die bestehenden ITs ausserhalb der Ergänzungen.
- **Tests:** `RollenmatrixIT` bekommt die neuen Routen. Achtung: die statische `gastId` wird geteilt, und POST `loeschen` würde sie entfernen. Deshalb bekommt das Löschen einen eigenen Wegwerf-Gast pro Prüfung, oder `{id}` wird für diese Route aufgelöst. `GaesteVerwaltungIT` (MariaDB/PostgreSQL) über die Test-Basis: sperren, reaktivieren mit Zähler, löschen inklusive Rollen und Event, Rollback bei einem werfenden Test-Listener, Admin-Konto. `GaesteSeitenIT`: Menü, Bestätigungsseite (Frage, Folgen, `autofocus` auf Abbrechen), Flash, Chip, Tab-Zahl, 404, Sessions nach dem Sperren beendet. `LoginIT`: Login mit gesperrtem Konto schlägt fehl.

## Tasks & Acceptance

**Execution:**
- [x] `V4__konto_sperre.sql`, `Konto.java` -- Schema und Entity.
- [x] `KontoVerwaltung.java`, `KontoAnsicht.java`, `KontoDetailsService.java` -- Kontodienst und Login-Sperre.
- [x] `KontoWirdGeloescht.java`, `GaesteVerwaltung.java`, `GastAnsicht.java`, `GaesteFilter.java` -- Gastlogik und Event.
- [x] `GaesteController.java`, Templates, `admin.properties`, `admin.css` -- Oberfläche mit Bestätigungsseiten.
- [x] Tests wie im Code Map, inklusive der Matrixfälle.

**Acceptance Criteria:**
- Given `./mvnw clean verify` mit Docker, then BUILD SUCCESS, Coverage ≥ 80 %, ArchUnit grün, V4 auf MariaDB und PostgreSQL.
- Given Login als Admin, when ich einen Gast sperre, reaktiviere und lösche, then zeigen Liste, Tabs und Sidebar jeden Zustand korrekt, und jede Aktion war bestätigt.

## Implementation Notes

- Neues Enum `gaeste/web/Aktion` (SPERREN, REAKTIVIEREN, LOESCHEN): URL-Segment, Message-Key-Teil (`admin.gaeste.<aktion>.titel|folgen|knopf|erledigt`) und `gefaehrlich` (Löschen: `btn-danger`, Karte `admin-bestaetigung--gefahr`).
- `KontoVerwaltung.reaktivieren` ist für das Admin-Konto erlaubt (harmlos); nur `sperren` und `loeschen` werfen dort `IllegalArgumentException`.
- `sperren` beendet die Sessions auch beim zweiten (idempotenten) Aufruf.
- Filter „Nicht eingeladen“ zählt weiterhin nach Einladungsstatus, also auch gesperrte, nicht eingeladene Gäste (Chip zeigt dann „Gesperrt“).
- Test-Listener in `GaesteVerwaltungIT` wird zur Laufzeit über `ConfigurableApplicationContext.addApplicationListener` registriert (kein eigener Spring-Kontext nötig).
- `RollenmatrixIT`: `POST …/loeschen` bekommt je Prüfung einen Wegwerf-Gast.

## Spec Change Log

## Review Triage Log

| # | Quelle | Fund | Verdikt | Evidenz / Route |
|---|--------|------|---------|-----------------|
| 1 | VG, BH | Kein Test, dass Löschen die Sessions des Gasts beendet. | medium | Lücke vorgeprüft; `nachCommit` in `KontoVerwaltung.loeschen` ungetestet → **patch** (Test in `GaesteSeitenIT`) |
| 2 | VG | V4-Defaults nur gegen leere `konto`-Tabelle getestet. | medium (unverifiziert) | Admin-Konto entsteht erst nach Flyway; Muster „bis V3 migrieren, Daten, weiter“ fehlt, wie 2.1 #17 → **defer** |
| 3 | BH | `aktionenNurFuerAdministrator` prüft `konten.reaktivieren` nicht. | low | Klassen-`@PreAuthorize` schützt, Test fehlt; eine Zeile → **patch** |
| 4 | VG | Rollback-Test beweist keinen echten Rollback (Listener wirft vor jedem Delete). | low | Verhalten „nichts gelöscht“ stimmt und ist getestet → reject |
| 5 | BH, ECH | Admin-Konto aus der Konfiguration → `IllegalArgumentException` → 500. | low | Nur erreichbar, wenn die Konfig-E-Mail auf einen bestehenden Gast geändert wird (`AdminKontoAnlage` überspringt dann die Anlage); Konfig-Admin hat sonst keinen Haushalt → reject |
| 6 | ECH | Schutz per aktueller Konfig-E-Mail statt per ID. | low | gleiche Ursache wie #5, unwahrscheinliche Konfig-Änderung → reject |
| 7 | BH, ECH | Admin kann eigenes Gast-Konto sperren/löschen. | low | Bestätigt, selbstverschuldet; Konfig-Admin bleibt immer; Guard bräuchte Principal-Abgleich → reject |
| 8 | BH, ECH | Werfender Listener → Fehlerseite statt Meldung. | false | Matrix verlangt „Fehlerseite“; noch kein Listener vorhanden → reject |
| 9 | BH | Event in `gaeste`, `KontoVerwaltung.loeschen` umgehbar. | false | Architektur: Event-Typ beim Sender; nur `gaeste` löscht Konten; Änderung wäre Spec-/Architekturänderung → reject |
| 10 | BH, ECH | Bestätigung/Flash ignorieren den aktuellen Zustand (bereits gesperrt, nie gesperrt). | low | Matrix „Doppelt sperren: Flash wie sonst“; Falschzustand nur über getippte URL → reject |
| 11 | BH | `switch`-Anweisung ohne Vollständigkeitsprüfung in `ausfuehren`. | low | Erst bei neuer `Aktion` relevant → reject |
| 12 | BH | Namensreihenfolge „Anna Muster“ im Titel, „Muster Anna“ fett. | low | Fett entspricht der Spalte Haushalt, Titel dem Flash-Muster aus 2.1 → reject |
| 13 | BH | Kein Audit, welcher Admin gelöscht hat. | low | Nicht gefordert, ein Admin → reject |
| 14 | BH | Gefahr-Knopf ohne Hover-Änderung. | low | Kosmetisch, kein dunkler Token vorhanden → reject |
| 15 | BH | Fehlversuchszahl wird nicht angezeigt. | low | Zähler bis Epic 3 immer 0 → reject |
| 16 | BH, ECH | `RollenmatrixIT` lässt Wegwerf-Gäste liegen. | low | Andere ITs leeren vor jedem Test (`Testdaten.leereGaeste`), Matrix zählt nicht → reject |
| 17 | ECH | Gleichzeitiges Sperren → `OptimisticLockingFailureException` → 500. | low | Nur bei Parallelzugriff, ein Admin (wie 2.1 #6) → reject |
| 18 | ECH | Haushalt zwischen `finde` und Aktion gelöscht → 500 statt 404. | false | `GaesteVerwaltung` liest den Haushalt neu → `GastNichtGefundenException` → 404; Konto ohne Haushalt verhindert der FK → reject |
| 19 | ECH | `LoginIT`: bestehendes, ungesperrtes Konto `gesperrt@example.ch`. | low | Nur dieser Test legt es an, immer gesperrt → reject |
| 20 | ECH | `kontoGesperrt()` kann NPE werfen und Fehler verdecken. | low | Nur Testdiagnose → reject |

## Verification

**Commands:**
- `./mvnw clean verify` -- expected: BUILD SUCCESS, alle Tests grün (Docker muss laufen).

**Manual checks (if no CLI):**
- `docker compose up --build -d`, `/produktion/admin/gaeste`: sperren → Chip und Tab, reaktivieren, löschen → Zeile weg, Sidebar −1.
