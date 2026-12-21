---
title: 'Story 3.2: Passwort über den Magic Link setzen'
type: 'feature'
created: '2026-12-21'
status: 'done'
route: 'dispatch'
review_loop_iteration: 0
baseline_commit: 'bee071c9c89e06eb3648f3da738d6049af5c8989'
context:
  - '{project-root}/_bmad-output/implementation-artifacts/epic-3-context.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Der Link aus der Einladungsmail (Story 3.1) führt auf die 404-Seite. Gäste können kein Passwort setzen und kommen nicht in ihren Bereich, und nach dem Login landet ein Gast heute auf `/` statt auf `/gast`.

**Approach:** `zugang` bekommt die öffentliche Seite `/link/{token}`. GET prüft den Link und zeigt „Passwort setzen“ (`guest-login-card`), POST setzt das Passwort, löst den Link ein und meldet den Gast programmatisch an. `inhalte` bekommt `/gast` mit Begrüssung und Abmelden. Nach dem Login gehen Gäste auf `/gast`, der Admin weiterhin auf `/admin`.

**Entscheide (Planung):**
- Die Seite erscheint bei gültigem Link in der Profilsprache des Kontos, solange kein `?lang=` gewählt ist, weil auch die Mail in dieser Sprache kommt. Der Sprachumschalter bleibt aktiv.
- Kein „Anzeigen“-Knopf am Passwortfeld (in der UX offen, bräuchte JavaScript). Der Hinweis „mindestens 10 Zeichen“ steht immer sichtbar unter dem Feld.
- Vorschau-Gate bleibt vor `/link`, `/login` und `/gast` (Peter, Option A): Bis zum Go-live löst nur ein, wer das Vorschau-Passwort kennt, der Gate-Umweg führt zurück auf den Link. Echte Einladungen erst nach dem Go-live. Keine Änderung am Gate.
- `/gast` vorläufig: „Willkommen“, Namen „Jana & Claudio“, ein Satz und „Abmelden“. Story 3.3 ersetzt das durch die Bereiche.

## Boundaries & Constraints

**Always:**
- Den Link per SHA-256-Hash nachschlagen (`MagicLinks.hash`). Gültig heisst: nicht ungültig, nicht eingelöst, `gueltig_bis` liegt in der Zukunft (UTC).
- Passwort: mindestens 10 Zeichen, höchstens 72 Bytes UTF-8 (bcrypt), beide Felder gleich. Fehler am Feld mit `aria-invalid`/`aria-describedby`, Fokus auf das erste fehlerhafte Feld, Passwörter werden nie wieder ins Formular geschrieben. Bei einem Fehler wird nichts gespeichert und der Link bleibt gültig.
- Einlösen in einer Transaktion: den Link bedingt einlösen (`UPDATE … SET eingeloest_am=? WHERE id=? AND eingeloest_am IS NULL AND ungueltig=false AND gueltig_bis>?`, gibt 0 zurück → gilt als ungültig), alle übrigen Links des Kontos ungültig machen, Passwort mit dem `PasswordEncoder` hashen und speichern. Gesperrt wird bei GET und POST geprüft.
- Danach die Anmeldung wie beim Form-Login: neue Session-ID (Fixation-Schutz), SecurityContext über `HttpSessionSecurityContextRepository` speichern, die Session in der `SessionRegistry` registrieren (Principal wie bei `KontoDetailsService`, damit das Beenden bei Sperre und Rollenwechsel greift), Redirect auf `/gast`.
- Fehlerseiten im Stil `guest-error-page` (`fehlerkarte`) mit „Zur Homepage“ und Sprachumschalter. Ein ungültiger Link antwortet mit HTTP 410, ein gesperrtes Konto mit HTTP 403.
- Ein POST auf `/link/*` mit abgelaufener Session oder fehlendem CSRF-Token leitet auf dieselbe `/link/{token}`-Seite um, nicht auf eine 403 (Muster `AbgelaufenesFormular`).
- Logs enthalten nur die Konto-ID, nie Token, Adresse oder Passwort.
- Alle Gast-Texte stehen als Message-Keys in allen vier Sprachen, Ton „ihr“, Schweizer Schreibweise.

