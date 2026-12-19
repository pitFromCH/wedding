# Sprint Change Proposal – 2026-12-19

**Thema:** Platzhalter unter `/` in der App, App unter `/produktion` – eine Adresse für alles
**Auslöser:** Peter beim lokalen Test nach der Epic-1-Retrospektive
**Modus:** Batch
**Status:** Freigegeben von Peter am 2026-12-19, angewendet

---

## 1. Issue Summary

**Problem:** Peter erwartet, dass unter derselben Adresse wie die App (`https://janaundclaudio.andreses.ch:8086/`) der Platzhalter erscheint und die App unter `/produktion` läuft. Beim Go-live soll der Platzhalter wegfallen und die App unter `/` erscheinen.

**Ist-Stand (gebaut in Story 1.5, Architektur AD-15):** Der Platzhalter läuft als eigener nginx-Container auf **Port 8085** (HTTP). Die App läuft auf **Port 8086** (HTTPS) mit Kontextpfad `/produktion`; ausserhalb davon antwortet sie nicht. Unter `https://…:8086/` kommt deshalb heute nichts.

**Befund:** Das PRD verlangt bereits, was Peter erwartet – FR-45: „Bis zum Go-live sehen Besucher unter `/` immer die bestehende Platzhalterseite“, UJ-3: „Die App läuft in einem eigenen Bereich“. Erst die Architektur (AD-15) und Story 1.5 haben `/` als „`/` auf einem anderen Port“ umgesetzt. Die Korrektur bringt Architektur und Epics zurück auf die PRD-Absicht.

**Entdeckt:** 2026-12-19 beim lokalen Start des Containers (`http://127.0.0.1:8086/` → Weiterleitung, kein Platzhalter; `:8085` lokal leer).

**Entscheidungen von Peter (2026-12-19):**
- Der Platzhalter-Container auf **8085 läuft bis zum Go-live parallel** weiter (wie bisher geplant).
- Der Platzhalter wird in der App **unverändert** ausgeliefert, mit **eigenen Headern wie heute im nginx** (ohne die strikte CSP der App, weil er Inline-Style, Inline-Script und Google Fonts nutzt).

---

## 2. Impact Analysis

### Checkliste

| # | Punkt | Status |
|---|-------|--------|
| 1.1 | Auslösende Story: 1.5 (Vorschau-Gate, Kontextpfad) | [x] |
| 1.2 | Art: Missverständnis/Fehlinterpretation einer Anforderung (FR-45) in der Architektur | [x] |
| 1.3 | Evidenz: FR-45/UJ-3 vs. AD-15 und `epics.md:523`; lokaler Test | [x] |
| 2.1 | Epic 1 (done) muss um eine Story ergänzt werden → wieder `in-progress` | [!] |
| 2.2 | Neue Story 1.6 nötig | [!] |
| 2.3 | Epic 8: Story 8.5 (Go-live) anpassen; 8.4 (ACME) unberührt | [!] |
| 2.4 | Kein Epic wird obsolet; Epics 2–7 unberührt | [x] |
| 2.5 | Reihenfolge: Story 1.6 vor Story 2.1 | [x] |
| 3.1 | PRD: FR-45 präzisieren, FR-48-Hinweis anpassen; MVP unverändert | [!] |
| 3.2 | Architektur: AD-15, AD-9, AD-19, Topologie, Go-live-Tabelle | [!] |
| 3.3 | UX: nicht betroffen (Platzhalter bleibt unverändert) | [N/A] |
| 3.4 | Betrieb: `Dockerfile`, `.dockerignore`, `docs/betrieb.md`, Tests | [!] |
| 4.1 | Direkte Anpassung (neue Story) machbar | [x] gewählt |
| 4.2 | Rollback nicht nötig – Story 1.5 bleibt gültig | [N/A] |
| 4.3 | MVP-Review nicht nötig | [N/A] |

