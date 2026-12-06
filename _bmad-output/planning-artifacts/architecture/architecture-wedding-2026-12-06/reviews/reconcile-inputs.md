---
title: Reconcile – Architecture Spine vs. PRD, Addendum, UX
spine: ../ARCHITECTURE-SPINE.md
decision-log: ../.memlog.md
inputs:
  - ../../../prds/prd-wedding-2026-11-29/prd.md
  - ../../../prds/prd-wedding-2026-11-29/addendum.md
  - ../../../ux-designs/ux-wedding-2026-11-29/EXPERIENCE.md (draft)
  - ../../../ux-designs/ux-wedding-2026-11-29/DESIGN.md (draft)
created: 2026-12-06
---

# Reconcile: Inputs gegen Architecture Spine

Geprüft wurde, welche architekturrelevanten Anforderungen der Spine **fallen lässt** oder denen er **widerspricht**. Massstab: Ein Punkt ist nur dann ein Befund, wenn unabhängig gebaute Stories ohne Regel auseinanderlaufen würden, oder wenn es sich um eine Betriebs- bzw. NFR-Vorgabe handelt, für die es weder ein AD noch einen Eintrag unter Deferred oder Offene Fragen gibt. Reine Produktdetails sind nicht aufgeführt.

Bereits abgedeckt und **nicht** als Befund gezählt: Admin-Sprache und Sprachumschalter/Profilsprache (OQ3), REST/OpenAPI (OQ4), Caching beim Go-live (OQ5), Bildverarbeitung (Deferred), Testdaten-Reset (Deferred), Datenlöschung M6 (Deferred), Testabdeckung (Deferred), TOTP (Deferred), Domainwechsel (Deferred).

## Übersicht

| # | Schwere | Quelle | Kurzbefund | Vorschlag |
|---|---|---|---|---|
| R1 | high | FR-8, AD-7 vs. AD-5 | Klartext-Magic-Link liegt in der Outbox-DB | AD-5/AD-7 ergänzen |
| R2 | high | FR-6, FR-20, FR-24, FR-30–33, NFR-18; EXPERIENCE › Massenversand, E-Mail | Transaktionale Einzelmails stehen hinter Massenversand an; keine Versand-/Kampagnen-Gruppierung | AD-5 ergänzen |
| R3 | high | Glossar „Konto“, FR-2–9, FR-26–29, FR-49/50 | Besitz der Konto-/Rollen-Tabelle zwischen `zugang` und `gaeste` ungeklärt | AD-2 ergänzen (Besitztabelle) |
| R4 | high | FR-13, FR-15, S4, NFR-12; EXPERIENCE › Galerie | Auslieferung der Fotos aus `/data` ohne Rollenprüfungsregel | AD-6 ergänzen |
| R5 | high | FR-42 (20 MB, mehrere), AD-6, AD-15, OQ2 | Upload-Grössenlimits über DSM, nginx, Spring und tmpfs/RAM nicht festgelegt | neues AD-Betriebsregel oder AD-15/AD-19 ergänzen |
| R6 | medium | FR-30–32, EXPERIENCE › Abgeschlossen („Reminder-Datum nur bei Erfolg“), „Letzte Aktivitäten“ | Rückmeldung `versand` → `gaeste` widerspricht der Abhängigkeitsrichtung; kein Ereignismechanismus | AD-2 ergänzen (Events) |
| R7 | medium | FR-33, FR-36; EXPERIENCE › admin-translation-row, Übersetzung nicht erreichbar | AD-12 („DE speichern, Status `ausstehend`“) widerspricht UX („Felder leer, von Hand ausfüllen, Speichern erst mit allen Sprachen“) | Offene Frage + AD-12 angleichen |
| R8 | medium | NFR-8; DESIGN › Brand & Style | Keine Regel für Theme-Trennung (Gäste-Tokens, zwei UI-Welten Bootstrap/Tabler) | neues AD |
| R9 | medium | NFR-16 (CSP), EXPERIENCE › JS sparsam, Fortschritt-Polling, sessionStorage | CSP-Inhalt und Folgen für Templates (kein Inline-JS/-Style) nicht festgelegt | AD-19 ergänzen |
| R10 | low | NFR-5 (keine Personendaten an Übersetzungs-API) | AD-12 bindet NFR-5, enthält aber keine Regel dazu | AD-12 ergänzen |
| R11 | low | FR-6, NFR-18, Gegenmetrik | „Passwort vergessen“ kann ungedrosselt Mails auslösen (GMX-Limit) | AD-5/AD-7 ergänzen oder Deferred |
| R12 | low | NFR-11, NFR-14, AD-19 | Log-Rotation des Docker-Log-Treibers auf der Synology nicht geregelt | AD-19 ergänzen |

