---
title: "Input reconciliation – Platzhalterseite vs. PRD"
created: 2026-11-29
input: platzhalter/ (index.html, img/jana-claudio.jpg, Dockerfile, nginx.conf, compose.yaml, .dockerignore; .tar-Dateien ignoriert)
prd: prd.md, addendum.md, .memlog.md
---

# Input reconciliation – Platzhalterseite vs. PRD

## 1. Was die Platzhalterseite zeigt und kann

### Inhalt
| Element | Ausprägung |
|---|---|
| Titel / Meta | „Jana & Claudio – Wir heiraten“; description „… heiraten am 7. August 2027. Unsere Hochzeitswebsite entsteht gerade.“ |
| Open Graph | og:title, og:description („Samstag, 7. August 2027“), og:image `img/jana-claudio.jpg` (relativer Pfad) |
| Eyebrow | „Wir heiraten“ |
| Namen (h1) | „Jana & Claudio“ |
| Datum | „Samstag, 7. August 2027“ (`<time datetime="2027-08-07">`) |
| Ort | **wird nicht angezeigt** (weder Trinkhalle Matten noch Interlaken) |
| Countdown | Tage/Stunden/Minuten/Sekunden bis 07.08.2027 00:00 (+02:00, CH-Sommerzeit); am Tag selbst „Heute ist unser grosser Tag!“, danach „Wir haben Ja gesagt.“ |
| Hinweis | „Unsere Hochzeitswebsite entsteht gerade – schaut bald wieder vorbei.“ |
| Login / Navigation | keine |
| Favicon | Inline-SVG-Herz in Gold |

### Sprachen
- Nur Deutsch, `lang="de-CH"`, Schweizer Orthografie (ss statt ß: „grosser“, „barfuss“). Kein Sprachumschalter.

### Tonalität und Stimmung
- Perspektive „wir“ (das Brautpaar spricht), Anrede der Gäste in der informellen Mehrzahl („schaut … vorbei“ = ihr).
- Warm, persönlich, leicht romantisch, knapp; keine Organisationssprache.
- Gestaltung: Elfenbein/Papier (`#f6f1ea`, `#fbf8f3`), Tinte `#2b2622`, Gold `#a8875a`; Schriften Cormorant Garamond (Serif), Great Vibes (Script für die Namen), Jost (Sans für Labels); Ornament-Linie mit Herz; sanfte Einblend-Animationen, `prefers-reduced-motion` respektiert.
- Layout: Handy hochkant Foto oben (58svh) mit weichem Übergang ins Papier, Text darunter; ab 900 px zweispaltig (Foto links, Text rechts); Handy quer kompakt.

### Bild
- `img/jana-claudio.jpg`, 1920×1280, ca. 343 KB, alt „Jana und Claudio tanzen barfuss am Strand“, `fetchpriority="high"`, Bildausschnitt `object-position: 47% 55%`.

### Externe Abhängigkeiten
- Google Fonts (fonts.googleapis.com / fonts.gstatic.com) werden zur Laufzeit vom Browser geladen → IP-Adressen der Besucher gehen an Google.

### Server / Security-Header / Caching
- nginx `server_tokens off`, `charset utf-8`, gzip für CSS/JS/SVG.
- Header: `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin` (für `/index.html` explizit wiederholt wegen nginx-Vererbungsregel von `add_header`).
- **Nicht gesetzt:** Content-Security-Policy, Strict-Transport-Security, X-Frame-Options/frame-ancestors, Permissions-Policy.
- Caching: `/index.html` `Cache-Control: no-cache`; `/img/` `expires 7d`.
- Catch-all: `try_files $uri /index.html` → jeder unbekannte Pfad liefert die Platzhalterseite mit Status 200 (Soft-404).
- Kein TLS im Container (lauscht HTTP 8080); TLS-Terminierung muss vorgelagert passieren (nicht im Input sichtbar).

### Container-Setup
- Image `nginxinc/nginx-unprivileged:1.27-alpine-slim`, läuft ohne root.
- compose: Image `wedding-platzhalter:latest`, Container `wedding-platzhalter`, Port **8085→8080**, `read_only: true`, `tmpfs: /tmp`, `restart: unless-stopped`.
- Inhalte fest ins Image kopiert (kein Volume).

## 2. Abgleich mit dem PRD

### 2.1 Fakten – konsistent
- Brautpaar „Jana & Claudio“ und Datum **Samstag, 7. August 2027** stimmen mit PRD-Vision überein (07.08.2027 ist ein Samstag).
- Addendum hält Image-Basis, Port 8085→8080 und read-only-Container fest.
- UJ-3 und FR-45..FR-48 beschreiben die Phasen Platzhalter → Vorschau → Go-live.

