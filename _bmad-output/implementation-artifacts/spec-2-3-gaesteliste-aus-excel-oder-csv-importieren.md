---
title: 'Story 2.3: Gästeliste aus Excel oder CSV importieren'
type: 'feature'
created: '2026-12-20'
status: 'done'
baseline_commit: '1ecb16492270ddddb379f88722bb0a362ef0cea0'
route: 'dispatch'
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-2-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Peter muss 60–80 Haushalte heute einzeln erfassen. Es gibt keinen Import, und der Leerzustand verweist schon auf einen.

**Approach:** Ein Import in drei Schritten unter `/admin/gaeste/import`. (1) Peter lädt eine `.xlsx` oder `.csv` hoch. (2) Eine Vorschau zeigt jede Zeile mit Fehlergründen; sie liegt nur in der HTTP-Session, die Datenbank bleibt unberührt. (3) „n Gäste übernehmen“ legt die gültigen Zeilen über die bestehende Gast-Anlage an. Bibliotheken: `org.dhatim:fastexcel-reader` für `.xlsx` und `org.apache.commons:commons-csv` für `.csv`, beide klein und unter Apache-2.0 (Begründung im Javadoc des Lesers, AR-35).

**Entscheide (Peter, 2026-12-20):**
- Die Rolle ADMINISTRATOR wird im Import nicht vergeben. Dafür gibt es keine Spalte, und eine Spalte „Administrator“ wird wie jede fremde Spalte ignoriert. (Nachtrag nach dem Browser-Check; vorher war es ein Zeilenfehler.)
- **Rollen als Ankreuz-Spalten (Peter, 2026-12-20, nach dem Browser-Check):** Statt einer Spalte „Rollen“ mit kommagetrennten Werten gibt es die vier Spalten `Apéro`, `Hochzeit`, `Ferien` und `Wunschliste`. Das macht das Erstellen der Excel-Datei einfacher. Das weicht bewusst vom Epic-AC „Rollen (kommagetrennt)“ ab. Das alte Format wird nicht mehr unterstützt.
- Schritt 1 kommt ohne JavaScript aus. Die Ablagezone ist ein grosses, gestyltes `<input type="file" accept=".xlsx,.csv">`, und eine falsche Endung meldet der Server.
- Schritt 3 ist der Knopf „n Gäste übernehmen“ unter der Vorschau, ohne eigene Bestätigungsseite. Der Stepper zeigt ihn als Schritt 3.
- Die volle Spec bleibt, auch wenn sie über 1'600 Tokens liegt.

## Boundaries & Constraints

**Always:**
- Pflichtspalten sind Name, Vorname, E-Mail, Sprache, Apéro, Hochzeit, Ferien und Wunschliste. Bei den Rollen-Spalten zählen Akzente nicht („Apero“ = „Apéro“). Spalten werden über die Kopfzeile erkannt: Gross-/Kleinschreibung und Leerraum zählen nicht, die Reihenfolge ist frei, weitere Spalten werden ignoriert. „E-Mail“ wird auch als „Email“ erkannt. Fehlt eine Pflichtspalte, ist die Datei leer oder unlesbar, oder hat sie eine falsche Endung, dann erscheint Schritt 1 mit „Diese Datei können wir nicht lesen. Erlaubt sind .xlsx und .csv mit den Spalten Name, Vorname, E-Mail, Sprache, Apéro, Hochzeit, Ferien und Wunschliste.“
- CSV: Trennzeichen `;` oder `,` aus der Kopfzeile erkennen. Kodierung: UTF-8 (mit oder ohne BOM), sonst Windows-1252. XLSX: erstes Blatt. Leere Zeilen überspringen. Zeilennummern wie in der Datei (Kopfzeile = 1).
- Grenzen: höchstens 1 MB und 500 Datenzeilen, sonst eine eigene Meldung in Schritt 1.
- Prüfung je Zeile wie im Gast-Formular, alle Gründe pro Zeile:
  - Name und Vorname: Pflicht, je ≤ 100 Zeichen
  - E-Mail: Pflicht, gültig, ≤ 254 Zeichen
  - Rollen: je Rollen-Spalte gilt eine leere Zelle als nicht angekreuzt. `x`, `ja` und `1` gelten ohne Rücksicht auf Gross-/Kleinschreibung als angekreuzt. Jeder andere Wert ist ein Fehler „Hochzeit: ‚vielleicht‘ unklar“. Mindestens eine Rolle muss angekreuzt sein, sonst „Rolle fehlt“.
  - Sprache: DE/FR/IT/EN ohne Rücksicht auf Gross-/Kleinschreibung; leer ergibt DE