**Never:**
- Keine Login-Sperre und kein Fehlerzähler (Story 3.4), kein „Passwort vergessen“ (Story 3.5), keine Bereiche auf `/gast` (Story 3.3).
- Keine Änderung der Meldung beim Login eines gesperrten Kontos (Konflikt aus der Epic-2-Retro, wird in Story 3.4 entschieden).
- `KontoVerwaltung` nicht anonym aufrufbar machen. Das Einlösen läuft über einen eigenen Service ohne `@PreAuthorize`.
- Keine Flyway-Migration, die Spalten aus V5 reichen.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Seite öffnen | gültiger Link, Konto FR | 200, „Passwort setzen“ auf Französisch, zwei Felder, Hinweis 10 Zeichen | – |
| Setzen | 2× gleiches Passwort, 12 Zeichen | Hash gespeichert, Link eingelöst, Status „Passwort gesetzt“, eingeloggt, 302 auf `/gast` mit Begrüssung | – |
| Zu kurz / ungleich / > 72 Bytes | POST mit ungültigem Passwort | 200, Fehler am Feld, nichts gespeichert, Link weiter gültig | Feldmeldung |
| Verwendet / abgelaufen / ersetzt / unbekannt | Link eingelöst, 15 Tage alt, durch neueren ersetzt oder unbekanntes Token | 410, „Dieser Link ist nicht mehr gültig. Meldet euch bei uns – wir schicken euch gerne einen neuen.“ | – |
| Gesperrt | gültiger Link, Konto gesperrt (GET oder POST) | 403, „Euer Konto ist gesperrt. Bitte meldet euch bei uns.“, Passwort unverändert | – |
| Doppelter POST | zweiter POST mit demselben Token | 410 | – |
| Login danach | Gast meldet sich mit E-Mail und Passwort an | 302 auf `/gast`; der Admin weiterhin auf `/admin` | – |

</frozen-after-approval>

## Code Map

- `common/SicherheitsKonfiguration.java` -- eine Chain (l.72). `/gast/**` braucht eine Anmeldung, `anyRequest().permitAll()` lässt `/link/**` schon offen. Konstante `GAST_START` (l.60-69). `ZielNachRolle` (l.254-283): Nicht-Admins gehen heute auf den gespeicherten Request, sonst auf `/`, neu auf `/gast`. `AbgelaufenesFormular` (l.161-241): `/link/*` → Redirect auf denselben Pfad ergänzen. Beans `SessionRegistry` (l.110) und `PasswordEncoder` (l.143).
- `zugang/service/KontoDetailsService.java` -- Muster für den Principal (`User.withUsername(email)`, Rollen `ROLE_x`). Für die Registry denselben Principal verwenden.
- `zugang/repository/Konto.java` -- `passwortHash` hat noch keinen Setter, neu `setzePasswort(String hash)`. Felder `gesperrt`, `sprache`, `rollen`.
- `zugang/repository/MagicLink.java` + `MagicLinkRepository` -- `verwendbar(Instant)`, `findByTokenHash`, `machUngueltig(kontoId)`. Neu ist das bedingte Einlösen (`@Modifying`-Query).
- `zugang/service/MagicLinks.java` -- `static hash(token)` l.74, die Klasse ist package-private. Den neuen Service ins selbe Paket legen.
- `zugang/web/` (neu `LinkController`) -- `GET/POST /link/{token}`, Token nur über die Pfadvariable. Muster für Formular und CSRF: `common/LoginController.java` + `templates/login.html` (`.gast-karte gast-login`, `.gast-formular__feld/__label/__eingabe/__fehler`, `.gast-knopf`, `.gast-login__hinweis`).
- `common/SprachKonfiguration.java` -- `lang` vor Cookie `sprache` vor Accept-Language. Die Profilsprache gilt nur, wenn kein `lang` gesetzt ist (z. B. als Locale fürs Rendern).
- `templates/common/layout-gast.html` (`seite(titel, inhalt)`), `common/fragmente.html` (`fehlerkarte(titel, text)`, `sprachumschalter` mit Pfad ohne Query, für Token im Pfad unkritisch, `abmelden-gast`). `templates/error/403.html` als Vorlage für die Fehlerkarte.
- `inhalte/web/` (neu `GastController`, `GET /gast`) + `templates/gast/start.html`.
- `messages*.properties` -- neue Präfixe `link.*` und `gast.*`. `BundleTest`: gleiche Keys in allen vier Sprachen, keine leeren Werte, jeder `#{key}` existiert. `TemplateRegelnTest`: keine Styles, keine absoluten Pfade.
- `common/RollenmatrixIT.java` -- `ROUTEN` (l.83-114) und `Zugriff` (l.63-80). `GET/POST /link/{token}` und `GET /gast` brauchen neue Zugriffsarten (öffentlich mit 410 bei unbekanntem Token bzw. nur angemeldet). `gastUndApiNurEingeloggt` (l.210) bleibt gültig.
- Tests: `common/Browser.java` (Cookie-Jar, `csrf`, `ort`), `testbasis/*` (`MariaDbKontext`, `PostgresKontext`, `Testdaten.leereGaeste`). Muster `common/LoginIT.java` (Gast per `KontoRepository` + `PasswordEncoder`). Einen Link mit bekanntem Token per JDBC einfügen (Hash über `MagicLinks.hash` oder SHA-256 im Test). `GaesteSeitenIT` nicht erweitern.

