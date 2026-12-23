---
title: 'Story 3.5: Passwort vergessen'
type: 'feature'
created: '2026-12-23'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: '6a386dcfc9acdbb6b7a9a59e43254b2b4e2c46bb'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Wer sein Passwort vergessen hat, kommt heute nur mit Hilfe des Brautpaars wieder hinein. Ein neuer Link lässt sich nur im Admin-Bereich senden, und nur für Konten ohne Passwort.

**Approach:** Die Login-Seite bekommt den Link „Passwort vergessen?“. Er führt zu einem Formular mit der E-Mail-Adresse. Die Antwort ist immer gleich; berechtigte Konten erhalten per Mail einen Magic Link und setzen darüber ein neues Passwort.

**Entscheide (Planung):**
- Die Mail geht über den Scheduler hinaus (Intervall 10 s), nie direkt in der Anfrage. Sonst verriete die Antwortzeit, ob die Adresse existiert.
- Zeitfenster: Standard 15 Minuten. Es zählt die letzte selbst angeforderte Link-Mail; vom Admin gesendete Links und fehlgeschlagene Mails zählen nicht.
- Die Mail beginnt mit „Hallo“ ohne Namen, weil `zugang` den Namen nicht kennt und das Admin-Konto keinen Haushalt hat.
- Auch das Admin-Konto kann sein Passwort so zurücksetzen und landet danach auf `/admin`, Gäste auf `/gast`.
- Berechtigt (Peter) sind nicht gesperrte Konten, die ein Passwort haben oder schon einmal einen Link bekommen haben, auch wenn er abgelaufen ist. Noch nicht eingeladene Gäste bekommen nichts, sonst fielen sie aus dem Massenversand (3.6).
- Nach dem Setzen des neuen Passworts enden alle anderen Sessions des Kontos (Peter); nur das aktuelle Gerät ist eingeloggt.

## Boundaries & Constraints

**Always:**
- Antwort immer „Falls diese Adresse bei uns hinterlegt ist, bekommt ihr gleich eine E-Mail.“, mit Post/Redirect/Get. Nur eine leere oder formal ungültige Adresse gibt einen Fehler am Feld.
- Link-Regeln wie bisher: 14 Tage gültig, einmal verwendbar, ein neuer macht ältere beim Versand ungültig. Prioritaet EINZEL.
- Mail in der Profilsprache, Seite in der gewählten Sprache; Texte in vier Sprachen. Mail als HTML mit Text-Alternative, ohne Orte und Passwörter, mit dem Hinweis, dass man sie ignorieren kann, wenn man sie nicht angefordert hat.
- Parallele Anfragen für dasselbe Konto ergeben höchstens einen Auftrag pro Zeitfenster.
- Logs nennen nur Konto- und Auftrags-ID, nie Adresse oder Token.

**Never:**
- „Neuen Link senden“ im Admin bleibt für Konten mit Passwort gesperrt.
- Keine Begrenzung nach IP-Adresse, kein Captcha, keine Anzeige der letzten Anforderung im Admin.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Konto mit Passwort | Adresse, auch mit Grossbuchstaben | neutrale Antwort, ein Auftrag, Mail mit Link | – |
| Ohne Passwort, Link abgelaufen | Adresse | neutrale Antwort, ein Auftrag, Mail mit neuem Link | – |
| Noch nie eingeladen | Adresse | neutrale Antwort, kein Auftrag, Status bleibt „Nicht eingeladen“ | – |
| Unbekannte Adresse | beliebig | neutrale Antwort, kein Auftrag | – |
| Gesperrtes Konto | Adresse | neutrale Antwort, kein Auftrag | – |
| Sperre nach dem Auftrag | vor dem Versand | keine Mail, alte Links unverändert | Auftrag `FEHLGESCHLAGEN` |
| Zweite Anfrage | im Zeitfenster | neutrale Antwort, kein zweiter Auftrag | – |
| Nach dem Zeitfenster | erneute Anfrage | neuer Auftrag, alter Link wird ungültig | – |
| Mail fehlgeschlagen | erneute Anfrage im Zeitfenster | neuer Auftrag | – |
| Leere/ungültige Adresse | „abc“ | Fehler am Feld, Eingabe bleibt | – |
| Link einlösen | neues Passwort | altes Passwort ungültig, Fehlversuche 0, hier eingeloggt, andere Sessions beendet; Rollen und Haushalt unverändert | – |

</frozen-after-approval>

## Code Map