### Epic Impact
- **Epic 1:** neue Story 1.6; Epic-Status `done` → `in-progress`. Story 1.5 bleibt `done`, ein AC wird als „ersetzt durch 1.6“ markiert.
- **Epic 8:** Story 8.5 – beim Go-live verschwindet der Platzhalter in der App automatisch mit dem Kontextpfad `/`; der 8085-Container wird wie geplant gestoppt.

### Technical Impact
- **Neu in der App:** Ist der Kontextpfad nicht `/`, liefert der eingebettete Tomcat zusätzlich einen rein statischen Bereich auf `/` mit den Dateien aus `platzhalter/` aus (kein Spring, kein Gate, kein Login). Alles unter dem Kontextpfad bleibt die App.
- **Eine Quelle:** Das Image übernimmt `platzhalter/index.html` und `platzhalter/img/` beim Build; keine Kopie im Repo.
- **Kein Proxy, kein zweiter Port:** AD-15 („kein Reverse-Proxy, kein nginx vor der App“) bleibt gewahrt; TLS gilt automatisch auch für den Platzhalter.
- **HSTS:** unverändert erst ab Go-live (8085 läuft per HTTP weiter).
- **Risiko:** gering bis mittel – zweiter Tomcat-Kontext ist Standard, aber neu im Projekt; Pfad-Abgrenzung (`/produktion` darf nie vom Platzhalter beantwortet werden) muss getestet werden.

---

## 3. Recommended Approach

**Direkte Anpassung:** eine neue Story 1.6 in Epic 1, umgesetzt **vor Story 2.1**, dazu Text-Anpassungen in PRD, Architektur und Epics.

**Begründung:** Gäste bekommen von Anfang an die endgültige Adresse; der Go-live bleibt ein reiner Konfigurationswechsel; die Architekturregel „kein Proxy“ bleibt bestehen. Der Aufwand ist eine kleine Story im Bereich `common`/Betrieb.

**Mitgenommen (optional):** Retro-Action-Item 1 (abgelaufene Session auf `/vorschau` → 403) liegt im selben Code (`SicherheitsKonfiguration`, Vorschau) und kann als zusätzliches AC in Story 1.6 erledigt werden.

---

## 4. Detailed Change Proposals

### 4.1 PRD (`prds/prd-wedding-2026-11-29/prd.md`)

**FR-45**

OLD:
> - **FR-45** Bis zum Go-live sehen Besucher unter `/` immer die bestehende Platzhalterseite (Inhalt gemäss `platzhalter/`).

NEW:
> - **FR-45** Bis zum Go-live sehen Besucher unter `/` immer die bestehende Platzhalterseite (Inhalt gemäss `platzhalter/`), und zwar unter derselben Adresse wie die App; die App liegt in einem eigenen Bereich darunter (z. B. `/produktion`).

**FR-48 (Hinweis)**

OLD:
> _(Wie Platzhalter- und App-Container zusammenspielen, klärt die Architektur – siehe Addendum.)_

NEW:
> _(Die App liefert den Platzhalter bis zum Go-live selbst unter `/` aus; mit dem Go-live entfällt er automatisch – siehe Architektur AD-15.)_

Begründung: präzisiert die bestehende Absicht; MVP-Umfang unverändert.

### 4.2 Architektur (`architecture/architecture-wedding-2026-12-06/ARCHITECTURE-SPINE.md`)

**AD-15 – Überschrift:** `[ADOPTED, geändert 2026-12-13]` → `[ADOPTED, geändert 2026-12-13 und 2026-12-19]`

**AD-15 – neue Regel (nach „Kein Reverse-Proxy …“):**
> - Platzhalter in der App: Ist der Kontextpfad nicht `/`, liefert der eingebettete Tomcat zusätzlich einen statischen Bereich auf `/` mit den Dateien aus `platzhalter/` (im Image, read-only) aus; Unbekanntes ausserhalb des Kontextpfads zeigt den Platzhalter. Kein Spring, kein Gate, keine Session. Header wie der bisherige nginx: `X-Content-Type-Options`, `Referrer-Policy`, keine Server-Version, `index.html` mit `no-cache`; keine strikte CSP (Inline-Code und Google Fonts im Platzhalter). Mit Kontextpfad `/` gibt es diesen Bereich nicht.

