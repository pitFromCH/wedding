- source_spec: `D:\Projects\wedding\_bmad-output\implementation-artifacts\spec-wedding-prototypes.md`
  summary: Korrekte Absicherung des Gäste-Logins (serverseitige Prüfung der Codes, Inhalte nur für berechtigte Gäste ausliefern).
  evidence: Peter hat am 2026-11-07 entschieden, dass der Prototyp nur die Website ist und die Absicherung anschliessend folgt.
- source_spec: `D:\Projects\wedding\_bmad-output\implementation-artifacts\spec-wedding-prototypes.md`
  summary: Testcodes `TEST-*` vor dem echten Einsatz entfernen bzw. nur im Debug-Modus erzeugen und echte Codes schwer erratbar machen.
  evidence: `bootstrap/shared/content.js` erzeugt 15 Testcodes immer; `TEST-AHFW` öffnet alle Bereiche; Codes wie `NONNA`/`TOSCANA` sind leicht zu erraten.
- source_spec: `D:\Projects\wedding\_bmad-output\implementation-artifacts\spec-wedding-prototypes.md`
  summary: wedding1 um Anreise-, Trauzeugen- und Timeline-Abschnitt ergänzen, damit beide Prototypen inhaltlich gleichwertig sind.
  evidence: Das Original-Template wedding1 hatte diese Abschnitte nie; Everly zeigt sie, wedding1-Gäste erhalten keine Anreiseinfos.
- source_spec: `D:\Projects\wedding\_bmad-output\implementation-artifacts\spec-wedding-prototypes.md`
  summary: Login-Logik in `access.js` (URL-Bereinigung, Löschen ungültiger gespeicherter Codes) testbar machen und in `test.html` abdecken.
  evidence: `init` läuft in `test.html` nie; abgedeckt nur durch ein Playwright-Skript ausserhalb des Repos; braucht neue Helper-Funktionen.
- source_spec: `D:\Projects\wedding\_bmad-output\implementation-artifacts\spec-wedding-prototypes.md`
  summary: Automatischen Testlauf (z. B. headless Browser liest `test.html`-Ergebnis) mit Exit-Code einrichten.
  evidence: `test.html` zeigt Ergebnisse nur im Browser; ohne manuelles Öffnen fallen Regressionen nicht auf.
