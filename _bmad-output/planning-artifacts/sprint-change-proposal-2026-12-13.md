---
title: 'Sprint Change Proposal: TLS in der App und neue Story 8.4 (ACME)'
date: 2026-12-13
author: Peter (mit Developer-Agent)
status: freigegeben
scope: Moderate
trigger: Story 1.5 (Vorschau-Gate, Kontextpfad, Security-Header)
---

# Sprint Change Proposal: TLS in der App und neue Story 8.4 (ACME)

## 1. Problem

Die Planung sah vor der App einen DSM-Reverse-Proxy und einen Platzhalter-nginx vor. Der DSM-Proxy sollte TLS, Let's Encrypt und HSTS übernehmen, der nginx `/produktion/` an die App weiterleiten (AD-15, AR-33).

Bei der Umsetzung von Story 1.5 hat Peter diesen Aufbau verworfen:

- Am DSM ändert sich nichts. Der Platzhalter bleibt unverändert auf Port 8085.
- Die App soll direkt per HTTPS erreichbar sein, mit einem Let's-Encrypt-Zertifikat, das Spring Boot selbst verwendet. Einen zusätzlichen nginx braucht es nicht.

Story 1.5 ist so umgesetzt und `done` (main `02bab10`):

- TLS terminiert in der App, über ein SSL-Bundle aus `/data/tls/`, das ohne Neustart neu lädt.
- Im Profil `nas` ist `forward-headers-strategy=none`.
- HSTS ist aus, weil der Platzhalter auf demselben Host per HTTP läuft und HSTS für alle Ports eines Hosts gilt.

Das Zertifikat holen und erneuern (ACME) wurde bewusst in eine eigene Story ausgelagert. Da Router-Port 80 heute auf einen bestehenden Apache-Server zeigt, kommt diese Story nach hinten: als Story 8.4 vor den Go-live. Bis dahin legt Peter das Zertifikat von Hand in `/data/tls/`.

Die Folge: PRD (NFR-16), Architektur (AD-9, AD-15, AD-19, Diagramm, Go-live-Tabelle) und Epics (Story 1.5, AR-31, AR-33, Story 7.x, Go-live-Story) beschreiben noch den alten Aufbau. Ausserdem fehlt die ACME-Story. Ohne sie ist NFR-1 (automatisch erneuertes Zertifikat) nicht erfüllt.

Art der Änderung: neuer Wunsch des Stakeholders, kein technischer Fehler.

## 2. Auswirkungen

**Epics**

- Epic 1 bekommt keine neue Story und kann nach Story 1.5 abgeschlossen werden.
- Epic 8 erhält die neue Story 8.4 (ACME) vor dem Go-live; der Go-live wird Story 8.5.
- Epic 7 (Fotos hochladen): Die 20-MB-Zeile nennt nginx und den DSM-Proxy. Sie wird angepasst.
- Epic 8 (Go-live, neu Story 8.5): Die Schritte nennen die DSM-Regel. Sie werden angepasst, und ein HSTS-Test kommt dazu.
- Kein Epic fällt weg, und die Reihenfolge bleibt gleich.

**Stories**

- Story 1.5 (`done`): Die Abnahmekriterien werden an den gebauten Stand angepasst.
- Story 8.4 (ACME): neu, `backlog`.
- Story 7.x und Story 8.5 (bisher 8.4): Text angepasst, Umfang praktisch gleich.

**Artefakte**

- PRD `prd.md`: NFR-16, HSTS erst ab Go-live; `updated` wird nachgeführt.
- PRD `addendum.md`: Die offenen Architekturfragen zu Platzhalter und Go-live werden als beantwortet vermerkt.
- `ARCHITECTURE-SPINE.md`: AD-15 wird neu geschrieben. AD-9 und AD-19 werden ergänzt, dazu Technologie-Tabelle, Betriebsdiagramm, Go-live-Tabelle und Kopf.
- UX: nicht betroffen.

**Technik**

