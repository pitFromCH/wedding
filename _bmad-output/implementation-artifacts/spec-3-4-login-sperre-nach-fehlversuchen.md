---
title: 'Story 3.4: Login-Sperre nach Fehlversuchen'
type: 'feature'
created: '2026-12-23'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '51713d0607c0cf269332c37258eb5f7e0eb5ad99'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Passwörter lassen sich beim Login beliebig oft durchprobieren. Der Zähler `fehlversuche` am Konto existiert seit Story 2.2, wird aber nie erhöht, und Gäste erfahren nicht, warum ein Login nicht geht.

**Approach:** `zugang` zählt Fehlversuche am Konto in der DB, erzwingt nach dem 3. eine Wartezeit von 5 Minuten und sperrt nach dem 5. das Konto. Die Login-Seite zeigt dafür eigene Meldungen.

**Entscheide (Planung):**
- Die Wartezeit beginnt nur mit dem 3. Fehlversuch in Folge. Danach sind zwei weitere Versuche möglich, der 5. sperrt. Die Meldung erscheint sofort beim 3. bzw. 5. Fehlversuch.
- Versuche während der Wartezeit werden abgelehnt, zählen nicht und verlängern sie nicht.
- Nicht gesperrte Konten ohne Passwort und unbekannte Adressen zählen nicht und zeigen die allgemeine Meldung.
- Die automatische Sperre beendet wie die manuelle (AD-7) alle Sessions des Kontos.
- Gesperrtes Konto (Peter): Jeder Login zeigt „Euer Konto ist gesperrt…“, auch mit falschem Passwort und bei Sperre durch den Admin. Damit gilt FR-5, die allgemeine Meldung aus Story 2.2 entfällt.
- Das Admin-Konto aus der Konfiguration (Peter) wird nie dauerhaft gesperrt: Ab dem 3. Fehlversuch beginnt mit jedem weiteren eine neue Wartezeit von 5 Minuten.

## Boundaries & Constraints

**Always:**
- Zähler und Ende der Wartezeit liegen am Konto in der DB, nie in der Session. Zeit über den `Clock`-Bean, in UTC.
- Parallele Versuche werden einzeln gezählt. Ein richtiges Passwort, das erst nach Beginn von Wartezeit oder Sperre fertig geprüft ist, wird abgelehnt.
- Ein erfolgreicher Login und das Setzen des Passworts über den Link stellen Zähler und Wartezeit auf null, „Reaktivieren“ ebenso.
- Texte in vier Sprachen, am Formular als Fehler (`role="alert"`, `aria-describedby`); das Formular bleibt sichtbar. DE: „Zu viele Versuche. Bitte wartet 5 Minuten und versucht es dann nochmals.“ / „Euer Konto ist gesperrt. Bitte meldet euch bei uns.“
- Logs nennen nur die Konto-ID, nie Adresse oder Passwort.

**Never:**
- Kein „Passwort vergessen“ (Story 3.5), keine Sperre nach IP-Adresse, keine Benachrichtigung an den Admin.
- Bestehende Migrationen nicht ändern. Vorschau-Gate und `VorschauSperre` bleiben unverändert.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| 1.–2. Fehlversuch | falsches Passwort | „E-Mail oder Passwort stimmt nicht.“ | – |
| 3. Fehlversuch | Zähler war 2 | Meldung „Zu viele Versuche…“, Wartezeit 5 Min. | – |
| In der Wartezeit | richtiges oder falsches Passwort | dieselbe Meldung, Zähler unverändert | – |
| Nach 5 Minuten | richtiges Passwort | eingeloggt, Zähler 0 | – |
| 4. Fehlversuch | nach der Wartezeit, falsch | allgemeine Meldung, keine neue Wartezeit | – |
| 5. Fehlversuch | Zähler war 4 | Konto gesperrt, Sessions beendet, Meldung „gesperrt“, Gäste-Liste „Gesperrt“ | – |
| Gesperrt | Sperre automatisch oder durch Admin, beliebiges Passwort | Meldung „gesperrt“, nicht eingeloggt | – |
| Admin-Konto | 3., 4., 5. … Fehlversuch, jeweils nach der Wartezeit | jedes Mal neue Wartezeit, nie gesperrt | – |
| Reset | 2 Fehlversuche, dann Erfolg | Zähler 0 | – |
| Reaktiviert | Admin reaktiviert | Login sofort möglich, Zähler 0 | – |
| Unbekannte Adresse | beliebig oft | immer die allgemeine Meldung | – |

</frozen-after-approval>

## Code Map