**AD-15 – Ports**

OLD:
> Ports: App `8086` → intern `8080` (HTTPS, öffentlich), ACME-Port (HTTP, nur bei HTTP-01), Platzhalter `8085` unverändert bis Go-live, Management `8081` nur intern, MariaDB nie publiziert.

NEW:
> Ports: App `8086` → intern `8080` (HTTPS, öffentlich; `/` = Platzhalter, `/produktion` = App bis Go-live), ACME-Port (HTTP, nur bei HTTP-01), alter Platzhalter-Container `8085` läuft parallel bis Go-live, Management `8081` nur intern, MariaDB nie publiziert.

**AD-15 – Go-live**

OLD:
> Go-live ohne Code-Änderung: Kontextpfad `/` (AD-9), Vorschau-Gate aus (AD-8), HSTS an, Platzhalter-Container stoppen, Router-Freigabe 8085 schliessen.

NEW:
> Go-live ohne Code-Änderung: Kontextpfad `/` (AD-9; damit entfällt der Platzhalter in der App), Vorschau-Gate aus (AD-8), HSTS an, Platzhalter-Container 8085 stoppen, Router-Freigabe 8085 schliessen.

**AD-9 – Rule, Ergänzung am Ende:**
> Solange der Kontextpfad nicht `/` ist, gehört `/` ausserhalb davon dem Platzhalter (AD-15).

**AD-19 – Header**

OLD:
> … setzt die App (AD-15); der Platzhalter-nginx behält seine eigenen Header.

NEW:
> … setzt die App (AD-15); der Platzhalter (in der App unter `/` und im alten Container auf 8085) hat eigene, schwächere Header ohne strikte CSP, weil er unverändert übernommen wird.

**Topologie-Diagramm**

OLD:
> `I -->|"HTTPS :8086"| A["App-Container :8086 -> :8080<br/>TLS aus /data/tls, eine Instanz,<br/>non-root, read-only"]`

NEW:
> `I -->|"HTTPS :8086"| A["App-Container :8086 -> :8080<br/>/ = Platzhalter, /produktion = App<br/>TLS aus /data/tls, eine Instanz,<br/>non-root, read-only"]`

**Tabelle „Vorschau und Go-live“ – neue Zeile:**

| Schalter | Vorschau | Go-live |
| --- | --- | --- |
| `/` auf Port 8086 | Platzhalter (aus der App) | Homepage der App |

und bestehende Zeile `Platzhalter-Container / Router 8085 | läuft, liefert /` → `läuft parallel (alte Adresse)`.

### 4.3 Epics (`epics.md`)

**FR-Liste Zeile 101 (FR-45):** wie PRD 4.1.

**AR-33:** Ports-Satz und Go-live-Satz wie AD-15 (4.2); neuer Satz: „Bis Go-live liefert die App unter `/` den Platzhalter aus `platzhalter/` (statischer Tomcat-Bereich, eigene Header ohne CSP).“

**FR-Coverage-Map (Zeile 313):** `| FR-45 | Epic 1 | `/` bleibt Platzhalter |` → `| FR-45 | Epic 1 (Story 1.6) | `/` zeigt Platzhalter aus der App |`

**Story 1.5, AC (Zeile 523)**

OLD:
> **And** der Platzhalter-Container auf Port 8085 bleibt unverändert und liefert weiterhin `/` (FR-45)

NEW:
> **And** der Platzhalter-Container auf Port 8085 bleibt unverändert (FR-45; `/` auf Port 8086 liefert ab Story 1.6 die App selbst)

und Änderungsvermerk: `_Geändert 2026-12-19 (Sprint Change Proposal): Platzhalter unter / auf 8086 in Story 1.6._`