### 2.2 Widersprüche / Spannungen
| # | Thema | Platzhalter | PRD | Bewertung |
|---|---|---|---|---|
| W1 | Ort | nicht angezeigt | FR-1: Homepage zeigt Brautpaar, Datum, **Ort**; Vision nennt Trinkhalle Matten / Schloss Hünegg / Toskana | Kein harter Widerspruch, aber offen: War das Weglassen des Ortes auf der öffentlichen Seite eine bewusste Datenschutz-Entscheidung? Klären, welcher Ort öffentlich sein soll (z. B. nur „Interlaken“ vs. Trinkhalle Matten; Schloss Hünegg/Toskana gehören rollengeschützt in die Anlass-Bereiche, vgl. FR-12/FR-13). |
| W2 | Sprachen | nur DE (de-CH) | FR-3/NFR-7: gesamte Oberfläche in DE/FR/IT/RM/EN | FR-45 verlangt die „bestehende“ Platzhalterseite → implizite Ausnahme. Sollte explizit stehen, damit niemand den Platzhalter übersetzen muss bzw. nicht als FR-3-Verstoss gewertet wird. |
| W3 | Bedeutung „Go-live ohne Code-Änderung“ | Platzhalter ist ein **separater** nginx-Container | FR-48: „Die App wird umkonfiguriert … `/` zeigt direkt die Homepage der App“ | Wenn `/` heute vom nginx-Container bedient wird, ist der Go-live eine Änderung am Routing (Reverse Proxy/Container), nicht an der App-Konfiguration. FR-45/FR-48 setzen stillschweigend voraus, dass die App `/` selbst ausliefert. → Architekturfrage (siehe 4.). |
| W4 | Catch-all | jeder Pfad → Platzhalter (200) | FR-46: App läuft „in einem eigenen Bereich“ | Der Pfad/Host dieses Bereichs ist nirgends festgelegt. Mit dem nginx-Catch-all kann die App nicht unter einem Unterpfad derselben Domain erreichbar sein, ohne dass davor geroutet wird. |

### 2.3 Lücken im PRD/Addendum (für korrekte Auslieferung bis/nach Go-live)
| # | Lücke | Vorschlag |
|---|---|---|
| L1 | Wer liefert den Platzhalter bis zum Go-live aus (nginx-Container weiter, oder App liefert die statischen Dateien selbst)? | Als offene Architekturfrage ins Addendum; FR-45 neutral formulieren („Besucher von `/` sehen die bestehende Platzhalterseite unverändert“). |
| L2 | Wo liegt der „eigene Bereich“ der Vorschau (Unterpfad wie `/vorschau`, Subdomain, anderer Port)? | Im Addendum als Architekturentscheid offen markieren; im PRD nur verlangen, dass Vorschau-URLs nach Go-live entweder weiterleiten oder sauber 404 liefern. |
| L3 | Verhalten nach Go-live für alte/fremde Pfade: Platzhalter hat Soft-404-Catch-all; App? | NFR/FR ergänzen: unbekannte Pfade → echte 404-Seite in Gastsprache mit Link „Zur Homepage“. |
| L4 | Security-Header sind nicht als Anforderung festgehalten; App könnte schwächer sein als der Platzhalter. | NFR ergänzen: mindestens die Header des Platzhalters (nosniff, Referrer-Policy, kein Server-Token) plus HSTS, CSP, frame-ancestors/X-Frame-Options. |
| L5 | Container-Härtung (unprivileged, read-only Root-FS, tmpfs, restart-Policy) nur für den Platzhalter dokumentiert. | NFR-10 erweitern: App-Image läuft ohne root, möglichst read-only mit beschreibbaren Verzeichnissen nur für Uploads/Temp; Restart-Policy wie Platzhalter. Hinweis: Foto-Uploads (FR-42) brauchen persistenten Speicher → Volume-Frage für Architektur. |
| L6 | TLS-Terminierung (NFR-1) – Platzhalter spricht nur HTTP; wer terminiert TLS (Synology-Reverse-Proxy?) ist nicht dokumentiert. | Im Addendum festhalten, welcher Reverse Proxy vor 8085 steht und wo Let's Encrypt läuft. |
| L7 | Caching-Strategie: Platzhalter hat `no-cache` für HTML und 7 Tage für Bilder; beim Go-live könnten Browser/Proxies noch alte Inhalte halten. | Architektur: HTML weiter `no-cache`, statische Assets mit Versions-Hash und langem Cache; Go-live-Checkliste prüft, dass `/` sofort die App liefert. |
| L8 | Domainwechsel janaundclaudio.andreses.ch → janaundclaudio.ch: Verhalten der alten Domain nicht geregelt (Platzhalter hat `server_name _`). | Addendum: alte Domain leitet nach Wechsel dauerhaft (301) auf die neue um; Magic Links nur mit der aktuellen Domain erzeugen. |
| L9 | Externe Schriften (Google Fonts) – Datenschutz nicht geregelt (NFR-5 deckt nur Übersetzungs-API ab). | NFR: keine Laufzeit-Abhängigkeit zu Drittanbietern für Schriften/Skripte; Fonts selbst hosten (auch CSP-freundlicher). |