- Doppelt (normalisiert wie `Konto.normalisiereEmail`): Die erste Zeile der Datei bleibt gültig, jede weitere bekommt „E-Mail doppelt (Zeile n)“. Eine Adresse, die in der App schon vergeben ist (auch das Konfig-Admin-Konto), bekommt „E-Mail schon erfasst“.
- Vorschau:
  - Kacheln: übernehmbar · Fehler · Anzahl pro Sprache (gültige Zeilen)
  - alle Zeilen; Fehlerzeilen markiert, mit Grund-Chips
  - Tabs „Alle“ und „Nur Fehler“ per URL-Parameter
  - „Zurück“ führt zu Schritt 1 und verwirft die Vorschau
  - Knopf „n Gäste übernehmen“; bei 0 deaktiviert mit dem Text „Keine gültigen Zeilen“
  - Ein Stepper mit den Schritten 1–3 zeigt, wo Peter steht.
- Übernehmen:
  - eine Transaktion; vor jeder Anlage wird die E-Mail erneut geprüft, inzwischen vergebene Adressen werden übersprungen
  - Status „Nicht eingeladen“, keine Mail
  - danach ist die Vorschau aus der Session entfernt
  - Flash „70 Gäste importiert, 2 übersprungen.“ (Einzahl „1 Gast“); übersprungen = Fehlerzeilen + nachträglich doppelte
- Ohne Vorschau in der Session führen GET Vorschau und POST Übernehmen zurück zu Schritt 1.
- Rest:
  - Knopf „Importieren“ im Kopf der Gäste-Liste
  - Routen nur für ADMINISTRATOR, Service mit `@PreAuthorize`
  - POST + CSRF + PRG
  - `admin.*`-Keys
  - kein Inline-Style, kein Inline-Script
  - keine E-Mails oder Namen im Log

**Never:** Neben dem Original-Import keine weitere Datei speichern (kein Temp-File über die Multipart-Behandlung hinaus); kein Update bestehender Gäste; kein „Vorlage herunterladen“; keine Mails; keine neue Migration.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| CSV gültig | `;`-CSV, Windows-1252, 3 Zeilen mit Umlauten | Vorschau 3 übernehmbar, Umlaute korrekt; Übernehmen → 3 Haushalte „Nicht eingeladen“ | N/A |
| XLSX gemischt | 5 Zeilen: 1× kein Kreuz, 1× ohne E-Mail, Zeile 6 = E-Mail aus Zeile 2 | 2 übernehmbar, 3 Fehler mit „Rolle fehlt“, „E-Mail fehlt“, „E-Mail doppelt (Zeile 2)“ | N/A |
| Ankreuzen | Hochzeit `X`, Apéro `ja`, Ferien `1`, Wunschliste leer; andere Zeile Ferien `vielleicht` | erste Zeile Apéro+Hochzeit+Ferien; zweite Fehler „Ferien: ‚vielleicht‘ unklar“ | N/A |
| Altes Format | Spalte „Rollen“ statt der vier Rollen-Spalten, oder eine Rollen-Spalte fehlt | Schritt 1 mit Lese-Meldung | Redirect mit Flash |
| Admin-Spalte | zusätzliche Spalte „Administrator“ mit `x` | ignoriert, Gast ohne ADMINISTRATOR | N/A |
| Zweiter Import | Datei mit schon erfassten Adressen | diese Zeilen „E-Mail schon erfasst“, nicht übernommen | N/A |
| Unlesbar | `.pdf`, kaputte `.xlsx`, Spalte „Sprache“ fehlt, leere Datei | Schritt 1 mit Lese-Meldung, nichts in der Session | Redirect mit Flash |
| Zu gross | > 1 MB oder > 500 Datenzeilen | Schritt 1 mit Grenzen-Meldung | Redirect mit Flash |
| Keine gültige Zeile | alle Zeilen fehlerhaft | Knopf deaktiviert, „Keine gültigen Zeilen“ | N/A |
| Ohne Vorschau | POST Übernehmen ohne Session-Vorschau | Redirect Schritt 1, nichts angelegt | N/A |