## Tasks & Acceptance

**Execution:**
- [x] `zugang/repository/Konto.java`, `MagicLinkRepository.java` -- `setzePasswort`, bedingtes Einlösen -- Datenbasis.
- [x] `zugang/service/` (neu, z. B. `LinkEinloesung`) -- Link prüfen (gültig/ungültig/gesperrt, Profilsprache), Passwort prüfen und setzen, Link einlösen, andere Links ungültig machen -- Kern, ohne `@PreAuthorize`.
- [x] `zugang/web/LinkController.java` + `templates/link/passwort-setzen.html` + Fehlerseiten -- Formular, Statuscodes 410/403, programmatische Anmeldung, Redirect `/gast`.
- [x] `inhalte/web/GastController.java` + `templates/gast/start.html` -- Begrüssung und Abmelden.
- [x] `common/SicherheitsKonfiguration.java` -- `ZielNachRolle` auf `/gast` für Nicht-Admins, `AbgelaufenesFormular` für `/link/*`.
- [x] `messages*.properties` -- Texte DE/FR/IT/EN (DE nach den ACs).
- [x] `RollenmatrixIT` -- neue Routen und Zugriffsarten.
- [x] Tests: Service-IT gegen MariaDB und PostgreSQL (gültig, abgelaufen, ersetzt, eingelöst, gesperrt, doppeltes Einlösen, Passwortregeln, andere Links ungültig). Seiten-IT über echtes HTTP unter `/produktion` (alle Matrix-Zeilen inkl. Sprache FR, eingeloggt danach auf `/gast`, späterer Login Gast → `/gast` und Admin → `/admin`, Session-ID nach dem Setzen neu, Sperren beendet die neue Session). Logs ohne Token und Adresse.

**Acceptance Criteria:**
- Given ein Gast hat über den Link sein Passwort gesetzt, when der Admin ihn danach sperrt, then ist die Session des Gasts beendet (Registry greift).
- Given die Gäste-Liste nach dem Setzen, then zeigt die Spalte Einladung „Passwort gesetzt“ und das ⋯-Menü keinen Punkt „Neuen Link senden“.
- Given `./mvnw clean verify` mit laufendem Docker, then sind alle Tests grün, JaCoCo liegt bei mindestens 80 % und ArchUnit ist grün.

## Implementation Notes

## Spec Change Log

## Review Triage Log

