---
review: adversarial
target: ../ARCHITECTURE-SPINE.md
date: 2026-12-06
method: Pro Lücke zwei Einheiten (Story/Epic) konstruiert, die jede AD wörtlich einhalten und trotzdem inkompatibel bauen.
---

# Adversarial Review – Architecture Spine Hochzeits-App

**Urteil:** Die Spine regelt Laufzeit, Build und Betrieb solide, lässt aber die Nahtstellen zwischen den Fachbereichen offen: Kontobesitz, URL-/Rollenschema, Querverweise zwischen Bereichen, Outbox-Vertrag und Übersetzungsform. Dort können zwei regelkonforme Stories inkompatibel bauen. 12 Divergenzpaare, davon 6 kritisch (vor dem Epic-Schnitt schliessen).

Schweregrad: **K** = kritisch (bricht Sicherheit/S3/S4 oder zwingt zu Umbau), **H** = hoch (Doppelarbeit, Inkonsistenz), **M** = mittel.

---

## 1. Zwei Besitzer des Kontos: `zugang` vs. `gaeste` — K

- **Einheit A (Story „Login, Sperre“, `zugang`):** legt Entity `Konto` an (E-Mail, Passwort-Hash, Rollen für `UserDetails`, Fehlerzähler, gesperrt). Regelkonform nach AD-7 („Fehlversuche und Sperre pro Konto in der DB“).
- **Einheit B (Story „Gast erfassen/Import“, `gaeste`):** legt Entity `Haushalt` an (Name, Vorname, E-Mail, Rollen, Sprache). Der Quellbaum sagt `gaeste/ # Haushalte, Rollen, Import`.
- **Bruch:** E-Mail und Rollen existieren zweimal. Ein Rollenwechsel in `gaeste` wirkt nicht im Login, oder `zugang` liest beim Login den `gaeste`-Service und `gaeste` ruft `zugang` für „Sperren/Reaktivieren“ und „Neuen Link“: zyklische Service-Abhängigkeit. Dazu kommt das Admin-Konto aus FR-50: Ist es ein Haushalt? Wenn ja, zählt das Dashboard es als Haushalt mit, und der Reset (FR-49) löscht es womöglich.
- **AD-Fix (neu, AD-20 „Konto-Modell“):** Eine Entity `Konto` mit E-Mail, Hash, Rollen, Sprache, Fehlerzähler, Sperre, `eingeladen_am`, `letzter_reminder_am` gehört **`zugang`**. `gaeste` besitzt nur Haushaltsangaben (Name, Vorname) mit Verweis `konto_id`, oder `gaeste` entfällt als eigene Tabelle und wird reine Admin-Oberfläche über den `zugang`-Service. Das Admin-Konto ist ein `Konto` ohne Haushalt. Es wird in keiner Kennzahl gezählt und nie zurückgesetzt. Eine E-Mail-Änderung invalidiert offene Magic Links.

## 2. URL-Schema und Rollenprüfung: „per URL-Bereich“ passt nicht auf den One-Pager — K

- **Einheit A (Admin-Gästeverwaltung, Paket `gaeste`):** mappt naheliegend auf `/gaeste/**` und sichert es mit `hasRole('ADMINISTRATOR')`.
- **Einheit B (Gästeseite laut UX-IA):** nutzt `/gaeste/hochzeit` als Anker-URL des Gästebereichs („ohne Rolle → 403“).
- **Bruch:** Dasselbe Präfix bedeutet einmal Admin und einmal Gast. Ausserdem ist die Gästeseite *eine* URL mit Sektionen aus `inhalte`, `rueckmeldung`, `wunschliste` und `fotos`. Eine Rollenprüfung „per URL-Bereich“ (AD-7) kann Sektionen nicht absichern, also prüft jede Story auf ihre eigene Art. Fehlt die Rollenhierarchie, schreibt eine Story `hasRole('HOCHZEIT')` und sperrt damit den Administrator aus, obwohl FR-12/28 sagt: „ADMINISTRATOR sieht alles“.
- **AD-Fix (AD-7 schärfen + Konvention):** Feste URL-Räume: `/admin/**` → ADMINISTRATOR, `/gast/**` → authentifiziert, `/gast/<anlass>` und `POST /gast/rueckmeldung|wunschliste` mit Rollenregel in der Security-Konfiguration; öffentlich nur `/`, `/login`, `/link/**`, `/passwort/**`, statische Assets, Fehlerseiten. Die Rollenhierarchie `ADMINISTRATOR > APERO, HOCHZEIT, FERIEN, WUNSCHLISTE` wird zentral als `RoleHierarchy` definiert. Sektionen werden nur über einen zentralen `Berechtigung`-Service (`zugang`) gerendert und nie per `sec:authorize` im Template entschieden. Für jede Route gibt es einen Test mit der Rollenmatrix.

