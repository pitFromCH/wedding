---
title: "Input-Reconciliation – Anforderungen.md vs. PRD"
created: 2026-11-29
input: Anforderungen/Anforderungen.md
prd: prd.md (draft 2026-11-29)
addendum: addendum.md
---

# Input-Reconciliation: Anforderungen.md ↔ PRD/Addendum

Statuswerte: **abgedeckt** · **teilweise** (Kern abgedeckt, Detail/Qualität verloren) · **Lücke** · **abweichend** (bewusste Entscheidung laut .memlog) · **Widerspruch**

Geprüfte Aussagen: **58**. Ergebnis: 44 abgedeckt, 6 teilweise, 3 Lücken, 3 bewusst abweichend, 2 Widersprüche.

## Allgemeines

| # | Input-Aussage | Abdeckung | Status |
|---|---|---|---|
| 1 | Anwendung für eine Hochzeit | Vision | abgedeckt |
| 2 | Mehrere Prototypen unter `\bootstrap\*`, an denen man sich orientieren kann | Addendum „Frontend … Template der Prototypen unter `\bootstrap\*`“; FR-14 „Zusatzinformationen gemäss Prototypen“ | **teilweise** – siehe Befund B3: Prototypen liegen nur als `bootstrap/prototypen.zip` vor, es gibt mehrere Varianten (laut Memory wedding1, Everly, wedding3); PRD sagt nicht, welche Variante massgeblich ist und wofür (Layout, Galerie, Icon-Set, Wunschliste) |
| 3 | Für den Start ok, GUI wird später nach Wunsch des Brautpaars umgestaltet | Vision („grafische Gestaltung … mehrfach angepasst“), NFR-8 | abgedeckt |
| 4 | Samstag, 7. August 2027, Trinkhalle Matten, Matten bei Interlaken | Vision | abgedeckt |
| 5 | Apéro im Schloss Hünegg | Vision | abgedeckt |
| 6 | Ferien in der Toskana | Vision | abgedeckt |

## Fachliche Anforderungen – Grundsätzliches, Platzhalter, Vorschau

| # | Input-Aussage | Abdeckung | Status |
|---|---|---|---|
| 7 | Mehrsprachig DE, FR, IT, RM, EN | FR-3, NFR-7 | abgedeckt (PRD präzisiert Browsersprache/Fallback DE/Umschalter) |
| 8 | `/` (heute 192.168.1.10:8085) zeigt immer die Platzhalterseite gemäss `\platzhalter` | FR-45, Addendum (nginx, Port 8085→8080) | abgedeckt |
| 9 | Neue App in eigenem Bereich, geschützt durch gemeinsamen Vorschau-Login (z. B. Cookie) | FR-46 (Cookie 30 Tage), UJ-3 | abgedeckt |
| 10 | Nach Vorschau-Login funktioniert App vollständig inkl. persönlicher Logins/Rollen | FR-47 | abgedeckt |
| 11 | Beim Go-live entfällt Vorschau-Login, App ersetzt Platzhalter unter `/` | FR-48, UJ-3 | abgedeckt |

## Gäste-Seite

