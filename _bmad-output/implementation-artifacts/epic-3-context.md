# Epic 3 Context: Einladen & Anmelden: Gäste kommen per Magic Link in ihren Bereich

<!-- Compiled from planning artifacts. Edit freely. Regenerate with compile-epic-context if planning docs change. -->

## Goal

Peter (einziger Administrator) lädt die in Epic 2 erfassten Haushalte per persönlichem Magic Link ein, einzeln oder als gedrosselter Massenlauf mit Vorschau, Fortschritt, Fehlerliste und Abbrechen. Gäste setzen über den Link ihr Passwort, sind danach eingeloggt und sehen eine schlichte Gäste-Seite nur mit den Bereichen ihrer Rollen. Dazu kommen Login-Sperre nach Fehlversuchen, „Passwort vergessen“ und das Nachverfolgen nicht eingelöster Links. Hier entsteht der ganze Bereich `versand` (Outbox, Scheduler, SMTP, Massenlauf-UI), den spätere Epics (Bestätigungen, Reminder, Rundmail) nur noch nutzen. Das Ziel: möglichst viele Haushalte setzen ihr Passwort.

## Stories

- Story 3.1: Versand-Outbox und persönlicher Link für einen einzelnen Gast
- Story 3.2: Passwort über den Magic Link setzen
- Story 3.3: Gäste-Seite mit Bereichen nach Rolle
- Story 3.4: Login-Sperre nach Fehlversuchen
- Story 3.5: Passwort vergessen
- Story 3.6: Einladungen in Etappen versenden
- Story 3.7: Fehlgeschlagene Mails, Abbrechen und erneutes Senden
- Story 3.8: Nicht eingelöste Links verfolgen und neue Links gesammelt senden

## Requirements & Constraints

- **Magic Link:** persönlich, 14 Tage gültig, nur einmal verwendbar; ein neuer Link macht alle älteren desselben Kontos ungültig. Verwendet, abgelaufen oder ersetzt → Fehlerseite „Link nicht mehr gültig“ mit „Zur Homepage“, „Neuen Link selbst anfordern“ (Story 3.5) und Sprachumschalter.
- **Passwort setzen:** mindestens 10 Zeichen, zweimal eingeben; danach eingeloggt auf `/gast`. Admin landet nach Login weiter auf `/admin`.
- **Gesperrte Konten** können sich weder einloggen noch über einen Link ein Passwort setzen; „Passwort vergessen“ sendet ihnen nichts (Antwort bleibt neutral).
- **Login-Sperre:** 3 Fehlversuche in Folge → 5 Minuten Wartezeit (auch mit richtigem Passwort); 5 in Folge → Konto gesperrt, nur Admin-Reaktivierung hebt auf; Erfolg setzt den Zähler zurück. Zähler und Zeitpunkte am Konto in der DB, nicht in der Session. Unbekannte E-Mail → gleiche Meldung wie falsches Passwort.
- **Passwort vergessen:** immer dieselbe neutrale Antwort; höchstens eine Link-Mail pro Konto und (konfigurierbarem) Zeitfenster.
- **Rollen-Sichtbarkeit:** Navigation und gerenderte Sektionen nur für Rollen des Gastes (serverseitig nicht gerendert, nicht bloss versteckt); Direktaufruf ohne Rolle (Seite oder API) → 403 „Kein Zugriff“. Admin sieht alles.
- **Massenversand:** über Infomaniak-SMTP, eine Mail pro Empfänger, Etappen (Standard 50) mit Pause, Tageskontingent (Standard 500, Kalendertag Europe/Zurich) → danach Fortsetzung am Folgetag; alle drei Werte konfigurierbar. Fehlgeschlagene Mails dem Admin anzeigen, kein automatischer Retry.
- **Mails:** in der Profilsprache des Empfängers (DE/FR/IT/EN), Absender „Jana & Claudio“, schlichtes HTML + Text-Alternative, ohne externe Bilder, ohne Orte und Passwörter, minimaler Inhalt. Links aus der konfigurierten Basis-URL (nicht aus dem Request).
- **Logs** enthalten weder Tokens noch E-Mail-Adressen noch Passwörter.
- **Sprache/Ton:** Gäste „wir“/„ihr“, Schweizer Schreibweise; alle Texte über Message-Keys; Admin nur DE gepflegt.
- **Offene Entscheide aus der Epic-2-Retro (vor bzw. in der betroffenen Story klären):**
  - Login eines gesperrten Kontos zeigt heute (Story 2.2) die allgemeine Fehlermeldung; FR-5 und die Epic-3-ACs verlangen „Euer Konto ist gesperrt. Bitte meldet euch bei uns.“ Konflikt ist nicht entschieden.
  - Gesperrte Gäste zählen im Filter „Nicht eingeladen“ mit; Einladungen (Massenlauf) sollen Gesperrte ausschliessen.