- Code, `deploy/nas/compose.yaml` und `docs/betrieb.md` sind mit Story 1.5 schon auf dem neuen Stand.
- Story 8.4 bringt die Bibliothek acme4j dazu. Router-Port 80 zeigt heute auf einen Apache; der Challenge-Weg (Port 80 direkt, Weiterleitung durch den Apache oder DNS-01) wird zu Beginn von Story 8.4 entschieden.
- `docs/betrieb.md` verweist auf Story 1.6 und wird auf Story 8.4 umgestellt.
- Nach dem Go-live ist die Gäste-Adresse `https://janaundclaudio.andreses.ch:8086`.
- Alte Links auf `:8085` funktionieren nach dem Go-live nicht mehr. Eine HTTP-Umleitung würde sich mit HSTS nicht vertragen.

**Punkte in `deferred-work.md`:** Story 8.4 deckt diese Einträge ab:

- „ACME / Let's Encrypt in der App“
- „TLS-Reload-Test und Warnung vor Zertifikatsablauf“

## 3. Empfohlener Weg

**Option 1, direkte Anpassung.** Story 8.4 (ACME) kommt neu dazu, und die Planungsdokumente werden an den Stand von Story 1.5 angeglichen.

- Ein Rollback von Story 1.5 ist nicht sinnvoll. Der neue Aufbau ist einfacher, denn es gibt keinen Proxy und keinen nginx vor der App.
- Am MVP ändert sich nichts.
- **Aufwand:** Die Dokumentenänderungen sind klein. Story 8.4 hat den Umfang einer mittleren Story.
- **Risiko:** niedrig. Die Erneuerung per ACME ist der einzige neue bewegliche Teil, und Staging-Server, Warn-Logs und Weiterlaufen mit dem alten Zertifikat sichern sie ab.
- **Zeitplan:** Story 8.4 kommt erst vor dem Go-live. Epic 1 kann abgeschlossen werden, die übrigen Epics verschieben sich nicht. Bis Story 8.4 ist NFR-1 nur teilweise erfüllt (TLS ja, Erneuerung von Hand).

**Entscheide von Peter (2026-12-13):**

- Die ACME-Story kommt nach hinten (Epic 8, vor dem Go-live), weil Router-Port 80 heute auf einen Apache-Server zeigt.
- Der Challenge-Weg wird erst beim Bau von Story 8.4 entschieden: Port 80 direkt auf die App, Weiterleitung durch den Apache oder DNS-01.
- Nach dem Go-live erreichen Gäste die App unter `https://janaundclaudio.andreses.ch:8086`, also mit Port.
- HSTS kommt erst mit dem Go-live, wenn der Platzhalter gestoppt und die Router-Freigabe 8085 geschlossen ist.

## 4. Änderungen im Detail

### 4.1 Epics (`epics.md`)

**A. Neue Story 8.4** in Epic 8, nach Story 8.3 und vor dem Go-live. Der bisherige Go-live (8.4) wird Story 8.5. In der Querschnittszeile der Abdeckung wird ergänzt: „Zertifikatserneuerung (NFR-1) in Epic 8, Story 8.4“; in der Epic-8-Kurzbeschreibung kommt „Let's-Encrypt-Zertifikat per ACME“ dazu.