## 3. Qualitative Elemente für die öffentliche Homepage (FR-1)

Der Platzhalter ist bereits ein vom Brautpaar akzeptierter erster Auftritt. Kandidaten zur Übernahme (Entscheid in UX-Phase, vgl. NFR-8):

1. **Tonalität:** Wir-Perspektive des Brautpaars, warm und knapp. Offen: **Anrede** der Gäste in der App („ihr/du“ informell wie im Platzhalter oder „Sie“) – PRD legt das nicht fest; relevant für alle fünf Sprachen und alle E-Mails. Vorschlag: im PRD/UX als Regel festhalten.
2. **Schweizer Orthografie** (ss statt ß) für DE-Texte – als Textkonvention festhalten.
3. **Bild** `jana-claudio.jpg` als Hero der Homepage (Kontinuität vom Platzhalter zur App). Bildrechte/Einverständnis liegt beim Brautpaar; Grösse für NFR-12 in mehreren Auflösungen bereitstellen.
4. **Countdown** inkl. Zuständen „Heute ist unser grosser Tag!“ / „Wir haben Ja gesagt.“ – nicht im PRD. Vorschlag: als optionales FR-1-Element aufnehmen; die App läuft bis ca. Februar 2028, also braucht die Homepage auch einen Zustand **nach** dem Fest.
5. **Gestaltungs-Tokens** (Elfenbein/Gold, Cormorant Garamond / Great Vibes / Jost, Herz-Ornament) als Ausgangspalette für DESIGN.md; die Prototypen (wedding1, Everly, wedding3) sind weitere Quellen – Abgleich in der UX-Phase.
6. **Link-Vorschau (Open Graph):** Platzhalter setzt og:title/description/image – für WhatsApp-/Mail-Vorschauen wertvoll. PRD erwähnt das nicht. Vorschlag: FR-1 ergänzen (OG-Tags in Besuchersprache, og:image mit **absoluter** URL; der relative Pfad im Platzhalter funktioniert bei vielen Crawlern nicht).
7. **Barrierearmut:** alt-Text, `<time>`-Element, `aria-label` am Countdown, `prefers-reduced-motion` – als Mindeststandard für die App übernehmen (PRD hat keine Accessibility-NFR).
8. **Hinweis „entsteht gerade“** entfällt nach Go-live; stattdessen Login-Einstieg (FR-2) und Sprachumschalter (FR-3).

## 4. Offene Fragen für die Architektur (keine Lösung)

- **A1:** Bedient bis zum Go-live weiterhin der nginx-Container `wedding-platzhalter` den Pfad `/`, oder übernimmt die App die Auslieferung der Platzhalter-Dateien selbst (dann wäre FR-48 „Umkonfiguration der App“ wörtlich erfüllbar)?
- **A2:** Wie erreicht man den Vorschau-Bereich (Unterpfad, Subdomain, separater Port) und wer routet dorthin – Reverse Proxy vor beiden Containern oder die App selbst?
- **A3:** Was passiert beim Go-live mit dem Platzhalter-Container (stoppen, entfernen, als Fallback/Wartungsseite behalten)? Soll er z. B. bei App-Ausfall (S5) als Fallback-Seite dienen?
- **A4:** Welcher Komponente gehört Port 8085 nach dem Go-live; auf welchem Port läuft die App; wo wird TLS terminiert?
- **A5:** Ist der Go-live-Schalter (FR-48) eine reine Konfiguration (Env-Variable/Profil) der App, eine Änderung am Reverse Proxy oder beides – und wie wird er getestet, ohne echte Gäste zu exponieren?
- **A6:** Wie werden Header (Security, Caching) zwischen Proxy, nginx und App aufgeteilt, damit sie nicht doppelt oder widersprüchlich gesetzt werden?

## 5. Ergebnis
- Keine harten Fakten-Widersprüche (Namen, Datum korrekt).
- Hauptlücken: unklare Zuständigkeit für `/` zwischen nginx-Platzhalter und App (FR-45/FR-48), fehlende Security-Header-/Container-Härtungs-NFRs, ungeklärte öffentliche Ortsangabe (FR-1), fehlende Festlegung von Anrede/Tonalität, kein Post-Event-Zustand der Homepage.
- PRD und Addendum wurden nicht verändert.