---

## Befunde im Detail

### R1 – Klartext-Magic-Link in der Outbox (high)

- **Quelle:** FR-8, NFR-2 (Spirit), AD-7 („Magic-Link-Tokens nur als Hash gespeichert“) vs. AD-5 („die Outbox hält … die fertige Mail pro Empfänger bis zum Versand“).
- **Problem:** Einladungen, neue Links und „Passwort vergessen“ laufen als Outbox-Aufträge. Wird die fertige Mail beim Einreihen gerendert, steht der Klartext-Token in der DB, bei einem grossen Versand für Minuten bis Stunden, und nach dem Versand unbestimmt lange (keine Aufbewahrungsregel). Damit ist die Hash-Regel aus AD-7 faktisch ausgehebelt; auch DB-Backups enthalten gültige Tokens. Zusätzlich offen: Läuft die 14-Tage-Gültigkeit ab Erzeugung oder ab Versand?
- **Vorschlag (AD-5/AD-7 ergänzen):** Der Outbox-Auftrag für Link-Mails speichert nur eine Referenz (Konto + Mail-Typ); `versand` fordert den Token erst beim Versand über den `zugang`-Service an und rendert die Mail dann. Alternativ: Mail-Inhalt nach Status `gesendet`/`abgebrochen` sofort leeren. Gültigkeit ab Versand. Allgemein: Outbox-Inhalte werden nach Abschluss geleert (gilt auch für Rundmail-Inhalte, passt zu FR-33 „Text wird nicht gespeichert“).

### R2 – Einzelmails vs. Massenversand; Gruppierung (high)

- **Quelle:** FR-6, FR-20, FR-24 (Einzelmails), FR-30–33 und NFR-18 (Massenmails); EXPERIENCE: „Sekunden später liegt die Bestätigungsmail im Postfach“ (Flow 1), „Admin-Benachrichtigungen einzeln sofort“, „Einzelversand ohne Etappen sofort“, „Testmail an mich sendet sofort“, „Nur ein Massenversand gleichzeitig“, Fortschritt „Etappe x von y“ pro Versand, „An die offenen n Empfänger senden“.
- **Problem:** AD-5 kennt nur eine Warteschlange mit Etappen à 10 und 1 Minute Pause. Läuft ein Einladungsversand an 70 Haushalte, wartet eine Rückmeldebestätigung oder ein „Passwort vergessen“ bis zu 7 Minuten. Ausserdem fehlt ein Gruppierungsschlüssel (Versandlauf/Kampagne) – ohne ihn bauen die Stories zu Einladungen, Reminder, neuen Links und Rundmail Fortschritt, Abbrechen und „erneut senden an offene“ je verschieden. „Abbrechen setzt **alle** offenen Aufträge auf `abgebrochen`“ würde auch wartende Einzelmails abbrechen.
- **Vorschlag (AD-5 ergänzen):** Outbox-Auftrag trägt `art` (einzeln/massen) und `versandlauf_id`. Einzelmails werden vor Massenmails und ohne Etappenpause versendet (zählen aber gegen das Limit). Höchstens ein aktiver Massen-Versandlauf. Fortschritt, Abbrechen und erneutes Senden beziehen sich immer auf einen Versandlauf. Testmail = Einzelmail.

