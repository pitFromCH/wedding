---
title: "Polish-Review Addendum – Änderungsprotokoll"
created: 2026-11-29
---

# Polish-Review addendum.md (2026-11-29)

Review mit `bmad-review` (Linsen: structure, dann prose). Strukturmodell: Strategic/Context (Pyramide). Inhalt, Entscheide und Fakten unverändert; alle Findings direkt angewendet.

| # | Pass | Stelle | Änderung |
|---|------|--------|----------|
| 1 | structure | Übersetzungs-API | MOVE: Vorgabe Peter (nur Gratis-Konten) direkt unter den RM-Entscheid vorgezogen – aktuelle Vorgaben vor Hintergrund. |
| 2 | structure | Übersetzungs-API | MERGE: doppelter Hinweis «Limits bei der Anbieterwahl prüfen» (Entscheid + Vorgabe) auf eine Stelle reduziert. |
| 3 | structure | Übersetzungs-API | MOVE: Datenschutz-Punkt aus der RM-Recherche in die geltenden Vorgaben verschoben (gilt sprachunabhängig). |
| 4 | structure | Übersetzungs-API | CONDENSE: RM-Recherche (4 Aufzählungspunkte) zu einem Absatz «Hintergrund – ursprüngliche RM-Recherche» verdichtet; alle Aussagen erhalten. |
| 5 | structure | Übersetzungs-API | MOVE: RM-Beispiel aus der Fallback-Zeile («RM ohne API → manuelle Eingabe») in den Hintergrund verschoben; Fallback-Zeile lautet nun «z. B. manuelle Eingabe». |
| 6 | structure | Mengengerüst | MOVE: Abschnitt vom Ende nach «Technische Vorgaben» – Grundlage für Dimensionierung, wird im Übersetzungsabschnitt referenziert. |
| 7 | structure | Offene Architekturfragen | CONDENSE/Format: Fliesstext-Satz mit sechs Fragen in Aufzählung umgewandelt; 404-Hinweis separat. |
| 8 | prose | Übersetzungs-API | Terminologie vereinheitlicht: «Rätoromanisch (RM)» eingeführt, danach «RM» statt wechselnd «Romanisch»/«Rätoromanisch» (Rumantsch Grischun als Eigenname belassen). |
| 9 | prose | Technische Vorgaben / E-Mail | «nur via Env/Secret» → «nur via Umgebungsvariable/Docker-Secret» (konsistent mit Datenbank-Zeile). |
| 10 | prose | Technische Vorgaben / Frontend | «Spring Boot Thymeleaf» → «Spring Boot mit Thymeleaf». |
| 11 | prose | Überschrift | «Offene Architekturfragen Platzhalter / Go-live» → «Offene Architekturfragen: Platzhalter und Go-live». |
| 12 | prose | Übersetzungs-API | «~60–80» → «ca. 60–80» (konsistent mit Mengengerüst). |

Bewusst belassen (PRESERVE): Einleitungssatz, Abschnitt «An UX / Stories weitergereicht» inkl. offener Frage zum ADMINISTRATOR (Schreibweise als Rollenbezeichnung aus dem PRD), Frontmatter.

Für Peter zu entscheiden: In der Liste der offenen Architekturfragen fehlt die Zuordnung zu A1–A6 aus `reconcile-platzhalter.md` – bei Bedarf Nummern ergänzen.