- `versand/service/Versand.java` -- `neuerLinkAuftrag` als Muster; neu ein Auftrag für „Passwort vergessen“ mit Zeitfenster. `sende` rendert heute immer `vorlagen.magicLink`, neu je nach `MailTyp`.
- `versand/repository/` -- `MailTyp` (Spalte VARCHAR(30), keine Migration nötig), `MailAuftrag.magicLink` verlangt einen Vornamen, `MailAuftragRepository` für die Suche nach dem letzten Auftrag des Kontos.
- `versand/service/LinkErzeuger.java`, `zugang/service/MagicLinks.java` -- `erzeuge` lehnt Konten mit Passwort ab; für den neuen Typ zulassen, sonst unverändert.
- `versand/service/MailVorlagen.java`, `templates/mail/magic-link.html|txt` -- Aufbau und Kopfbild wiederverwenden, Texte `mail.link.*` nicht ändern.
- `versand/service/VersandEigenschaften.java`, `application.yaml` (l.95-108), `.env.example`, `docs/betrieb.md` -- Zeitfenster konfigurierbar, Muster `APP_VERSAND_INTERVALL`.
- `zugang/repository/KontoRepository.findeMitSperre(email)` -- Zeilensperre zum Serialisieren paralleler Anfragen; Auftrag entsteht in eigener Transaktion (`REQUIRES_NEW`), während die Sperre gehalten wird. Danach nichts am Konto ändern.
- `zugang/service/LinkEinloesung.java` -- `einloesen` setzt das Passwort und die Fehlversuche zurück; `Sitzungen.beendenNachCommit(email)` ist vorhanden. `LinkController` meldet erst danach an (`Anmeldung`), leitet heute fest auf `/gast`.
- `common/SicherheitsKonfiguration.java` -- nicht aufgeführte Pfade sind offen; `AbgelaufenesFormular.zielFuer` braucht den neuen Pfad (abgelaufene Session → zurück zum Formular). `common` importiert keinen Fachbereich.
- `templates/login.html`, `common/LoginController.java`, `templates/link/passwort-setzen.html` -- Karte `gast-karte gast-login`, Feldfehler mit `aria-*`.
- Abhängigkeiten: `zugang → versand`, nie umgekehrt; `web` nicht auf `repository` (ArchUnit).
- Tests: `common/RollenmatrixIT` (neue Routen eintragen), `BundleTest`, `TemplateRegelnTest`, `versand/VersandIT` und `zugang/LinkEinloesungIT` (beide DBs), `zugang/LinkSeitenIT`, `testbasis/{Mailpit,UhrKontext,Testdaten}`.

## Tasks & Acceptance

**Execution:**
- [x] `versand/` -- Mailtyp, Auftrag mit Zeitfenster, Vorlage, Konfiguration samt `.env.example` und `docs/betrieb.md` -- Versand.
- [x] `zugang/service/` -- Service für die Anforderung, `MagicLinks` und `LinkEinloesung` anpassen -- Regeln.
- [x] `zugang/web/`, `templates/`, `common/SicherheitsKonfiguration.java`, `messages*.properties` -- Seite `/passwort-vergessen`, Link auf der Login-Seite, Ziel nach Rolle -- Oberfläche.
- [x] Tests -- Service-IT gegen MariaDB und PostgreSQL inkl. paralleler Anfragen; HTTP-IT über alle Matrix-Zeilen mit Mailpit, Mail in vier Sprachen; Rollenmatrix.

**Acceptance Criteria:**
- Given bekannte, unbekannte und gesperrte Adresse, when ich sie absende, then sind Status, Weiterleitung und Seite gleich.
- Given ein Konto in der Login-Wartezeit, when der Gast über den neuen Link ein Passwort setzt, then ist er sofort eingeloggt.
- Given das Admin-Konto, when es über den Link ein Passwort setzt, then landet es auf `/admin`, und ein Neustart der App ändert das Passwort nicht.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests, ArchUnit und JaCoCo (≥ 80 %) grün.

## Implementation Notes

- `PasswortVergessen.anfordern` läuft über einen App-weiten Lock (eine App-Instanz), ohne Zeilensperre und ohne äussere Transaktion, abweichend von der Code Map: Der Versand hält die Konto-Zeile während SMTP (Fremdschlüssel von `magic_link`); mit Zeilensperre würde eine langsame Mail alle Anfragen aufhalten und die Antwortzeit das Konto verraten. So braucht jede Anfrage nur eine DB-Verbindung gleichzeitig. Ein Unterschied von wenigen Millisekunden (Auftrag speichern) bleibt.
- Zeitfenster: Ein Auftrag, der offen oder in Versand ist, blockiert immer, danach zählt der Zeitpunkt des Versands.
- Variable: `APP_VERSAND_PASSWORT_VERGESSEN_FENSTER` (Vorgabe `PT15M`), auch in beiden `compose.yaml` durchgereicht.

- Verifikation: `./mvnw clean verify` am 2026-12-23, 524 Tests, 0 Fehler, 0 übersprungen. Browser-Check durch Peter am 2026-12-23 bestanden.
- Ergänzung nach dem Browser-Check (Entscheid Peter, 2026-12-23): Die Seite „Link nicht mehr gültig“ verweist mit „Neuen Link selbst anfordern“ auf „Passwort vergessen“; FR-11, Epic und UX nachgeführt, zurückgestellter Punkt erledigt. Voller Build danach grün.