- `zugang/repository/Konto.java` -- `gesperrt`, `fehlversuche`, `sperren()`, `reaktivieren()`; neu Ende der Wartezeit und Methoden für Fehlversuch und Erfolg. `@Version` bleibt. Hibernate schreibt alle Spalten, darum Zähler nicht per Bulk-Update an der Version vorbei ändern.
- `zugang/repository/KontoRepository.java` -- `findByEmail`; neu eine Suche mit `PESSIMISTIC_WRITE` für das Zählen.
- `db/migration/` -- letzte ist V5; neu V6 mit einer nullbaren `TIMESTAMP`-Spalte an `konto`, Portabilitätsregeln in V1.
- `zugang/service/KontoDetailsService.java` -- wirft heute für „kein Passwort“ und „gesperrt“ `UsernameNotFoundException`; liefert `KontoBenutzer` (Profilsprache, `common`).
- `zugang/service/KontoVerwaltung.java` -- `sperren` (l.117), `sitzungenBeenden`/`nachCommit` (privat, wiederverwenden statt kopieren), `kontoAusserAdmin` (l.211, erkennt das Admin-Konto über `AdminKontoAnlage.Eigenschaften`). `@PreAuthorize` auf der Klasse: das Zählen braucht einen eigenen Service.
- `zugang/service/LinkEinloesung.java` -- `einloesen` setzt das Passwort, dort Zähler zurücksetzen.
- `common/SicherheitsKonfiguration.java` -- `formLogin` mit `failureUrl(LOGIN_FEHLER)`; neu je nach Ausnahme `/login?fehler`, `?wartezeit`, `?gesperrt`. `common` importiert keinen Fachbereich, eigene Ausnahmetypen also in `common` oder aus Spring Security.
- `common/LoginController.java`, `templates/login.html` -- Parameter `fehler`, Element `login-fehler`; neue Meldungen gleich einbinden, nur eine gleichzeitig.
- `messages*.properties` -- `login.*`; Text „gesperrt“ gibt es als `link.gesperrt.text`.
- `common/VorschauSperre.java` -- nur Vorbild für Zeitlogik.
- Tests: `common/LoginIT.gesperrtesKontoKannSichNichtEinloggen` prüft heute die allgemeine Meldung, neu die Meldung „gesperrt“. Stellbare Uhr als Muster in `common/SeitenIT` (l.64). DB-ITs nach Muster `zugang/LinkEinloesungIT` + `…MariaDbIT`/`…PostgresIT`, HTTP nach `zugang/LinkSeitenIT`.

## Tasks & Acceptance

**Execution:**
- [x] `db/migration/V6__login_wartezeit.sql`, `Konto.java`, `KontoRepository.java` -- Spalte, Zustandslogik, Suche mit Sperre -- Datenbasis.
- [x] `zugang/service/` -- Service für Fehlversuch/Erfolg und Prüfung im Authentifizierungsablauf (vor und nach dem Passwortvergleich) -- Kern.
- [x] `KontoVerwaltung.java`, `LinkEinloesung.java` -- Sessions beim automatischen Sperren beenden, Zähler zurücksetzen.
- [x] `SicherheitsKonfiguration.java`, `LoginController.java`, `login.html`, `messages*.properties` -- Meldungen.
- [x] Tests -- Unit-Test der Zustandslogik (Grenze genau bei 5 Minuten); Service-IT gegen MariaDB und PostgreSQL inkl. paralleler Versuche; HTTP-IT für alle Matrix-Zeilen; `LoginIT` anpassen.

**Acceptance Criteria:**
- Given ein neuer Browser ohne Cookies, when das Konto in der Wartezeit ist, then gilt sie auch dort.
- Given fünf parallele Logins mit falschem Passwort, then sind höchstens drei gezählt und das Konto ist in der Wartezeit, nicht gesperrt.
- Given ein eingeloggter Gast, when jemand sein Konto durch 5 Fehlversuche sperrt, then ist seine Session beendet.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests grün, JaCoCo liegt bei mindestens 80 % und ArchUnit ist grün.

## Implementation Notes

- Zähler und Wartezeit erhöhen `@Version` nicht (`@OptimisticLock(excluded = true)`), `@DynamicUpdate` verhindert das Überschreiben mit altem Stand. Die Sperre erhöht die Version weiterhin.
- `LinkEinloesung.einloesen` liest das Konto darum mit Zeilensperre, sonst überlebte eine gleichzeitig begonnene Wartezeit das neue Passwort.
- `GaesteSeitenIT.sperrenBeendetSessionsUndVerhindertLogin` erwartet neu ebenfalls die Meldung „gesperrt“.
- Verifikation: `./mvnw clean verify` am 2026-12-23, 480 Tests, 0 Fehler, 0 übersprungen. Browser-Check durch Peter am 2026-12-23 bestanden.

## Spec Change Log

## Review Triage Log