### R3 – Besitz von Konto und Rollen (high)

- **Quelle:** Glossar („Konto: E-Mail, Passwort, Rollen, Sprache“), FR-2–9, FR-26–29, FR-49 (Admin-Konto bleibt), FR-50; Spine-Quellbaum: `zugang` = „Login, Magic Link, Sperre“, `gaeste` = „Haushalte, Rollen, Import“.
- **Problem:** Haushalt und Konto sind laut PRD dasselbe Objekt (1:1, eine E-Mail). AD-2 verlangt genau einen Besitzer pro Tabelle, aber der Spine teilt das Objekt auf zwei Bereiche auf, ohne festzulegen, wem welche Tabelle gehört (E-Mail, Passwort-Hash, Rollen, Sprache, Fehlerzähler, Sperre). Die erste Story in `zugang` (Login) und die erste in `gaeste` (Import) legen sonst beide eine Benutzertabelle an. Ebenso unklar: Liegt das Admin-Konto (FR-50) in derselben Tabelle wie Gäste, und was löscht der Reset (FR-49)?
- **Vorschlag (AD-2 ergänzen, Besitztabelle):** z. B. `gaeste` besitzt Haushalt inkl. E-Mail, Rollen, Sprache; `zugang` besitzt Zugangsdaten (Passwort-Hash, Tokens, Fehlerzähler, Sperre) mit Fremdschlüssel auf den Haushalt; `UserDetailsService` in `zugang` liest Rollen über den `gaeste`-Service. Admin-Konto = Haushalt mit Rolle ADMINISTRATOR, beim Start idempotent aus Env angelegt (FR-50).

### R4 – Fotos: Auslieferung mit Rollenprüfung (high)

- **Quelle:** FR-13, FR-15, S4 (0 Fälle), NFR-3 („jede Seite und jeder API-Aufruf“), NFR-12; EXPERIENCE: Kachel- und Vollbildfassung, PhotoSwipe lädt Bilder direkt per URL.
- **Problem:** AD-6 regelt nur den Ablageort. Es fehlt die Regel, dass Bild-URLs (Original, Kachel, Vollbild) ebenfalls rollengeprüft sind. Ein naheliegender Shortcut (statisches Resource-Mapping auf `/data`, ratbare Dateinamen) würde Hochzeits- oder Ferienfotos ohne Rolle zugänglich machen. Ebenfalls offen: Cache-Header für Fotos (NFR-12 vs. Datenschutz, `private`).
- **Vorschlag (AD-6 ergänzen):** Fotos werden nur über einen Controller im Bereich `fotos` ausgeliefert, mit Rollenprüfung gegen den Anlass des Fotos; keine statische Auslieferung von `/data`; nicht ratbare IDs; `Cache-Control: private` mit langer Gültigkeit für unveränderliche Fassungen.

### R5 – Upload-Grössen über die ganze Kette (high)

- **Quelle:** FR-42 (mehrere Fotos auf einmal, max. 20 MB pro Foto, HEIC), AD-6 (read-only FS, `/tmp` als tmpfs), AD-15 (DSM-Proxy → nginx → App), OQ2 (ca. 512 MB Container-Limit); EXPERIENCE: Fortschritt pro Datei, 80 Fotos in einem Zug.
- **Problem:** Keine Regel zu Upload-Limits. Vor Go-live laufen Uploads durch nginx (Standard `client_max_body_size` 1 MB) und den DSM-Proxy; Spring hat Multipart-Standards von 1 MB/10 MB. Multipart-Zwischendateien landen in `/tmp` (tmpfs, also RAM) – 80 × 20 MB in einem Request sprengen ein 512-MB-Budget, ebenso eine HEIC-Umwandlung im Speicher. Timeouts für lange Uploads im Proxy sind ebenfalls offen. Dies ist eine Betriebsvorgabe ohne AD, Deferred-Eintrag oder offene Frage (der Deferred-Eintrag zur Bildverarbeitung deckt nur die Bibliothek ab).
- **Vorschlag (AD-15/AD-19 ergänzen oder neues AD):** Upload als ein Request pro Datei (passt zur UX); max. Dateigrösse 20 MB, Request-Grösse knapp darüber, konsistent in Spring, nginx-Platzhalter und DSM-Proxy (inkl. Timeouts); Multipart-Zwischenablage in `/data/tmp` statt tmpfs oder tmpfs-Grösse festlegen; Bildverarbeitung streamend bzw. sequenziell. Mit OQ2 (RAM) verknüpfen.

