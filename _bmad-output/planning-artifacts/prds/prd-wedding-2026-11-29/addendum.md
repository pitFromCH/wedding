---
title: "Addendum – PRD Hochzeits-App Jana & Claudio"
created: 2026-11-29
updated: 2026-12-06
---

# Addendum zum PRD

Inhalte für Architektur und Umsetzung, die nicht ins PRD gehören.

## Technische Vorgaben (aus Anforderungen.md)

- Backend: Spring Boot (aktueller Stack), Mehrschicht-Architektur
- Frontend: Spring Boot mit Thymeleaf, Bootstrap (vorerst Template der Prototypen unter `\bootstrap\*`)
- API: REST, dokumentiert mit Swagger/OpenAPI
- Datenbank: MariaDB ab 10.11 (heute Host 192.168.1.10 mit 10.3 – zu alt; Betrieb ab Umzug Ende Dezember 2026 auf der DS925+; DB/User `wedding`), später Wechsel auf PostgreSQL – beide müssen unterstützt werden. Passwort nur zur Laufzeit via Umgebungsvariable/Docker-Secret.
- E-Mail: Versand über Infomaniak (SMTP, bezahltes Abo: 500 E-Mails/Tag, max. 100 Empfänger pro Mail; Entscheid 2026-12-06, ersetzt gmx.ch); Zugangsdaten nur via Umgebungsvariable/Docker-Secret.
- Domain: janaundclaudio.andreses.ch, später janaundclaudio.ch; nur TLS; Let's-Encrypt-Zertifikat mit automatischer Erneuerung.
- Paketierung: Docker-Image; nach jedem Release neues Image bauen und exportieren.
- Bestehender Platzhalter: nginx-unprivileged (alpine-slim), Port 8085→8080, read-only Container (`platzhalter/`).

## Mengengerüst

- Apéro ca. 120 Personen, Hochzeit ca. 80, Ferien ca. 35 – bei einem Konto pro Haushalt grob 60–80 Konten.
- Ein Administrator.

## Übersetzungs-API (FR-33, FR-36)

**Entscheid 2026-11-29:** Rätoromanisch (RM) ist gestrichen; übersetzt wird nur DE → FR, IT, EN. Damit kommen gängige Anbieter mit Gratis-Kontingent in Frage (z. B. DeepL API Free).

- **Vorgabe Peter (2026-11-29):** KI-/Übersetzungsdienste nur mit kostenlosen Konten, keine kostenpflichtigen Abos. Free-Tier-Limits (Zeichen/Monat) bei der Anbieterwahl prüfen; bei ca. 60–80 Geschenken und wenigen Rundmails ist das Volumen klein.
- **Datenschutz:** Rundmail-Texte gehen an einen externen Dienst; keine Personendaten in den Text aufnehmen bzw. Anbieter mit Schweizer/EU-Hosting bevorzugen.
- Anbieterwahl und Fallback (z. B. manuelle Eingabe) entscheidet die Architektur.

**Hintergrund – ursprüngliche RM-Recherche** (nur relevant, falls RM wieder aufgenommen wird): RM ist bei grossen Anbietern nicht gesichert – bei DeepL und Google Cloud Translation war RM-Unterstützung nicht bestätigt (vor einem Entscheid aktuelle Sprachliste prüfen). Supertext und Textshuttle (Schweiz) bieten maschinelle Übersetzung nach Rumantsch Grischun an. Laut Forschung (WMT 2025) ist Übersetzung *nach* RM noch deutlich schwieriger als *aus* RM → Korrekturmöglichkeit für den Admin wichtig; ohne API bliebe nur manuelle Eingabe.

## Referenz-Prototyp

Massgeblich ist **Version 1** der Prototypen (in `bootstrap/prototypen.zip`) – als Ausgangspunkt für Anlass-Inhalte, Icon-Set (FR-38), Darstellung der Wunschliste und Bootstrap-Template. Details klärt die UX-Phase. Foto, Farben und Schriften des Platzhalters dienen zusätzlich als Stimmungsreferenz.

## Offene Architekturfragen: Platzhalter und Go-live

Aus dem Abgleich `reconcile-platzhalter.md` (A1–A6):

- Wer liefert `/` vor und nach dem Go-live aus (nginx-Platzhalter-Container oder App)?
- Unter welchem Pfad/Host läuft die Vorschau?
- Wo wird TLS terminiert?
- Was passiert nach dem Go-live mit dem Platzhalter-Container?
- Caching beim Umschalten
- 301-Umleitung beim Domainwechsel auf janaundclaudio.ch

**Beantwortet (2026-12-13, Sprint Change Proposal):** `/` liefert bis zum Go-live der unveränderte Platzhalter-Container (Port 8085). Die Vorschau läuft unter `/produktion` direkt in der App auf Port 8086 per HTTPS. TLS terminiert in der App, das Let's-Encrypt-Zertifikat holt die App selbst per ACME (Story 8.4; Challenge-Weg dort entschieden, bis dahin Zertifikat von Hand). Beim Go-live wird der Platzhalter-Container gestoppt; Gäste-Adresse `https://janaundclaudio.andreses.ch:8086`. Offen bleiben Caching beim Umschalten und die 301-Umleitung beim Domainwechsel auf janaundclaudio.ch.

Hinweis: Der Platzhalter leitet heute jeden unbekannten Pfad auf `index.html` um – für die App ist eine echte 404-Seite vorzusehen.

## An UX / Stories weitergereicht

- Fotogalerie mit „Wow-Effekt“ (Anforderung „coole Galerie“) – Gestaltung in UX
- Anlass-Seiten bewusst knapp halten („wenige Zusatzinformationen“)
- Sieht der ADMINISTRATOR auch den Rückmeldedialog?
- Öffentliche Homepage: Countdown, Open-Graph-Vorschau (og:image), Zustand nach dem Fest
- Mindeststandard Barrierefreiheit (Kontrast, Schriftgrösse)