**Neue Story 1.6 (nach Story 1.5):**

> ### Story 1.6: Platzhalter unter `/` in der App
>
> Als Peter (Betreiber),
> möchte ich, dass unter `https://janaundclaudio.andreses.ch:8086/` bis zum Go-live der Platzhalter erscheint und die App unter `/produktion`,
> damit Gäste von Anfang an die endgültige Adresse haben und der Go-live ein reiner Konfigurationswechsel bleibt.
>
> **Acceptance Criteria:**
>
> **Given** der Kontextpfad ist `/produktion`
> **When** ich `/` oder einen beliebigen Pfad ausserhalb von `/produktion` aufrufe
> **Then** zeigt die App den unveränderten Platzhalter aus `platzhalter/` (inkl. Bild), ohne Vorschau-Gate und ohne Session-Cookie (FR-45, AR-33)
> **And** die Antworten tragen `X-Content-Type-Options: nosniff`, `Referrer-Policy` und keine Server-Version; `index.html` hat `Cache-Control: no-cache`, Bilder einen Cache von 7 Tagen (NFR-16)
> **And** `/produktion` und alles darunter beantwortet weiterhin nur die App (Gate, Login, 404-Seite der App)
>
> **Given** der Kontextpfad ist `/`
> **When** die App startet
> **Then** gibt es keinen Platzhalter-Bereich; `/` ist die App (FR-48)
>
> **Given** HTTPS ist aktiv
> **When** ich den Platzhalter aufrufe
> **Then** wird er über denselben TLS-Port 8086 ausgeliefert
>
> **And** das Image übernimmt `platzhalter/index.html` und `platzhalter/img/` beim Build (eine Quelle, keine Kopie im Repo); der Container bleibt read-only und non-root
> **And** ein Integrationstest prüft mit `/produktion`: `/` und `/irgendwas` → Platzhalter mit Headern, `/produktion/` → Vorschau-Gate; mit `/`: kein Platzhalter
> **And** `docs/betrieb.md` und das lokale `compose.yaml` beschreiben die neue Aufteilung; der Container auf 8085 läuft bis zum Go-live parallel
> **And** (aus der Epic-1-Retrospektive) eine abgelaufene Session beim Absenden des Vorschau-Formulars führt zurück auf `/vorschau` statt auf die 403-Seite, mit Test

**Story 8.5 – AC Go-live**

OLD:
> **Then** erscheint unter `/` die Homepage der App ohne Vorschau-Login, Login und Rollen funktionieren unverändert (FR-48, FR-47)

NEW:
> **Then** erscheint unter `/` die Homepage der App statt des Platzhalters ohne Vorschau-Login, Login und Rollen funktionieren unverändert (FR-48, FR-47)

### 4.4 Sprint-Status (`implementation-artifacts/sprint-status.yaml`)
- `epic-1: done` → `in-progress`
- neu: `1-6-platzhalter-unter-root-in-der-app: backlog` (nach 1-5)
- Retro-Action-Item 1 (F1) wird mit Story 1.6 erledigt.

---

## 5. Implementation Handoff

**Scope:** **Minor/Moderate** – eine neue Story und Textanpassungen; kein Replan.

| Wer | Aufgabe |
|-----|---------|
| Claude (nach Freigabe) | Textänderungen 4.1–4.4 anwenden und committen |
| Dev (`/bmad-build`, frischer Kontext) | Story 1.6 umsetzen, vor Story 2.1 |
| Peter | Nach Deploy auf der NAS prüfen: `https://…:8086/` = Platzhalter, `/produktion` = Gate |

**Erfolgskriterien:**
- `https://janaundclaudio.andreses.ch:8086/` zeigt den Platzhalter, `/produktion` die App hinter dem Gate.
- Mit Kontextpfad `/` (Go-live-Konfiguration) erscheint ohne Code-Änderung die App unter `/`.
- Integrationstests grün (mit laufendem Docker).