```
### Story 8.4: Let's-Encrypt-Zertifikat per ACME in der App

Als Peter (Betreiber),
möchte ich, dass die App ihr Let's-Encrypt-Zertifikat selbst holt und erneuert,
damit die NAS ohne Handarbeit per HTTPS erreichbar bleibt (NFR-1).

**Hinweis:** Router-Port 80 zeigt heute auf einen bestehenden Apache-Server. Zu Beginn der Story wird entschieden, wie die Challenge die App erreicht: Port 80 direkt auf einen ACME-Port der App, Weiterleitung von `/.well-known/acme-challenge/` durch den Apache an die App, oder DNS-01. Bis dahin liegt das Zertifikat von Hand in `/data/tls/` (Story 1.5).

**Acceptance Criteria:**

**Given** ACME ist per Env aktiv, Domain und Kontakt-E-Mail sind konfiguriert, und der gewählte Challenge-Weg ist eingerichtet
**When** die App startet und kein gültiges Zertifikat in `/data/tls/` liegt
**Then** legt sie einen ACME-Kontoschlüssel in `/data/tls/` an (einmalig, wiederverwendet), besteht die Challenge und schreibt `fullchain.pem` und `privkey.pem` nach `/data/tls/`
**And** der HTTPS-Port übernimmt das neue Zertifikat ohne Neustart (Reload aus Story 1.5)
**And** bei HTTP-01 beantwortet der ACME-Port der App nur `/.well-known/acme-challenge/**`; alles andere leitet er per 301 auf die HTTPS-Adresse um

**Given** ein Zertifikat läuft in weniger als 30 Tagen ab
**When** die tägliche Prüfung läuft
**Then** erneuert die App es; schlägt das fehl, bleibt das alte Zertifikat aktiv, ein WARN-Log nennt Grund und Ablaufdatum, und die App versucht es später erneut
**And** unter 14 Tagen Restlaufzeit schreibt die App bei jeder Prüfung ein WARN-Log

**Given** die Konfiguration
**When** ich teste
**Then** kann ich den Let's-Encrypt-Staging-Server per Env wählen; ACME ist lokal und in Tests standardmässig aus
**And** ein Test tauscht die PEM-Dateien im Ordner und prüft, dass der HTTPS-Port danach das neue Zertifikat zeigt
**And** Logs enthalten keine privaten Schlüssel
**And** `docs/betrieb.md` beschreibt den gewählten Challenge-Weg (Router bzw. Apache bzw. DNS), Env-Werte, Staging-Test und was bei einem Fehler zu tun ist
```

**B. Story 1.5, Abnahmekriterien an den gebauten Stand anpassen**

Drittes Kriterium (Kontextpfad):

- ALT: `**And** mit forward-headers-strategy=framework und X-Forwarded-Proto: https erzeugt die App nur https-URLs`
- NEU: dieselbe Zeile, ergänzt um `; im Profil nas (kein Proxy davor) ist die Strategie none`

Viertes Kriterium (Header), vor der Zeile zu `Cache-Control` einfügen:

```
**And** es wird kein HSTS gesendet, solange der Platzhalter auf demselben Host per HTTP läuft (HSTS gilt für alle Ports)
```

Letztes Kriterium (nginx/DSM), ALT:

```
**Given** die Platzhalter-nginx-Konfiguration im Repo
**When** sie auf der NAS läuft
**Then** liefert `/` weiterhin den unveränderten Platzhalter (FR-45), und `/produktion/` geht per `proxy_pass` an `127.0.0.1:8086` mit `X-Forwarded-Proto/For` und `client_max_body_size 20m` (AR-33)
**And** eine Betriebsanleitung `docs/betrieb.md` beschreibt DSM-Reverse-Proxy (TLS, Let's Encrypt, HSTS), Ports nur auf `127.0.0.1`, `docker load` des tar, Secrets und den DB-Dump vor jedem Release (NFR-1, AR-32)
```

NEU:

```
**Given** HTTPS ist per Env aktiv und `fullchain.pem`/`privkey.pem` liegen in `/data/tls/`
**When** die App auf der NAS startet
**Then** spricht sie auf Port 8086 direkt HTTPS, ohne Reverse-Proxy oder nginx davor; fehlen die Dateien, bricht der Start mit klarer Meldung ab; geänderte Dateien werden ohne Neustart neu geladen (AR-33)
**And** der Platzhalter-Container auf Port 8085 bleibt unverändert und liefert weiterhin `/` (FR-45)
**And** `deploy/nas/compose.yaml` startet App und MariaDB 10.11; nur Port 8086 ist publiziert
**And** eine Betriebsanleitung `docs/betrieb.md` beschreibt Aufbau und Ports, Zertifikat in `/data/tls/` (bis Story 8.4 von Hand), warum kein HSTS, `docker load` des tar, Secrets, Vorschau-Gate und Sperre sowie den DB-Dump vor jedem Release (NFR-1, AR-32)
```

Begründung: Story 1.5 ist `done`. Die Kriterien sollen beschreiben, was gebaut und getestet ist, damit spätere Stories und die Retrospektive nicht vom alten nginx-Plan ausgehen.

**C. AR-31**

- ALT: `… keine Server-Version; HSTS im DSM-Proxy. Caching: …`
- NEU: `… keine Server-Version; HSTS setzt die App, aber erst ab Go-live (per Env), solange der Platzhalter auf demselben Host per HTTP läuft, ist es aus. Caching: …`

**D. AR-33**, ALT:

```
- AR-33 (AD-15): TLS nur im DSM-Reverse-Proxy (Let's Encrypt, Auto-Renewal, HSTS); DSM und Platzhalter-nginx setzen `X-Forwarded-Proto/For`; Ports nur auf `127.0.0.1` (Platzhalter `8085`, App `8086` → intern `8080`); vor Go-live routet der Platzhalter-nginx `/produktion/` an die App; Go-live = DSM-Regel auf `8086`, Platzhalter stoppen, Kontextpfad `/`, Gate aus.
```

NEU:

```
- AR-33 (AD-15): TLS terminiert in der App (Spring-Boot-SSL-Bundle aus PEM in `/data/tls/`, Neuladen ohne Neustart); Let's Encrypt holt und erneuert die App selbst per ACME (Story 8.4, Challenge-Weg dort entschieden, da Router-Port 80 heute auf einen Apache zeigt; bis dahin Zertifikat von Hand). Kein Reverse-Proxy und kein nginx vor der App, `forward-headers-strategy` im Profil `nas` = `none`. Ports: App `8086` → intern `8080` (HTTPS, öffentlich), ACME-Port (HTTP, nur Challenge, nur bei HTTP-01), Platzhalter `8085` unverändert bis Go-live; MariaDB nie publiziert. Go-live = Kontextpfad `/`, Gate aus, HSTS an, Platzhalter-Container stoppen und Router-Freigabe 8085 schliessen; Gäste-Adresse `https://janaundclaudio.andreses.ch:8086`.
```

**E. Story 7.x (Fotos hochladen)**

- ALT: `**And** das 20-MB-Limit gilt durchgängig in Spring Multipart, nginx und DSM-Proxy; docs/betrieb.md nennt die Werte (AR-14, AR-33)`
- NEU: `**And** das 20-MB-Limit gilt in Spring Multipart und im Tomcat-Connector (kein Proxy davor); docs/betrieb.md nennt die Werte (AR-14, AR-33)`

**F. Story 8.5 (Go-live, bisher 8.4)**, ALT:

```
**Then** beschreibt sie Schritt für Schritt: Testdaten zurücksetzen, DB-Dump, Env umstellen (Kontextpfad, Gate), DSM-Regel auf `127.0.0.1:8086`, Platzhalter-Container stoppen, Prüfliste danach (FR-48, AR-32)
```

NEU:

```
**Then** beschreibt sie Schritt für Schritt: Testdaten zurücksetzen, DB-Dump, Env umstellen (Kontextpfad `/`, Gate aus, HSTS an), Platzhalter-Container stoppen, Router-Freigabe 8085 schliessen, Prüfliste danach unter `https://janaundclaudio.andreses.ch:8086` (FR-48, AR-32)
**And** HSTS ist erst nach dem Stoppen des Platzhalters aktiv; ein Test prüft, dass der HSTS-Header nur mit dem Go-live-Schalter gesendet wird (NFR-16)
```

Begründung: Ohne HTTP-Dienst auf dem Host ist HSTS ab dem Go-live möglich, damit ist NFR-16 wieder erfüllt.

**G. Folgeanpassungen beim Übernehmen (gleicher Inhalt, nur Konsistenz):** AR-14 (20-MB-Limit ohne DSM-Proxy und nginx), die NFR-16-Kopie in der Anforderungsliste, die Abdeckungszeile (NFR-1-Erneuerung in Epic 8) und die Epic-8-Kurzbeschreibung. In der Architektur entsprechend AD-6 (20-MB-Limit) und der Deferred-Punkt „Domainwechsel“ (Zertifikat per ACME statt DSM).

### 4.2 PRD

**`prd.md`, NFR-16**, ALT:

```
- **NFR-16** Die App erreicht mindestens das Sicherheitsniveau des Platzhalters (u. a. `X-Content-Type-Options`, `Referrer-Policy`, keine Server-Versionsangaben; Container ohne root und möglichst read-only) und ergänzt HSTS und eine Content-Security-Policy.
```

NEU:

```
- **NFR-16** Die App erreicht mindestens das Sicherheitsniveau des Platzhalters (u. a. `X-Content-Type-Options`, `Referrer-Policy`, keine Server-Versionsangaben; Container ohne root und möglichst read-only) und ergänzt eine Content-Security-Policy sowie ab dem Go-live HSTS (vorher nicht, weil der Platzhalter auf demselben Host per HTTP läuft).
```

Im Kopf wird `updated: 2026-12-13` gesetzt. NFR-1 bleibt unverändert, denn Story 8.4 erfüllt es.

**`addendum.md`**: An den Abschnitt „Offene Architekturfragen: Platzhalter und Go-live“ kommt angehängt:

```
**Beantwortet (2026-12-13, Sprint Change Proposal):** `/` liefert bis zum Go-live der unveränderte Platzhalter-Container (Port 8085). Die Vorschau läuft unter `/produktion` direkt in der App auf Port 8086 per HTTPS. TLS terminiert in der App, das Let's-Encrypt-Zertifikat holt die App selbst per ACME (HTTP-01 über Port 80). Beim Go-live wird der Platzhalter-Container gestoppt; Gäste-Adresse `https://janaundclaudio.andreses.ch:8086`. Offen bleiben Caching beim Umschalten und die 301-Umleitung beim Domainwechsel auf janaundclaudio.ch.
```

### 4.3 Architektur (`ARCHITECTURE-SPINE.md`)

**AD-15**, neuer Titel und neue Regel. Bisher hiess sie „TLS und HSTS im DSM-Reverse-Proxy, Pfad-Routing im Platzhalter-nginx“. NEU:

```
### AD-15 — TLS in der App mit ACME, kein Reverse-Proxy [ADOPTED, geändert 2026-12-13]

- **Binds:** NFR-1, NFR-16, F10 (FR-45, FR-48)
- **Prevents:** Zertifikate im Image oder Repo, abgelaufene Zertifikate durch Handarbeit, `http://`-Links und vom Client gefälschte `X-Forwarded-*`-Header.
- **Rule:**
  - TLS terminiert in der App: Spring-Boot-SSL-Bundle aus `fullchain.pem`/`privkey.pem` in `/data/tls/`, per Env schaltbar, Neuladen bei Dateiänderung ohne Neustart.
  - Let's Encrypt holt und erneuert die App selbst per ACME (Bibliothek acme4j, Story 8.4); Kontoschlüssel in `/data/tls/`. Bis dahin legt Peter das Zertifikat von Hand ab.
  - Challenge-Weg wird in Story 8.4 entschieden, weil Router-Port 80 heute auf einen bestehenden Apache zeigt: HTTP-01 über Port 80 direkt oder über den Apache auf einen ACME-Port der App, der nur `/.well-known/acme-challenge/**` beantwortet und sonst auf HTTPS umleitet, oder DNS-01.
  - Kein Reverse-Proxy und kein nginx vor der App; Profil `nas`: `forward-headers-strategy=none`.
  - Ports: App `8086` → intern `8080` (HTTPS, öffentlich), ACME-Port (HTTP, nur bei HTTP-01), Platzhalter `8085` unverändert bis Go-live, Management `8081` nur intern, MariaDB nie publiziert.
  - HSTS setzt die App ab Go-live per Env; vorher aus, weil der Platzhalter auf demselben Host per HTTP läuft.
  - Go-live ohne Code-Änderung: Kontextpfad `/` (AD-9), Vorschau-Gate aus (AD-8), HSTS an, Platzhalter-Container stoppen, Router-Freigabe 8085 schliessen. Gäste-Adresse `https://janaundclaudio.andreses.ch:8086`.
```

**AD-9**: Der Satz zu `server.forward-headers-strategy=framework` wird ergänzt um `(Profil nas: none, siehe AD-15)`.

**AD-19**

- Header: ALT `HSTS setzt der DSM-Proxy (AD-15); CSP und die übrigen Header … setzt die App bzw. der Platzhalter-nginx.` NEU `CSP, X-Content-Type-Options, Referrer-Policy und (ab Go-live) HSTS setzt die App (AD-15); der Platzhalter-nginx behält seine eigenen Header.`
- Caching: ALT `… DSM-Proxy und nginx cachen nicht.` NEU `… kein Proxy-Cache vor der App.`

**Technologie-Tabelle**: Neue Zeile `| acme4j | aktuelle 3.x (ACME-Client für Let's Encrypt, Story 8.4) |`

**Betriebsdiagramm**, ersetzt durch:

```mermaid
flowchart LR
  I["Internet"] -->|"HTTP :8085 (bis Go-live)"| N["Platzhalter-nginx<br/>read-only, non-root"]
  I -->|"HTTPS :8086"| A["App-Container :8086 -> :8080<br/>TLS aus /data/tls, eine Instanz,<br/>non-root, read-only"]
  I -.->|"ACME-Challenge (Weg offen, Story 8.4)"| A
  A -->|"ACME HTTP-01"| LE["Let's Encrypt"]
  A --> DB[("MariaDB 10.11<br/>Container, nicht publiziert")]
  A --> V[("Docker-Volume /data<br/>inkl. tls/")]
  A -->|"SMTP"| M["Infomaniak"]
  A -->|"HTTPS"| D["DeepL API"]
  B["Synology-Sicherung täglich"] -.-> DB
  B -.-> V
```

**Go-live-Tabelle**: Die Zeilen „DSM-Reverse-Proxy-Ziel“ und „Platzhalter-Container“ werden ersetzt durch:

```
| Platzhalter-Container / Router 8085 | läuft, liefert `/` | gestoppt, Freigabe zu |
| HSTS | aus | an |
| Gäste-Adresse | `https://…:8086/produktion` (mit Gate) | `https://…:8086` |
```

**Kopf**: Aus `scope` fällt „Platzhalter-Routing“ weg, und ein Hinweis „geändert 2026-12-13“ kommt dazu.

### 4.4 UX

Keine Änderung.

### 4.5 Tracking

- `sprint-status.yaml`: Unter `epic-8` kommt nach `8-3` neu `8-4-lets-encrypt-zertifikat-per-acme-in-der-app: backlog`; `8-4-go-live-per-umkonfiguration` wird zu `8-5-go-live-per-umkonfiguration`. `epic-1` bleibt `in-progress` bis zur optionalen Retrospektive bzw. wird danach `done`.
- `deferred-work.md`: Die zwei Einträge, die Story 8.4 abdeckt, erhalten den Vermerk „→ Story 8.4 (Sprint Change Proposal 2026-12-13)“.
- `docs/betrieb.md`: Verweis „Story 1.6“ → „Story 8.4“.

## 5. Übergabe

**Umfang: Moderate.** Neue Story im Backlog, dazu Dokumente nachführen. Es braucht keine Neuplanung.

| Wer | Aufgabe |
|---|---|
| Developer-Agent (jetzt) | Änderungen aus Abschnitt 4 in `epics.md`, `prd.md`, `addendum.md`, `ARCHITECTURE-SPINE.md`, `sprint-status.yaml` und `deferred-work.md` übernehmen, dann committen |
| Peter (PO) | Zertifikat bis Story 8.4 von Hand in `/data/tls/` legen; vor Story 8.4 den Challenge-Weg klären (Port 80 / Apache / DNS) |
| Developer-Agent (später) | Story 8.4 vor dem Go-live mit `bmad-build` umsetzen |

**Erfolgskriterien**

- Planungsdokumente und Code beschreiben denselben Aufbau. Es gibt keinen Verweis mehr auf DSM-Proxy oder nginx-`proxy_pass` als geltende Regel.
- Story 8.4 steht in `epics.md` und in `sprint-status.yaml` als `backlog`, der Go-live als Story 8.5.
- Nach Story 8.4 holt und erneuert die App das Zertifikat selbst, und damit ist NFR-1 erfüllt.
- HSTS ist ab dem Go-live aktiv und durch einen Test in Story 8.5 abgesichert. Damit ist NFR-16 erfüllt.