### R6 – Rückmeldung aus `versand` an andere Bereiche (medium)

- **Quelle:** FR-30 („alle noch nicht eingeladenen Gäste“ – Einladungsstatus), FR-31, FR-32 (Datum letzter Reminder pro Gast); EXPERIENCE: „Gästestatus/Reminder-Datum aktualisiert (nur bei Erfolg)“, „Letzte Aktivitäten“ (Rückmeldung, Reservation, Passwort gesetzt, Sperre) auf der Übersicht.
- **Problem:** Laut Diagramm darf `gaeste` → `versand`, aber nicht umgekehrt (`versand` → nur `common`). Der Versandstatus muss aber in `gaeste` (eingeladen, letzter Reminder) ankommen. Ohne Regel entsteht entweder ein Zyklus `gaeste` ↔ `versand`, ein Fremdzugriff auf die Outbox oder pro Story ein eigener Weg. Das gleiche Muster betrifft die Aktivitätenliste im `dashboard`.
- **Vorschlag (AD-2 ergänzen):** Bereichsübergreifende Rückmeldungen nur über Spring-`ApplicationEvent`s (z. B. `MailVersendet`, `RueckmeldungGespeichert`), deren Typen im Bereich des Senders liegen; Empfänger hören per `@TransactionalEventListener`. Oder festlegen: `gaeste` liest den Status über den `versand`-Service (Pull) und hält ihn nicht selbst. Die Aktivitätenliste ist bis zum Entscheid der UX-Frage 13 als Deferred zu führen.

### R7 – Übersetzungsausfall: AD-12 widerspricht UX (medium)

- **Quelle:** FR-33, FR-36; EXPERIENCE › admin-translation-row („Dienst nicht erreichbar → Felder leer, Pflicht von Hand“), State Patterns („Speichern/Senden erst mit allen Sprachen“).
- **Problem:** AD-12: „Fällt der Dienst aus, wird DE gespeichert und der Status auf `ausstehend` gesetzt.“ Die UX verlangt das Gegenteil. Der Status `ausstehend` zieht zudem ungeregelte Folgen nach sich: Wer übersetzt später, was sehen FR/IT/EN-Gäste bis dahin, und was gilt für die Rundmail (wird nicht gespeichert, kann also nicht `ausstehend` sein)? Ausserdem steht der Status „auto/bearbeitet“ pro Fassung (UX) nicht im Spine, ist aber eine Datenmodell-Frage.
- **Vorschlag:** Offene Frage an Peter; dann AD-12 angleichen. Empfehlung entsprechend der UX: kein `ausstehend`; bei Ausfall Handeingabe aller drei Fassungen, Speichern/Senden nur vollständig; Status pro Fassung `auto`/`bearbeitet`.

### R8 – Austauschbares Gäste-Design (medium)