| # | Quelle | Ort | Befund | Verdikt | Route | Beleg |
|---|--------|-----|--------|---------|-------|-------|
| 1 | verif, blind, edge | `LinkController.setzen` (catch) | Fallback nach `OptimisticLockingFailureException` ungetestet; bei `GUELTIG` erscheint das Formular leer ohne Meldung | medium | patch | Kein Test erreicht den catch (vorgeprüft); bei gleichzeitiger Admin-Änderung (Sprache/Rollen) geht die Eingabe still verloren. Meldung „nochmals versuchen“ + Test. |
| 2 | verif | `Anmeldung` | Neues CSRF-Token nach der Anmeldung ungetestet | gap | patch | Vorgeprüft; Entfernen von `CsrfAuthenticationStrategy` bricht keinen Test. Eine Assertion. |
| 3 | verif, blind, edge | `LinkEinloesungIT.gleichzeitigesEinloesenGelingtNurEinmal` | `catch (Exception)` zählt jeden Fehler als erwarteten Verlierer | gap | patch | Vorgeprüft; Deadlock o. ä. würde den Test bestehen, im Controller aber 500 ergeben. |
| 4 | blind | `AbgelaufenesFormular` (Link) | Nach CSRF-Fehler leeres Formular ohne Hinweis | low | reject | Selten (lange offener Tab); Gast tippt erneut. Fix bräuchte Flag + Meldung. |
| 5 | blind, edge | `LinkEinloesung.einloesen` | Kein Check auf vorhandenes Passwort; andere Sessions bleiben | low | defer | In 3.2 nicht erreichbar: `MagicLinks.erzeuge` lehnt Konten mit Passwort ab (l.58). Wird mit Story 3.5 (Passwort vergessen) relevant. |
| 6 | blind | `pruefePasswort` | Keine Unicode-Normalisierung (NFC) | low | reject | Login-Pfad normalisiert auch nicht; Abweichung nur bei unterschiedlichen Eingabeformen desselben Zeichens. |
| 7 | blind | `pruefePasswort` | Passwort nur aus Leerzeichen erlaubt | low | reject | Spec setzt nur Länge; Policy-Frage ohne Schaden für Dritte. |
| 8 | blind | Messages / Template | „10“ doppelt in Texten; kein `minlength` | low | reject | Drift nur bei künftiger Änderung; Server meldet am Feld. |
| 9 | blind | `Anmeldung` | Eigene Session-Strategie statt geteilter Beans | low | reject | `maximumSessions(-1)` = unbegrenzt, Unterschied ohne Wirkung; Javadoc nennt die Kopplung. |
| 10 | blind | `LinkController` | Redirect fest auf `/gast`, auch für Admin | false | reject | Admin-Konto hat ein Passwort; `MagicLinks.erzeuge` lehnt es ab, ein Admin bekommt nie einen Link. |
| 11 | blind, edge | `LinkController` | Angemeldeter Nutzer wird beim Einlösen eines fremden Links umgeschaltet | low | reject | Gewolltes Verhalten: der Link meldet seinen Inhaber an; nur beim Testen im selben Browser sichtbar. |
| 12 | blind | `LinkController.sprache` | `anzeigesprache` nicht validiert | false | reject | Ungültige Werte fallen auf die Profilsprache zurück; kein Fehlerpfad. |
| 13 | blind | 410-Seite | Ohne Profilsprache | low | reject | Spec: Profilsprache nur bei gültigem Link; Browser-/Cookie-Sprache greift. |
| 14 | blind | EN/FR/IT | Knopftext ≠ Titel | false | reject | „Save password“/„Enregistrer…“ sind übliche Formulierungen; kein Schaden. |
| 15 | blind | `Konto.setzePasswort` | Akzeptiert Klartext | false | reject | Einziger Aufrufer übergibt `passwortEncoder.encode(...)`. |
| 16 | edge | `LinkController` | Sperre zwischen Commit und Registry-Registrierung → Session bleibt | low | reject | Fenster in ms bei einem einzigen Admin; Fix bräuchte Nachprüfung. |
| 17 | edge | `Anmeldung` | Alter Saved Request bleibt in der Session | false | reject | Redirect ist fest `/gast`; Logout invalidiert die Session, ein späterer Login startet neu. |
| 18 | edge | `AbgelaufenesFormular` | `;jsessionid` im Pfad → 403 | false | reject | Standard-`StrictHttpFirewall` lehnt Semikolons vorher ab (keine eigene Firewall-Konfiguration). |

## Verification

**Commands:**
- `./mvnw clean verify` (Docker läuft) -- expected: BUILD SUCCESS, 0 Failures.

**Manual checks (if no CLI):**
- `docker compose up --build -d`, einem Gast einen Link senden, den Link aus Mailpit (`http://127.0.0.1:8025`) öffnen, Passwort setzen → `/gast`. Den Link nochmals öffnen → „nicht mehr gültig“. Abmelden und mit E-Mail und Passwort einloggen → `/gast`.