## Spec Change Log

## Review Triage Log

| Review | Befund | Urteil | Beleg | Weg |
|---|---|---|---|---|
| blind | Langsamer SMTP-Versand blockiert „Passwort vergessen“ für alle | medium | `Versand.sende` fügt vor `smtp.send` den `magic_link` mit Fremdschlüssel auf `konto` ein; die Sperre darauf hält bis zum Ende, `findeMitSperre` wartet und hält dabei den App-weiten Lock. | patch P1 |
| blind | Ausnahmen in `anfordern` verraten die Adresse | low | Ohne Zeilensperre (P1) bleibt nur ein Datenbankausfall, der auch unbekannte Adressen trifft. | verworfen |
| blind | Javadoc zur Antwortzeit zu stark | low | Einige Millisekunden Unterschied bleiben; Text korrigieren. | patch P1 |
| blind | Lock ohne Zeitlimit | low | Nach P1 schützt er nur kurze Abfragen, kein Stau in der Praxis. | verworfen |
| blind | Seite „Link nicht mehr gültig“ nennt die neue Möglichkeit nicht | medium | Text und Aktion sind durch FR-11 festgelegt („meldet euch bei uns“, „Zur Homepage“); der Weg über das Login funktioniert. | defer |
| blind | Gleichzeitiger Login mit altem Passwort überlebt | low | Wie in 3.4: nur während eines BCrypt-Vergleichs. | verworfen |
| blind | Zeitfenster nicht validiert | medium | `PT0S`, negative Werte oder `15` (= 15 ms) heben die Begrenzung unbemerkt auf. | patch P2 |
| blind | Kein Index für die Fensterabfrage | low | Wenige hundert Aufträge, Abfrage ist auch ohne Index schnell; bräuchte eine Migration. | verworfen |
| blind | Keine Mail nach dem Passwortwechsel | false | Neue Funktion, von keiner Anforderung verlangt. | verworfen |
| blind | Link-Seite mit Text der Erst-Einladung | false | „Wählt ein Passwort. Damit meldet ihr euch später … an“ stimmt auch beim Zurücksetzen. | verworfen |
| blind | Bestätigung ohne nächsten Schritt | false | Wortlaut ist festgelegt; der Link zur Anmeldung ist vorhanden. | verworfen |
| blind | Uneinheitliche Wortwahl EN/FR/IT | low | EN-Titel ohne Fragezeichen, FR mischt „définir“ und „choisir“; IT folgt `link.titel`. | patch P3 |
| blind | Testlücken | medium | Berechtigter Teil deckt sich mit den Befunden der Verifikation; Ausnahmefall und Header ohne eigenen Nutzen. | patch P4 |
| blind | Pfad doppelt definiert | low | `SicherheitsKonfiguration.PASSWORT_VERGESSEN` und `PasswortVergessenController.PFAD`; direkte Korrektur. | patch P5 |
| verification | Fenster ab Versand nicht getestet | medium | Wie eingereicht. | patch P4 |
| verification | `IN_VERSAND` nicht getestet | medium | Wie eingereicht. | patch P4 |
| verification | Nur ungültige Links nicht getestet | medium | Wie eingereicht. | patch P4 |
| verification | Konfiguriertes Fenster nur mit Vorgabe getestet | medium | Wie eingereicht. | patch P4 |
| edge | Langsamer SMTP-Versand blockiert | medium | Wie oben. | patch P1 |
| edge | Alter Auftrag in `IN_VERSAND` blockiert nicht | medium | Abfrage vergleicht dann `erstelltAm`; nach langem Warten entsteht ein zweiter Auftrag. | patch P6 |
| edge | Passwort über älteren Link gesetzt, Auftrag noch offen | low | Höchstens 10 s bis zum Scheduler; der Link geht an die richtige Adresse. | verworfen |
| edge | Gleichzeitiger Login mit altem Passwort überlebt | low | Wie oben. | verworfen |
| edge | Zeitfenster nicht validiert | medium | Wie oben. | patch P2 |
| edge | Sprachwechsel auf der Bestätigung zeigt wieder das Formular | low | Gilt für alle Seiten mit Parametern; Behebung betrifft den gemeinsamen Umschalter. | verworfen |
| edge | Antwortzeit während des Versands auffällig | medium | Folge derselben Sperre. | patch P1 |

## Verification

**Commands:**
- `./mvnw clean verify` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- `docker compose up --build -d`: Login › „Passwort vergessen?“ › Adresse eines Testgasts. Mail in Mailpit (`http://localhost:8025`) öffnen, neues Passwort setzen → eingeloggt; das alte Passwort geht nicht mehr.