## Technical Decisions

- **Outbox in `versand`:** Jede Mail ist ein Auftrag (`typ`, `lauf_id`, `prioritaet` EINZEL/MASSE, Status, Empfänger, Sprache, Inhalt). Andere Bereiche beauftragen nur über den `versand`-Service; nur `versand` spricht SMTP (ArchUnit-Test: JavaMail/SMTP nur in `versand`). EINZEL vor MASSE, höchstens ein Massenlauf gleichzeitig.
- **Zustände:** `offen → in_versand → gesendet | fehlgeschlagen`, `offen → abgebrochen`, `fehlgeschlagen → offen` (nur durch Admin). `in_versand` beim Start → `fehlgeschlagen` (kein Doppelversand). Mailinhalt nach Versand leeren. Abbrechen wirkt nur pro Lauf. Fortschritt und Fehlerliste werden aus der Outbox gelesen; Scheduler setzt nach Neustart fort.
- **Magic-Link-Aufträge** speichern nur Typ + `konto_id`; das Token erzeugt `zugang` erst beim Versand über den Port `LinkErzeuger` (Interface in `versand`, Implementierung in `zugang`; Abhängigkeit nur `zugang → versand`).
- **Zugang:** Spring Security Form-Login, `DelegatingPasswordEncoder`, CSRF überall; Tokens nur als Hash. Sperre oder Rollenänderung invalidiert bestehende Sessions des Kontos.
- **Berechtigung:** `/admin/**` nur ADMINISTRATOR, `/gast/**` mit Sektionen über einen **zentralen Berechtigungs-Service**, den Controller, Templates und `@PreAuthorize` im Service gemeinsam nutzen; `RoleHierarchy` ADMINISTRATOR über allen Rollen, sonst keine fest verdrahtete Admin-Annahme (`Rolle` bleibt erweiterbar). Rollenmatrix-Test deckt jeden Bereich × jede Rolle, ohne Rolle und als Admin ab.
- **Datenbesitz:** Konto, Token, Fehlversuche → `zugang`; Haushalt → `gaeste` (`gaeste → zugang`, nie umgekehrt); Outbox → `versand`. Fremdzugriff nur über Services, Referenzen per ID, DTOs; Rückmeldungen gegen die Abhängigkeitsrichtung per `ApplicationEvent`. ArchUnit bricht den Build.
- **Persistenz:** Schema nur per Flyway, ein portabler SQL-Satz für MariaDB ≥ 10.11 und PostgreSQL; nur JPA; veränderbare Entities mit `@Version`; ITs gegen beide DBs (Testcontainers). Zeitpunkte in UTC, Fristen/Anzeige in `Europe/Zurich`.
- **Konfiguration:** SMTP-Zugangsdaten nur aus Env/Secret; lokal und in Tests Mailpit. Kontextpfad aus Env (`/produktion` bis Go-live), Links nur via `@{...}`.
- **Fortschritt-Polling:** JSON-Endpunkt unter `/api/**` im Bereich, gleiche Services wie die Thymeleaf-Controller, Auth über Session + CSRF. CSP strikt `'self'`: kein Inline-Script, Daten an Skripte über `data-*`.
- Genau eine App-Instanz, Sessions im Arbeitsspeicher.

## UX & Interaction Patterns