</frozen-after-approval>

## Code Map

- `pom.xml` -- neu `org.dhatim:fastexcel-reader:0.20.4` (zieht aalto-xml und commons-compress nach) und `org.apache.commons:commons-csv:1.14.1`. Das Commons-Compress-Management von Spring Boot nicht übersteuern. Kein Enforcer oder Lizenz-Plugin vorhanden; JaCoCo ≥ 80 % gilt.
- `application.yaml` -- `spring.servlet.multipart.max-file-size: 1MB`, `max-request-size: 2MB` explizit. `MaxUploadSizeExceededException` → Schritt 1 mit Grenzen-Meldung (Handler im Import-Controller oder `@ControllerAdvice` nur für diesen Controller).
- `gaeste/service/` neu:
  - `ImportDateiLeser`: `.xlsx`/`.csv` → Kopf plus Rohzeilen (mit Zeilennummer), wirft `ImportUnlesbarException` bzw. eine Variante für die Grenzen
  - `GaesteImport`: `@Service`, `@PreAuthorize`; `ImportVorschau pruefen(String dateiname, InputStream)` und `ImportErgebnis uebernehmen(ImportVorschau)`, letzteres `@Transactional`
  - `ImportVorschau` und `ImportZeile`: Records, `Serializable` wegen der Session, `toString` ohne Namen und E-Mail
  - `ImportFehler`: Message-Key plus Argumente, damit der Grund-Text über `admin.properties` läuft
- Wiederverwenden:
  - `KontoVerwaltung.emailVergeben(email, null)`: kennt auch das Konfig-Admin-Konto
  - `GaesteVerwaltung.erfassen(GastDaten)`: legt Haushalt und Konto in einer Transaktion an
  - **Vor jedem `erfassen` `emailVergeben` prüfen**: Eine `EmailVergebenException` über die Proxy-Grenze würde die Import-Transaktion rollback-only markieren.
  - `Rolle` und `Sprache` (`common`): Einen Parser aus „DE“ gibt es nicht, also im Import einen eigenen bauen (`valueOf` ist case-sensitiv). `ROLLEN_REIHENFOLGE` (GaesteVerwaltung Z. 45) für die Badges.
- Grenzwerte wie in `GastFormular` (gaeste/web): `@Size(max=100)` für Name/Vorname, `@Email @Size(max=254)`. Prüfung im Service über `jakarta.validation.Validator` oder dieselben Regeln von Hand, ohne ein zweites, abweichendes Regelwerk.
- `gaeste/web/GaesteImportController` neu, `@RequestMapping("/admin/gaeste/import")`:
  - GET `""`: Schritt 1
  - POST `""`: `@RequestParam(name="datei", required=false) MultipartFile`; null oder leer → Lese-Meldung
  - GET `/vorschau?filter=fehler`
  - POST `/uebernehmen`
  - Session-Attribut über `HttpSession` (keine Session-Beans vorhanden). Flash-Muster wie `GaesteController` (`flash.addFlashAttribute("meldung", …)`).
- `templates/gaeste/import.html` (Schritt 1: Stepper, Formular `enctype="multipart/form-data"` mit `th:action` für CSRF) und `templates/gaeste/import-vorschau.html`, beide über `common/layout-admin :: seite`. In `liste.html` Z. 14 neben „+ Gast“ den Knopf „Importieren“.
- `admin.properties` (Präfix `admin.gaeste.import.*`), `static/css/admin.css` (Stepper, Ablagezone, Kacheln, Fehlerzeile).
- **Nicht ändern:** Migrationen, `GaesteVerwaltung.erfassen`, `KontoVerwaltung`, die bestehenden ITs ausser den Ergänzungen.
- **Tests:**
  - Unit-Tests für `ImportDateiLeser` und die Zeilenprüfung (Trennzeichen, Kodierungen, BOM, Kopf-Varianten, alle Fehlergründe). Testdateien unter `src/test/resources/import/`; die `.xlsx` im Test mit fastexcel (Writer als Test-Dependency) oder als kleine eingecheckte Datei.
  - `GaesteImportIT`, abstrakt plus MariaDB/PostgreSQL wie `GaesteVerwaltungIT`: übernehmen, nachträglich doppelt, zweiter Import, nichts gespeichert vor dem Übernehmen.
  - `GaesteSeitenIT`: Multipart über `MockMvc.multipart` mit CSRF, Vorschau, Filter, deaktivierter Knopf, Flash, Redirects.
  - `RollenmatrixIT` (Map `ROUTEN` ab Z. 78): die vier Routen. Ein leerer POST ohne Datei muss für den Admin einen Status von 200–399 liefern.