- **Quelle:** NFR-8 (Design ändern ohne Fachlogik, mehrere Designrunden); DESIGN › Brand & Style (zwei getrennte Welten, `admin-*` eingefroren, `guest-*` an genau einer Stelle als CSS Custom Properties `[ASSUMPTION]`), EXPERIENCE (Bootstrap 5 für Gäste, Tabler für Admin).
- **Problem:** NFR-8 steht nicht in `binds`, es gibt kein AD. Die Konvention „keine Fachlogik im Template“ (AD-2) reicht nicht: Ohne Regel setzen Stories Farben/Schriften direkt in Templates, mischen Tabler- und Gäste-Styles oder bauen eigene Layouts. Genau hier laufen parallel gebaute Gäste- und Admin-Stories auseinander.
- **Vorschlag (neues AD):** Zwei Thymeleaf-Layouts in `common` (Gäste: Bootstrap + `theme-guest.css`; Admin: Tabler + `theme-admin.css`); Gästewerte nur als CSS Custom Properties in einer Theme-Datei; keine Hex-Werte, Schriftnamen oder Inline-Styles in Templates; Fragmente pro Komponente gemäss DESIGN-Namen.

### R9 – Konkrete CSP und Folgen für Templates (medium)

- **Quelle:** NFR-16 (CSP), NFR-17; EXPERIENCE: JS für Galerie, Countdown, Fortschritt (ca. alle 5 s), Seitenpanel, Dialoge, sessionStorage beim Sprachwechsel; Inline-SVG-Icons.
- **Problem:** AD-19 sagt nur „CSP setzt die App“. Ohne festgelegte Richtlinie schreiben Stories Inline-`<script>`, `onclick` oder `style=""` (Thymeleaf-Inline-JS ist naheliegend für Countdown-Ziel und Fortschritt), die eine strikte CSP später bricht – oder die CSP wird mit `unsafe-inline` aufgeweicht. Auch das Polling-Endpunktformat (JSON oder Fragment, unter welchem URL-Bereich, CSRF) ist nicht festgelegt (hängt an OQ4).
- **Vorschlag (AD-19 ergänzen):** CSP `default-src 'self'; img-src 'self' data:; object-src 'none'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'`; kein Inline-Script und kein Inline-Event-Handler; Daten für JS über `data-*`-Attribute; Inline-Styles nur, falls nötig, mit Nonce. Polling-Endpunkte liegen im URL-Bereich der Rolle (AD-7).

### R10 – Keine Personendaten an die Übersetzungs-API (low)

- **Quelle:** NFR-5 Satz 2; Addendum › Übersetzungs-API (Datenschutz).
- **Problem:** AD-12 nennt NFR-5 in „Binds“, die Regel enthält aber nichts dazu. Risiko: Eine Story übersetzt die pro Empfänger gerenderte Mail (mit Anrede/Name) statt des Vorlagentexts.
- **Vorschlag (AD-12 ergänzen):** An den `Uebersetzer` gehen nur vom Admin erfasste Vorlagentexte (Geschenk, Rundmail-Betreff/-Text) – nie gerenderte Mails, Namen, E-Mail-Adressen oder Bemerkungen von Gästen.

### R11 – Drosselung von „Passwort vergessen“ (low)

- **Quelle:** FR-6, NFR-18 (GMX-Limits), Gegenmetrik.
- **Problem:** FR-6 ist öffentlich auslösbar. Jede Anfrage erzeugt einen Outbox-Auftrag; wiederholte Anfragen können das GMX-Kontingent erschöpfen und Einladungsläufe stören. Keine Regel in AD-5/AD-7.
- **Vorschlag:** Pro Konto höchstens ein Link-Mail pro z. B. 5 Minuten (stille Annahme ohne Versand, die Antwort bleibt gleich nach FR-6) – als Zusatz zu AD-7, oder als Deferred-Eintrag mit Auslöser.

### R12 – Log-Rotation (low)

- **Quelle:** NFR-14, NFR-11/S5; AD-19 (Logs nur stdout).
- **Problem:** stdout landet im Docker-Log-Treiber der Synology; ohne `max-size`/`max-file` wachsen die Logs unbegrenzt auf dem NAS-Volume. Auch die Aufbewahrung ist relevant, da Logs trotz Filter Personenbezug haben können (NFR-5, M6).
- **Vorschlag (AD-19 ergänzen):** Compose/Container-Manager mit `json-file`, `max-size` und `max-file` festlegen.