- Funktion und Verhalten sind verbindlich, das Aussehen ist vorläufig; Werte nur über Theme-Variablen, keine Inline-Styles/Hex-Werte.
- Gast-Seiten Passwort setzen / Passwort vergessen als `guest-login-card`; Fehlerseiten (Link ungültig, 403) als `guest-error-page` (ein Satz, eine Aktion, Sprachumschalter). Fehler am Feld, Eingaben bleiben erhalten.
- Gäste-Seite `/gast` als One-Pager: Navigation nur mit eigenen Bereichen + Sprachumschalter + Abmelden; Sektionen vorerst nur Gerüste mit Überschrift (Epic 4–7 füllen sie); Tippen auf Eintrag scrollt zur Sektion und schliesst das mobile Menü, `prefers-reduced-motion` ohne weiches Scrollen. Gast ohne Anlass-Rolle: Begrüssung ohne Bereiche.
- Admin-„Gästeansicht“ zeigt alle Bereiche, Link „Admin“ zurück und eine Leiste „Du siehst die Seite wie ein Gast mit allen Rollen.“; Admin darf zum Testen absenden.
- Einladungsstatus-Chips (feste Wörter): „Nicht eingeladen“ · „Link offen · n T.“ · „Link abgelaufen“ · „Passwort gesetzt“ · „Gesperrt“. Filter-Tab „Link offen“ umfasst abgelaufene Links.
- Einzelversand über ⋯-Menü „Neuen Link senden“ ohne Etappen, mit Flash-Alert („Neuer Link an … gesendet.“ bzw. Fehler-Alert).
- Massenversand-Ablauf (gemeinsam für Einladungen, Neue Links, später Reminder/Rundmail): Vorschau mit Empfängern, Etappen, geschätzter Dauer aus konfigurierten Werten, Mailvorschau pro Sprache mit Empfängerzahl (Link inaktiv), „Testmail an mich“; Primär-Button nennt Zahl + Bestätigungsdialog; ohne Empfänger deaktiviert. Fortschritt: „Etappe x von y“, „n von m gesendet“, Balken, Etappen-Kacheln, „nächste Etappe in m:ss“, Aktualisierung ca. alle 5 s ohne Neuladen, `aria-live`, Hinweis „Seite darf geschlossen werden“, Banner auf der Admin-Übersicht. Fehlerliste mit Name, E-Mail, Grund, „E-Mail korrigieren“, „Erneut senden“. **Nur Abbrechen, kein Pausieren**; danach „An die offenen n Empfänger senden“ (nur wer noch keine erfolgreiche Mail dieses Typs hat).
- Alles als Link oder Formular-Post mit Post/Redirect/Get + Flash; JavaScript nur für Fortschritt, Dialoge u. ä.; Barrierefreiheit WCAG 2.2 AA als Messlatte.

## Cross-Story Dependencies

- 3.1 legt Outbox, Scheduler, SMTP-Anbindung, `LinkErzeuger`, Token-Modell und Einladungsstatus an; alle weiteren Stories bauen darauf auf. 3.6–3.8 erweitern den Scheduler um Etappen, Kontingent, Läufe, Abbrechen und Fehlerliste.
- 3.2 liefert `/gast` als Ziel (vorerst Begrüssung + Abmelden); 3.3 ergänzt die Bereiche. 3.5 nutzt Link-Einlösung aus 3.2 und Einzelversand aus 3.1. 3.8 nutzt Vorschau/Fortschritt aus 3.6/3.7 und das Einzelverhalten aus 3.1.
- Abhängig von Epic 2: Konto/Haushalt, Rollen, Sprache, Sperren/Reaktivieren (Reaktivierung setzt den Fehlerzähler zurück), Gäste-Liste mit Filter-Tabs und ⋯-Menü.
- Vorbereitung aus der Epic-2-Retro: `GaesteSeitenIT` vor den ersten Epic-3-Seitentests aufteilen (Helfer nach `testbasis`); beim Browser-Check immer `docker compose up --build -d`.
- Spätere Epics (5 Bestätigungen/Reminder, 6 Reservationsmails, 9 Rundmail) beauftragen Mails nur über `versand`; 4–7 füllen die Gerüst-Sektionen aus 3.3; Admin-Übersicht (Epic 8) zeigt den Laufhinweis.