| # | Input-Aussage | Abdeckung | Status |
|---|---|---|---|
| 12 | Gäste-Seite, Inhalte je nach Rolle (Prototypen) | FR-12, FR-13, FR-14 | abgedeckt |
| 13 | Nur die Homepage ist für alle sichtbar | FR-1, FR-13, NFR-3 | abgedeckt |
| 14 | Homepage enthält *minimale* Informationen zur Hochzeit, *eventuell* zu Braut und Bräutigam | FR-1 („Brautpaar, Datum, Ort“) | **teilweise** – „minimal“ übernommen; der qualitative Spielraum („eventuell Infos zu Braut/Bräutigam“, z. B. kurze Vorstellung/Foto) ist auf „Brautpaar“ (Namen) reduziert. Unklar, ob Homepage Login-Formular und Sprachumschalter direkt enthält (implizit via FR-2/FR-3, UJ-1 Schritt 5) |
| 15 | Drei Bereiche plus Wunschliste | F3, F5 | abgedeckt |
| 16 | Apéro: sichtbar mit Rolle APERO | FR-12/13 | abgedeckt |
| 17 | Apéro: Infos (Ort, Zeit usw.) plus *wenige* Zusatzinfos (siehe Prototypen) | FR-14 | teilweise – „wenige“ (bewusst schlank) nicht festgehalten; Inhalte nur über Prototyp-Verweis definiert |
| 18 | Apéro: eine *coole* Fotogalerie | FR-15 (Übersicht, Vollbild, Blättern/Wischen; Gestaltung in UX-Phase) | **teilweise** – funktionales Minimum abgedeckt, der qualitative Anspruch („cool“ = visuell besonders, Wow-Effekt) fehlt als Akzeptanz-/UX-Ziel; Delegation an UX laut Memlog bewusst |
| 19 | Hochzeit: sichtbar mit Rolle HOCHZEIT | FR-12/13 | abgedeckt |
| 20 | Hochzeit: Infos + wenige Zusatzinfos (Prototypen) | FR-14 | teilweise (wie #17) |
| 21 | Hochzeit: coole Fotogalerie | FR-15 | teilweise (wie #18) |
| 22 | Ferien: sichtbar mit Rolle FERIEN | FR-12/13 | abgedeckt |
| 23 | Ferien: Infos + wenige Zusatzinfos (Prototypen) | FR-14 | abgedeckt (Detail wie #17) |
| 24 | Ferien: coole Fotogalerie | FR-15 | abgedeckt (Qualität wie #18) |
| 25 | Wunschliste sichtbar bei Rolle WUNSCHLISTE | FR-21, FR-12 | abgedeckt |
| 26 | Gast wählt 1..n Geschenke und reserviert sie; verfügbare Anzahl je −1 | FR-22, FR-23 | abgedeckt |
| 27 | Gast bestätigt Auswahl → Admin und Gast erhalten Mail mit minimalen Infos | FR-23, FR-24, NFR-4 | abgedeckt |

## Anmeldung

| # | Input-Aussage | Abdeckung | Status |
|---|---|---|---|
| 28 | Rollen APERO/HOCHZEIT/FERIEN → zusätzlich Anmeldedialog inkl. Hinweis Anmeldeschluss | FR-16, FR-34, UJ-1 | abgedeckt |
| 29 | Nur Anmeldemöglichkeiten der eigenen Rollen sichtbar/aktiv | FR-17 | abgedeckt |
| 30 | Gast kann trotz Einladung an einem Teil nicht teilnehmen | FR-17 (Zu-/Absage pro Anlass) | abgedeckt |
| 31 | Bei Anmeldung Mail an Admin und Gast | FR-20 | abgedeckt |
| 32 | Anzahl Personen und optionale Bemerkung | FR-17 (1–10, eine Zahl für alle Anlässe) | abgedeckt (präzisiert) |
| 33 | In der Mail nur das Minimum – keine Details | FR-20, NFR-4 | abgedeckt |
| 34 | Admin-Dashboard der Anmeldungen, sortierbar nach Name, Vorname, Anmeldung | FR-43, FR-44 | abgedeckt |
| 35 | Abmeldungen werden verwaltet, Mail wird versendet | FR-18, FR-20, FR-43 | abgedeckt |

## Administration – User

| # | Input-Aussage | Abdeckung | Status |
|---|---|---|---|
| 36 | User verwalten mit Name, Vorname, E-Mail | FR-26, FR-27 (+ Sprache) | abgedeckt – **aber** siehe Widerspruch W1 („löschen“) |
| 37 | Einem User eine oder mehrere Rollen zuweisen | FR-28 | abgedeckt |
| 38 | Rollen ADMINISTRATOR, APERO, HOCHZEIT, FERIEN, WUNSCHLISTE, kumulierbar | FR-28 | abgedeckt |
| 39 | ADMINISTRATOR sieht alles, administriert User und Geschenke | FR-12, FR-28, F6, F7 | abgedeckt (offen: erhält der Admin auch den Anmeldedialog für alle Anlässe? FR-16 vs. „sieht alles“ – Kleinigkeit für UX/Stories) |
| 40 | APERO/HOCHZEIT/FERIEN/WUNSCHLISTE sehen Homepage + jeweiligen Inhalt | FR-12, FR-13 | abgedeckt |
| 41 | Admin kann User sperren und reaktivieren | FR-29, FR-5 | abgedeckt |

## Administration – Fotos & Wunschliste

| # | Input-Aussage | Abdeckung | Status |
|---|---|---|---|
| 42 | Pro Bereich Fotos hochladen/löschen – nur Admin | FR-42; Abgrenzung (Gäste-Upload später) | abgedeckt |
| 43 | Admin administriert Wunschliste | F7 | abgedeckt |
| 44 | Beliebig viele Geschenke, Anzahl pro Geschenk | FR-36 | abgedeckt |
| 45 | Admin wird beim Text unterstützt (Textunterstützung über Vorlagen/Textbausteine) | FR-37 | **Lücke (Präzisierung)** – FR-37 nennt nur „Vorlagen/Textbausteine“; offen, woher diese kommen (fest in App? pflegbar?), ob sie mehrsprachig sind und wie sie mit der automatischen Übersetzung (FR-36) zusammenspielen. Nicht testbar formuliert |
| 46 | Automatisch passendes Icon aus fester Icon-Auswahl (siehe Prototypen), manuell änderbar | FR-38 | teilweise – Mechanik abgedeckt, aber Verweis „siehe Prototypen“ als Quelle des Icon-Sets fehlt (welches Set, wie viele Icons) |
| 47 | Vorerst keine KI | FR-38 („Keine KI“) | **Widerspruch W2** – FR-33/FR-36 führen eine externe maschinelle Übersetzungs-API ein (DeepL/Google/Supertext = neuronale MT, faktisch KI). Laut Memlog bewusst entschieden, aber der Konflikt mit „keine KI“ ist im PRD nicht aufgelöst |
| 48 | Idee: mehrsprachige Stichwortlisten (Kaffee/café/caffè/coffee) mit Fallback-Icon | FR-38 | abgedeckt |
| 49 | Admin-Dashboard reservierte Wünsche pro Gast | FR-40 | abgedeckt |
| 50 | Übersicht ganze Wunschliste (offen + reserviert) | FR-39 | abgedeckt |

## Technische Anforderungen

| # | Input-Aussage | Abdeckung | Status |
|---|---|---|---|
| 51 | Spring Boot (aktuell), Thymeleaf, Bootstrap (vorerst Prototyp-Template), Multi-Tier, REST + Swagger/OpenAPI | Addendum „Technische Vorgaben“ | abgedeckt |
| 52 | MariaDB 10, später PostgreSQL, beide kompatibel | NFR-9, Addendum | abgedeckt |
| 53 | DB 192.168.1.10, `wedding`/`wedding`; Passwort nur via Env/Docker-Secret | Addendum, NFR-2 | abgedeckt |
| 54 | Mail über gmx.ch, Zugangsdaten via Env/Secret | Addendum, NFR-2 | abgedeckt |
| 55 | Domain janaundclaudio.andreses.ch (später janaundclaudio.ch), nur TLS, Let's Encrypt mit Auto-Renewal | NFR-1, Addendum | abgedeckt |
| 56 | Docker-Image; nach jedem Release neues Image bauen und exportieren | NFR-10, Addendum | abgedeckt |

## Weiteres

| # | Input-Aussage | Abdeckung | Status |
|---|---|---|---|
| 57a | Magic Link: persönlich, zeitlich begrenzt, setzt Passwort; danach E-Mail+Passwort; Passwort vergessen per Magic Link | FR-6, FR-8, FR-9, FR-10, FR-2 | abgedeckt |
| 57b | Offen: TOTP mindestens für ADMINISTRATOR prüfen | Abgrenzung „TOTP – später“ | **bewusst abweichend** (Memlog: TOTP nicht in v1) |
| 57c | 3 Fehleingaben → 5 Min. warten; 5 Fehleingaben → Sperre, nur Admin reaktiviert | FR-4, FR-5, FR-29 | abgedeckt (PRD präzisiert „aufeinanderfolgend“, Reset nach Erfolg) |
| 58 | Testabdeckung > 80 %; sauberer, dokumentierter Code, ggf. Refactoring | NFR-13 | abgedeckt |

## Bewusste Abweichungen (keine Lücke)

| Thema | Input | PRD | Quelle |
|---|---|---|---|
| TOTP | „mindestens für Admin prüfen“ | später, nicht v1 | Memlog „TOTP fuer Admin: spaeter“ |
| Inhaltstexte | implizit (Infos zu Anlässen) | fest in App, nicht im Admin pflegbar | Memlog „Inhaltstexte nicht im Admin konfigurierbar“ |
| Datenlöschung | nicht im Input | keine Löschfunktion, manuelle Löschung App+DB nach 6 Monaten (FR-35 entfällt) | Memlog „Keine Loeschfunktion in der App“ |

Erweiterungen des PRD gegenüber dem Input (keine Lücke, nur zur Kenntnis): Excel/CSV-Import (FR-26), Einladungsversand/Reminder (FR-30–32), Rundmail mit Übersetzung (FR-33), automatische Übersetzung der Geschenktexte (FR-36), Reservation aufheben (FR-41), Testdaten-Reset (FR-49), initialer Admin via Secret (FR-50), Erfolgskriterien S1–S5, Logs (NFR-14), Performance (NFR-12).

## Befunde (priorisiert)

**W1 – Widerspruch „Löschen“ im PRD selbst.** Abgrenzung sagt „Löschfunktion in der App – Löschung erfolgt manuell“, FR-27 erlaubt dagegen „Gäste … löschen“ und FR-36 „Geschenke … löschen“. Gemeint ist laut Memlog nur die Datenlöschung nach 6 Monaten (Retention).
→ Vorschlag: Abgrenzung umformulieren zu „Automatische bzw. gesammelte Datenlöschung nach dem Fest (Retention) – erfolgt manuell (App + DB)“; Einzel-Löschen in FR-27/FR-36 bleibt.

**W2 – „Vorerst keine KI“ vs. externe Übersetzungs-API.** Input schliesst KI-Anbindung aus; FR-33/FR-36 führen maschinelle Übersetzung (neuronale MT) ein. Bewusst entschieden, aber nicht als Abweichung dokumentiert.
→ Vorschlag: In FR-38 bzw. Abgrenzung klarstellen: „Keine KI/LLM für Icon-Zuordnung und Textunterstützung; maschinelle Übersetzung über externe API ist bewusst zugelassen (Datenschutz gemäss NFR-5)“.

**B3 – Prototyp-Verweis unscharf.** Input stützt mehrere Aspekte auf die Prototypen (Zusatzinfos, Icon-Set, Gesamtorientierung). Im PRD steht nur FR-14 und ein Addendum-Satz; `bootstrap/` enthält nur `prototypen.zip` mit mehreren Varianten.
→ Vorschlag: Addendum-Abschnitt „Referenz-Prototypen“: Ablageort (`bootstrap/prototypen.zip`), Varianten, welche massgeblich ist (oder: Entscheid in UX-Phase), wofür sie gilt (Inhalte der Anlass-Seiten, Icon-Set FR-38, Wunschliste-Darstellung, Bootstrap-Template).

**L4 – Textunterstützung (FR-37) nicht spezifiziert.** Quelle, Pflege, Mehrsprachigkeit der Vorlagen/Textbausteine offen; Zusammenspiel mit Auto-Übersetzung unklar.
→ Vorschlag: FR-37 präzisieren, z. B. „feste, in der App hinterlegte Liste deutscher Textbausteine je Geschenk-Kategorie, auswählbar und frei editierbar; Übersetzung danach gemäss FR-36“.

**L5 – Qualitative Ansprüche nur implizit.** „Coole Fotogalerie“ und „Homepage evtl. mit Infos zu Braut und Bräutigam“ sind auf funktionale Minima reduziert; „wenige Zusatzinfos“ fehlt.
→ Vorschlag: FR-15 um ein UX-Ziel ergänzen („visuell ansprechende, moderne Galerie als Highlight – Gestaltung in UX-Phase“), FR-1 um „optional kurze Vorstellung des Brautpaars“, FR-14 um „bewusst knapp“.

Kleinigkeit (nicht blockierend): Verhalten des Anmeldedialogs für den ADMINISTRATOR (sieht alles – meldet er sich auch an?) in UX/Stories klären.