## 3. Outbox-Vertrag: wer rendert, wo liegt der Klartext-Token, wer erfährt „gesendet“ — K

- **Einheit A (Einladungsversand, `zugang`):** erzeugt den Token, speichert den Hash (AD-7) und übergibt `versand` die fertige Mail mit Link. Damit liegt der **Klartext-Token in der Outbox-Tabelle**, bis die Etappe läuft, ggf. dauerhaft bei `fehlgeschlagen`.
- **Einheit B (Rückmeldungs-Bestätigung, `rueckmeldung`):** übergibt nur Typ und Parameter; `versand` rendert zur Sendezeit in der Profilsprache.
- **Bruch:** Zwei Auftragsformen in einer Tabelle. Beim Rendern zur Sendezeit fehlt der Token, weil nur der Hash existiert. Beim Rendern im Voraus steht der Token im Klartext in der DB und im Backup. Löst der Admin vor dem Versand einen „Neuen Link“ aus, enthält der noch offene Auftrag einen ungültigen Link (FR-8). „Eingeladen am“ und „letzter Reminder“ sollen laut UX nur bei Erfolg gesetzt werden, aber `versand` kennt `zugang`/`rueckmeldung` nicht. Ruft `versand` deren Services, entsteht ein Zyklus.
- **AD-Fix (AD-5 schärfen):** (a) Ein Auftrag enthält immer die **fertig gerenderte Mail** (Betreff und Text in der Profilsprache), erzeugt vom auslösenden Bereich über eine Render-Hilfe in `common`. (b) Magic-Link-Token werden erst **beim Versand** erzeugt: Der Auftrag trägt `art=MAGIC_LINK, konto_id`, und `versand` ruft zum Sendezeitpunkt einen in `common` deklarierten Port `LinkErzeuger`, der in `zugang` implementiert ist. Alternativ wird der Body nach `gesendet` geleert. (c) Rückmeldung an die Bereiche nur über ein Spring-`ApplicationEvent` `MailVersendet(art, referenzId)`; `versand` ruft keinen Fachbereich. (d) Körper von gesendeten und abgebrochenen Aufträgen werden geleert (NFR-4/5).

## 4. Abbrechen trifft Gast-Bestätigungen; Einzelversand umgeht die Etappen — K

- **Einheit A (Massenversand Einladungen):** „Abbrechen setzt alle offenen Aufträge auf `abgebrochen`“ (AD-5 wörtlich).
- **Einheit B (Wunschliste-Bestätigung FR-24, Rückmeldung FR-20):** legt während eines laufenden Einladungslaufs Aufträge an.
- **Bruch:** Der Abbruch des Einladungslaufs storniert die Bestätigungsmails der Gäste. Ohne Priorität warten Gast-Bestätigungen hinter 70 Einladungen etwa 7 Minuten. Die UX verlangt bei Einzelversand und Testmail „sofort ohne Etappen“ mit direkter Fehlermeldung. Das widerspricht AD-5, wenn jede Mail nur über den Scheduler läuft. Eine Story baut deshalb `versandeSofort()`, die andere nicht.
- **AD-Fix (AD-5 schärfen):** Jeder Auftrag trägt `lauf_id` (nullable) und `prioritaet` (`EINZEL`/`MASSE`). Abbrechen wirkt nur auf die Aufträge eines `lauf_id`. `EINZEL` (Bestätigungen, ein Link, ein Reminder, Testmail) wird vor jeder Etappe zuerst und ausserhalb des 10er-Kontingents versendet, aber trotzdem über die Outbox. Es läuft höchstens ein Massenlauf gleichzeitig, erzwungen im `versand`-Service.

## 5. Reservations-Überbuchung trotz `@Version` — K

- **Einheit A (Gast-Bestätigung, `wunschliste`):** legt pro Geschenk eine `Reservation` neu an; die Verfügbarkeit wird als `anzahl - count(reservationen)` berechnet. Das ist regelkonform: Die neue Zeile braucht keine Version.
- **Einheit B (Admin hebt Reservation auf / ändert Anzahl):** pflegt ein Feld `verfuegbar` auf `Geschenk` mit `@Version`.
- **Bruch:** Mit A ändert sich die `Geschenk`-Zeile bei einer Reservation nicht, `@Version` greift also nie, und zwei gleichzeitige Bestätigungen überbuchen (S3 verletzt). A und B verwenden zudem zwei Wahrheiten für die Verfügbarkeit.
- **AD-Fix (AD-4 schärfen):** `Geschenk.verfuegbar` ist der einzige Zähler. Jede Reservation, jede Aufhebung und jede Anzahländerung ändert diesen Zähler am `Geschenk` (Versionserhöhung erzwungen) in derselben Transaktion. Dazu kommt ein DB-`CHECK (verfuegbar >= 0)`, portabel. Ein Integrationstest mit parallelen Bestätigungen gegen beide DBs ist Pflicht.