## Tasks & Acceptance

**Execution:**
- [x] `pom.xml`, `application.yaml` -- Bibliotheken und Upload-Grenzen.
- [x] `ImportDateiLeser`, `GaesteImport`, `ImportVorschau`, `ImportZeile`, `ImportFehler`, Exceptions -- Lesen, Prüfen, Übernehmen.
- [x] `GaesteImportController`, `import.html`, `import-vorschau.html`, `liste.html`, `admin.properties`, `admin.css` -- Oberfläche.
- [x] Tests wie im Code Map, inklusive aller Matrixfälle.

**Acceptance Criteria:**
- Given `./mvnw clean verify` mit Docker, then BUILD SUCCESS, Coverage ≥ 80 %, ArchUnit grün.
- Given Login als Admin und eine echte Excel-Datei sowie ein CSV-Export aus Excel, when ich beide importiere, then stimmen Vorschau, Flash, Liste, Tabs und Sidebar-Zahl, und vor dem Übernehmen liegt nichts in der Datenbank.

## Implementation Notes

- **Zu grosse Uploads (Abweichung vom Code Map):** Ein Handler im Controller oder ein `@ControllerAdvice` greift nicht. Der `CsrfFilter` liest `_csrf` per `getParameter` und löst damit Tomcats Multipart-Parsing aus. Bei > 1 MB antwortete Tomcat mit der eigenen 413-Seite (im IT nachgewiesen), auch mit `resolve-lazily`. Lösung: `common/UploadGrenzeFilter` steht in der Security-Kette vor dem `CsrfFilter`. Er parst Multipart-POSTs eingeloggter Benutzer über `StandardServletMultipartResolver` und fängt `MaxUploadSizeExceededException` ab. Danach leitet er per 302 auf dieselbe URL um, mit dem Flash `uploadZuGross`. Schritt 1 zeigt dann die Grenzen-Meldung. Im IT geprüft mit 1 MB + 1 KB, 3 MB und 8 MB. Die Grenzen `max-file-size: 1MB` und `max-request-size: 2MB` gelten wie vorgegeben. `ImportDateiLeser` prüft die 1 MB zusätzlich selbst.
- **„Importieren“** steht im Kopf der Liste auch im Empty State, denn dessen Text verweist auf den Import. „+ Gast“ erscheint wie bisher nur bei einer nicht leeren Liste, weil der Empty State selbst „+ Gast“ anbietet.
- **„Zurück“** ist ein Link auf GET Schritt 1. Jeder Aufruf von Schritt 1 verwirft eine vorhandene Vorschau, deshalb gibt es genau vier Routen.
- **Normalisierung:** `gaeste` darf `zugang.repository.Konto` nicht nutzen (ArchUnit). Deshalb bildet `ImportPruefung.normalisiereEmail` dieselbe Regel nach: `strip` und danach `toLowerCase(Locale.ROOT)`.
- **Regeln für Name, Vorname und E-Mail:** Der Record `ImportPruefung.Felder` trägt dieselben Bean-Validation-Annotationen wie `GastFormular` (`@NotBlank`, `@Size(100/100/254)`, `@Email`). Geprüft wird er mit `jakarta.validation.Validator`. Ein Verweis auf `GastFormular` ist nicht möglich, weil `service` nicht auf `web` zugreifen darf.
- **Rollen (Ankreuz-Spalten, nach Peters Änderung):** `ImportDateiLeser.Spalte` kennt die vier Rollen-Spalten. Im Kopf zählen Akzente, Leerraum und Gross-/Kleinschreibung nicht, das gilt für alle Spalten. `Rohzeile.kreuze` enthält die Zellwerte je Rolle. `ImportPruefung` wertet sie aus: leer = nein, `x`/`ja`/`1` = ja, ein anderer Wert ergibt `rolle.unklar.<ROLLE>` („Ferien: ‚vielleicht‘ unklar“; ein Key je Rolle, damit der Spaltenname aus `admin.properties` kommt). Ist keine Rolle angekreuzt, kommt zusätzlich „Rolle fehlt“, auch wenn die Zeile schon „unklar“-Gründe hat. Die Spalten „Administrator“ und „Rollen“ werden ignoriert. Weil eine Pflichtspalte fehlt, ergibt das alte Format die Lese-Meldung. Die Vorschau zeigt die angekreuzten Rollen als Badges, auch in Fehlerzeilen. Entfernt wurden `ImportZeile.rollenText`, das Komma-Parsing, `ImportPruefung.rolle()` sowie die Keys `rolle.unbekannt` und `rolle.administrator`.
- **CSV-Zeilennummern:** Ein Datensatz beginnt eine Zeile nach dem Ende des vorherigen (`getCurrentLineNumber`). Zellen mit Zeilenumbruch (Alt+Enter in Excel) verschieben die Nummern der folgenden Zeilen also nicht. Leere Zeilen bleiben als Datensatz erhalten und werden danach übersprungen.
- **Upload-Grenzen:** `file-size-threshold: 2MB` hält Uploads im Speicher, Tomcat legt also keine Temp-Datei an. `server.tomcat.max-swallow-size: 20MB` sorgt dafür, dass Uploads über 2 MB ein 302 mit Meldung bekommen und kein Verbindungsabbruch. Im IT mit 3 MB geprüft.
- **Übernehmen:** Das Session-Attribut wird vor dem Aufruf des Service entfernt. Ein paralleler Doppelklick findet dann keine Vorschau mehr.
- **`.gitattributes`:** `src/test/resources/import/** binary` hält die Testdateien byte-genau (Windows-1252, BOM, CRLF), sonst würde `eol=lf` sie umschreiben.
- **`RollenmatrixIT`:** Die neue Kategorie `ADMINISTRATOR_MIT_UMLEITUNG` deckt GET `/vorschau` ab. Ohne Session leitet diese Route den Admin um (302) statt 200 zu liefern.