| Review | Befund | Urteil | Beleg | Weg |
|---|---|---|---|---|
| blind | Fehlversuche erhöhen `@Version`, Bearbeiten-Formular läuft in Konflikt | medium | `KontoVerwaltung.aendern` vergleicht die Formularversion; jeder Zählerstand erhöht sie. Von aussen auslösbar. | patch P1 |
| blind | `loeschen` ohne Zeilensperre | medium | Lädt mit `findById`; `GaesteController.ausfuehren` fängt den Konflikt nicht ab, also 500. | patch P2 |
| blind | `einloesen` kollidiert mit Fehlversuch | low | `findById`, dann BCrypt, dann Flush: Versionskonflikt möglich, vom `LinkController` abgefangen. Gleiche Ursache wie P1. | patch P1 |
| blind | Altes Passwort gelingt bei gleichzeitigem Passwortwechsel | low | Real, aber nur während eines BCrypt-Vergleichs; Behebung braucht Hash-Weitergabe. | verworfen |
| blind | Session überlebt gleichzeitige Sperre | low | Fenster zwischen Commit von `erfolg` und Registrierung der Session; gab es bei der manuellen Sperre schon. Nachprüfung wäre zusätzliche Logik. | verworfen |
| blind | Zähler läuft nie ab | false | Vorgabe ist „in Folge“; zurück auf null nur durch Erfolg, neues Passwort oder Reaktivieren. | verworfen |
| blind | 4. Fehlversuch ohne Warnung | false | Matrix-Zeile „4. Fehlversuch“ verlangt die allgemeine Meldung. | verworfen |
| blind | Meldungen verraten Konten | false | Kein Defekt: FR-4/FR-5 verlangen die Meldungen, Peter hat A gewählt und den Hinweis dazu bekommen. | verworfen |
| blind | Aussperren durch Dritte, kein Notfallablauf | medium | Folge des Entscheids (keine IP-Sperre). Der Admin kann mit einem Versuch alle 5 Minuten hingehalten werden; `docs/betrieb.md` beschreibt keinen Ausweg. | defer |
| blind | `aria-invalid` auch bei Wartezeit/Sperre | low | `login.html` setzt es bei jedem Fehler; direkte Korrektur. | patch P3 |
| blind | „5 Minuten“ fest im Text | false | Wortlaut ist in der Spec vorgegeben, die Dauer ist nicht konfigurierbar. | verworfen |
| blind | Login nutzt `link.gesperrt.text` | false | Gleiche Aussage, gemäss Code Map gewollt wiederverwendet. | verworfen |
| blind | Nebenläufigkeit zu wenig getestet | medium | Parallele Tests nur mit Fehlversuchen; `ADMINISTRATOR`-Rolle ohne Konfiguration ist laut Entscheid sperrbar. | patch P4 |
| blind | Überlange Javadoc-Zeilen | low | `LinkEinloesung`, `Konto`, `login.html`; direkte Korrektur. | patch P5 |
| edge | DB-Fehler im Login gibt 500 | false | Bei einem Datenbankfehler ist die Fehlerseite richtig; „Passwort stimmt nicht“ wäre falsch. | verworfen |
| edge | `loeschen` ohne Zeilensperre | medium | Wie oben. | patch P2 |
| edge | Zähler erhöht `@Version` | medium | Wie oben. | patch P1 |
| edge | Session nach Sperre registriert | low | Wie oben. | verworfen |
| edge | Altes Passwort beim Wechsel über den Link | low | Wie oben. | verworfen |
| edge | `ADMIN_EMAIL` gewechselt bei Zähler ≥ 4 | low | Real, aber sehr selten; der neue Admin kann reaktivieren. | verworfen |
| edge | MariaDB rundet auf Sekunden | low | Wartezeit endet höchstens 1 s früher, ohne Folge. | verworfen |
| verification | Zeilensperre in `sperren`/`reaktivieren` ungetestet | medium | Wie eingereicht. | patch P4 |
| verification | `loeschen` übernimmt die Zeilensperre nicht | medium | Wie eingereicht. | patch P2 |
| verification | Zeilensperre in `erfolg` nur sequenziell getestet | medium | Wie eingereicht; Spec-Regel wäre ungeschützt. | patch P4 |
| verification | `istAdminKonto` ohne Test mit Grossbuchstaben | medium | Wie eingereicht. | patch P6 |
| verification | Zähler erhöht `@Version` | medium | Wie oben. | patch P1 |
| verification | Javadoc `KontoAnsicht.fehlversuche` veraltet | low | Zähler wird auch bei Erfolg und neuem Passwort zurückgesetzt. | patch P5 |

## Verification

**Commands:**
- `./mvnw clean verify` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- `docker compose up --build -d`: als Testgast 3-mal falsch einloggen → Wartehinweis, auch mit richtigem Passwort. Nach 5 Minuten 2-mal falsch → „gesperrt“, Gäste-Liste zeigt „Gesperrt“. Reaktivieren → Login geht.