## 6. Vorschau-Gate vs. Healthcheck, CSRF und Sperre — K

- **Einheit A (Vorschau-Gate, `common`):** Filter vor Spring Security, sperrt „jeden Aufruf der App“ (UX-IA).
- **Einheit B (Betrieb, AD-19):** Der Docker-Healthcheck ruft `/actuator/health` ohne Cookie.
- **Bruch:** Der Healthcheck bekommt die Gate-Seite oder einen Redirect, der Container gilt als `unhealthy`, und je nach Konfiguration folgt eine Neustartschleife (S5). Das Gate-Formular liegt vor Spring Security, hat also kein CSRF und keine Fehlversuchssperre, und das gemeinsame Passwort ist frei brute-forcebar. Der Signaturschlüssel des Cookies ist nicht festgelegt: Bei einem Zufallsschlüssel pro Start fliegen alle Tester nach jedem Neustart raus, obwohl FR-46 30 Tage verlangt.
- **AD-Fix (AD-8 schärfen):** Ausnahmeliste des Gates: `/actuator/health` (nur intern), statische Assets, Gate-Formular. HMAC-Schlüssel als eigenes Secret (AD-14). Das Gate-Formular trägt ein eigenes CSRF-Token und hat eine Drosselung (z.B. 5 Versuche pro IP und 5 Min.). Gate-Fehler werden ohne Passwort geloggt.

## 7. Querlesen zwischen Bereichen: Zyklen und Aktivitäten-Feed — H