## Spec Change Log

- **2026-12-20, Änderung durch Peter nach dem Browser-Check:**
  - **Auslöser:** Kommagetrennte Rollen sind beim Erstellen der Excel-Datei umständlich.
  - **Geändert:** Der eingefrorene Block (von Peter neu verhandelt) mit den Rollen als vier Ankreuz-Spalten, dem Lesefehler-Text und der Matrix (die Zeile „Admin-Rolle“ wird zu „Admin-Spalte“; neu sind „Ankreuzen“ und „Altes Format“).
  - **Vermiedener Zustand:** Tippfehler in Rollennamen und ein Komma in der CSV-Zelle.
  - **KEEP:** Alles andere bleibt unverändert: Leser (Kodierung, Trennzeichen, Zeilennummern), Upload-Grenzen, `UploadGrenzeFilter`, Session-Vorschau, Übernehmen samt Review-Patches, Templates und Stepper.

## Review Triage Log

| # | Quelle | Fund | Verdikt | Evidenz / Route |
|---|--------|------|---------|-----------------|
| 1 | VG, BH, ECH | Upload > 2 MB ungetestet. Über Tomcats `maxSwallowSize` (2 MB) kann die Verbindung abbrechen statt 302 + Meldung. | medium | Lücke vorgeprüft; Real-HTTP-Test nur mit 1 MB + 1 KB → **patch** (`server.tomcat.max-swallow-size` + Test ~3 MB) |
| 2 | BH, ECH | `file-size-threshold` 0 B: Tomcat schreibt den Upload (Personendaten) auf die Platte, Javadoc sagt „nie“. | low | Spring-Standard 0 B bestätigt; eine Konfig-Zeile → **patch** |
| 3 | BH | Filter wirkt auf jeden Multipart-POST eingeloggter Benutzer vor CSRF. | low | Einzige Multipart-Route ist der Import; Schaden ein Flash-Eintrag; Einschränkung wäre neuer Guard → reject |
| 4 | BH | Alle Lesefehler zeigen dieselbe Meldung. | false | Spec verlangt genau diese Meldung → reject |
| 5 | BH | „Nachname“, „Mail“ u. a. als Kopf abgelehnt. | false | Spec: feste Spalten, nur „Email“ als Variante → reject |
| 6 | BH, ECH | CSV-Zeilennummern verschieben sich nach mehrzeiliger Zelle. | low | `getRecordNumber()` zählt Datensätze; Spec verspricht Zeilen wie in der Datei; Notizspalte mit Alt+Enter plausibel → **patch** |
| 7 | BH, ECH | Zip-Bombe in `.xlsx`, leere Zeilen werden unbegrenzt gelesen. | low | Nur Admin lädt hoch; Fix wäre zusätzlicher Guard → reject |
| 8 | BH, ECH | Fehler in `uebernehmen` ohne Catch → Fehlerseite. | low | Nur bei DB-Fehler oder Wettlauf (#9); Alles-oder-nichts bleibt gewahrt; Catch wäre neue Verzweigung → reject |
| 9 | ECH | Doppelklick: zwei parallele POSTs, zweiter → `uk_konto_email` → 500. | medium | Vorschau erst nach dem Import aus der Session entfernt → **patch** (vorher entfernen) |
| 10 | ECH | Zweiter Tab lädt eine andere Datei, erster übernimmt diese. | low | Selbst herbeigeführt, Fix bräuchte Vorschau-ID → reject |
| 11 | BH | Rollback-Test prüft nur `isNotNull()`. | low | Test besteht bei jeder Ausnahme → **patch** |
| 12 | BH, ECH | Ungültige erste Zeile zählt als Erstvorkommen. | false | Spec: „Die erste Zeile der Datei bleibt gültig, jede weitere … doppelt“; Zeile n ist in der Vorschau sichtbar → reject |
| 13 | BH | Nicht-Text-Zellen in XLSX (Zahl, Formel) ungetestet. | maybe-false | Ob fastexcel bei Formeln den Cache-Wert liefert, wäre mit einer echten Excel-Datei zu klären; Namen/E-Mails sind Text; wäre höchstens low → reject |
| 14 | BH | GET Schritt 1 verwirft die Vorschau. | false | Spec: „Zurück“ verwirft die Vorschau → reject |
| 15 | BH | Eine DB-Abfrage pro Zeile; `normalisiereEmail` kopiert. | low | ≤ 1000 Index-Abfragen; `Konto` ist Entity in `zugang`, ArchUnit verbietet den Zugriff → reject |
| 16 | BH | Formel-Injektion bei späterem Export. | low | Kein Export vorhanden → reject |
| 17 | BH | Log ohne Ursache. | low | Nur Diagnose; nicht im Alltag → reject |
| 18 | ECH | `sep=;`-Zeile oder Titelzeile über dem Kopf. | low | Excel schreibt `sep=` nicht; Spec: Kopfzeile zuerst → reject |
| 19 | ECH | BOM + ungültiges UTF-8 → Ersatzzeichen. | low | Kaum erreichbar; neue Verzweigung → reject |
| 20 | ECH | Zu grosser Upload auf andere URI → Flash ignoriert. | false | Es gibt keine andere Multipart-Route → reject |
| 21 | ECH | Abgelaufene Session gilt im Filter als eingeloggt. | low | `ConcurrentSessionFilter` greift beim folgenden GET und führt zum Login; kein Datenzugriff → reject |

## Verification

**Commands:**
- `./mvnw clean verify` -- expected: BUILD SUCCESS, alle Tests grün (Docker muss laufen).

**Manual checks (if no CLI):**
- `docker compose up --build -d`, `/produktion/admin/gaeste` → Importieren: CSV aus Excel (`;`, Windows-1252) und `.xlsx` hochladen, Vorschau prüfen, übernehmen, zweiter Import meldet Duplikate.