- **Einheit A (Gästeliste, Spalte „x/y beantwortet“):** `gaeste` → `rueckmeldung`-Service.
- **Einheit B (Rückmeldedialog):** `rueckmeldung` → `gaeste`/`zugang`-Service (welche Anlässe darf der Haushalt beantworten).
- **Bruch:** Ein Service-Zyklus ist erlaubt, denn AD-2 verbietet ihn nicht. Er führt zu Spring-Zyklen bzw. `@Lazy`-Hacks. Für „Letzte Aktivitäten“ (Dashboard) legt eine Story eine Aktivitätstabelle in `dashboard` an, in die alle Bereiche schreiben (`rueckmeldung` → `dashboard` → `rueckmeldung` = Zyklus). Eine andere lässt jeden Bereich `letzteAktivitaeten()` in eigener Form liefern. Rückgaben sind mal Entities, mal DTOs.
- **AD-Fix (AD-2 schärfen):** Feste, azyklische Schichtung der Bereiche: `common` < `zugang` < `gaeste` < {`inhalte`, `rueckmeldung`, `wunschliste`, `fotos`} < `dashboard`; `versand` hängt nur von `common` ab (siehe #3). Aufwärts wird nur über `ApplicationEvent` kommuniziert. Services geben nie Entities heraus, nur `record`-DTOs aus `<bereich>.service`. ArchUnit prüft `slices().should().beFreeOfCycles()`. Aktivitäten entstehen als Events, die `dashboard` in einer eigenen Tabelle sammelt.

## 8. Rolle/Anlass als geteilte Datenform — H

- **Einheit A (`rueckmeldung`):** `enum Anlass {APERO, HOCHZEIT, FERIEN}`, gespeichert als Ordinal.
- **Einheit B (`fotos`):** `enum Bereich {Apero, Hochzeit, Ferien}`, gespeichert als String; `gaeste` speichert Rollen kommagetrennt in einer Spalte.
- **Bruch:** Mappings, Filter-Parameter (`?anlass=`), Import und Reset sind inkompatibel, und Rollen- und Anlassprüfungen lassen sich nicht vergleichen.
- **AD-Fix (Konvention):** `Rolle` und `Anlass` liegen als Enums in `common`; `Anlass.rolle()` bildet auf die Rolle ab. Persistiert wird immer `@Enumerated(STRING)` mit Grossbuchstaben, Rollen in einer Join-Tabelle `konto_rolle`. URL-Parameter nutzen den Enum-Namen in Kleinbuchstaben.

## 9. Form der Übersetzungsspeicherung und Ausfallverhalten — H

- **Einheit A (Geschenk, `wunschliste`):** Spalten `text_de`, `text_fr`, `text_it`, `text_en` plus `status`.
- **Einheit B (künftig mehrsprachiger Inhalt, oder Rundmail-Vorschau):** Kindtabelle `uebersetzung(entity, sprache, text)`.
- **Bruch:** Es gibt zwei Speicherformen und zwei Fallback-Logiken. AD-12 sagt bei einem Ausfall „DE speichern, Status `ausstehend`“, die UX (State Patterns) dagegen „Felder leer, Speichern erst mit allen Sprachen“. Wer `ausstehend` später übersetzt, ist nicht geregelt (kein Job). Was ein FR-Gast bei `ausstehend` sieht, ebenfalls nicht.
- **AD-Fix (AD-12 schärfen):** `@Embeddable MehrsprachigerText` (4 Spalten + `UebersetzungsStatus {AUTO, BEARBEITET, AUSSTEHEND}`) in `common` ist die einzige Form. Die Anzeige fällt auf DE zurück, wenn die Sprache leer ist. Den Widerspruch mit der UX vorab entscheiden; bei `ausstehend` kommt eine Admin-Aktion „erneut übersetzen“ dazu, kein stiller Job.

## 10. Sprache: Cookie vs. Profil, Admin nur DE — M

- **Einheit A (`common` LocaleResolver):** Cookie vor Accept-Language.
- **Einheit B (Story „Login“):** setzt nach dem Login die Profilsprache als Locale, und der Sprachumschalter schreibt ins Profil.
- **Bruch:** Ob die Mails des Gastes ihre Sprache wechseln, hängt davon ab, welche Story den Umschalter baut (offene UX-Annahme). Die Admin-UI ist laut UX „nur DE“: Eine Story hartkodiert dort Texte (Verstoss gegen die Konvention, aber naheliegend), eine andere legt Keys an. Fehlen Keys in `messages_fr`, greift Spring auf die Systemlocale des Containers zurück.
- **AD-Fix (AD-11 schärfen):** Ein einziger `LocaleResolver` in `common` mit der Reihenfolge Cookie > Profil (nur beim Login als Cookie-Initialwert) > Accept-Language > DE. Der Umschalter ändert die Profilsprache **nicht**. Admin-Texte sind ebenfalls Keys, nur in `messages.properties` (DE); `/admin/**` erzwingt Locale DE. `spring.messages.fallback-to-system-locale=false`.

## 11. Sperre/Rollenänderung vs. In-Memory-Session — M (S4)

- **Einheit A (Admin sperrt Konto / entzieht Rolle WUNSCHLISTE):** ändert die DB.
- **Einheit B (AD-10 Sessions im Speicher):** Das `Authentication`-Objekt in der Session trägt die alten Rollen.
- **Bruch:** Ein gesperrter Gast oder einer ohne Rolle bleibt bis zum Ablauf der Session drin und sieht weiter Inhalte (S4).
- **AD-Fix (AD-7 schärfen):** Bei Sperre, Rollenänderung, E-Mail-Änderung und Löschung werden die Sessions des Kontos über `SessionRegistry` beendet, oder Rollen werden pro Request aus der DB geladen.

## 12. Löschen und Testdaten-Reset über Bereichsgrenzen — M

- **Einheit A (Gast löschen, FR-27):** löscht das Konto; die UX verlangt, dass Reservationen aufgehoben werden.
- **Einheit B (`wunschliste`):** hat einen FK `reservation.konto_id` → Löschen scheitert, oder die Story lässt FKs über Bereichsgrenzen weg und hinterlässt verwaiste Reservationen. Der Reset (FR-49) braucht dieselbe Orchestrierung über alle Bereiche plus `/data` und die Outbox.
- **AD-Fix (neu):** Fremdschlüssel über Bereichsgrenzen sind erlaubt, aber ohne `ON DELETE CASCADE`. Löschen läuft über ein Event `KontoWirdGeloescht` (synchron, gleiche Transaktion), auf das jeder Bereich reagiert. Der Reset ruft pro Bereich `zuruecksetzen()` in definierter Reihenfolge (oberste Schicht zuerst, siehe #7).

---

## Zusätzlich bemerkt (ohne Paar)

- Fotos aus `/data`: Eine Story könnte einen `ResourceHandler` auf `/data` legen und damit die Rollenprüfung pro Anlass umgehen. Regel: Fotos nur über einen Controller mit Anlass-Rollenprüfung, nie als statische Ressource.
- AD-9 301 `/produktion/**` nach Go-live und Cookie `Path=/produktion` (Sprache): Das alte Sprach-Cookie greift nicht mehr. Akzeptabel, aber bewusst notieren.
- Anmeldeschluss (FR-34): Besitzer nicht genannt (`rueckmeldung` oder Einstellungen?). Im Bereichsschnitt festlegen.
