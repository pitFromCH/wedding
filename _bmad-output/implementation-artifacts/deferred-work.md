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
- source_spec: `_bmad-output/implementation-artifacts/spec-1-1-projektgeruest-build-testkette.md`
  summary: Docker-Secrets tatsächlich einlesen (`spring.config.import: optional:configtree:/run/secrets/` im Profil `nas`) und mit dem Compose-Setup abstimmen.
  evidence: `.env.example` und `application-nas.yaml` nennen Docker-Secrets, aber nichts liest `/run/secrets`; Mounts entstehen erst mit Story 1.2.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-1-projektgeruest-build-testkette.md`
  summary: Test, dass das Profil `nas` ohne `APP_CONTEXT_PATH` unter `/produktion` läuft (Profil-Defaults absichern).
  evidence: Kein Test mit `@ActiveProfiles("nas")`; fällt der Default weg, bleibt `verify` grün und die App läuft auf der NAS unter `/`. Passt zu Story 1.5 (Kontextpfad).
- source_spec: `_bmad-output/implementation-artifacts/spec-1-3-layouts-sprachen-fehlerseiten.md`
  summary: Countdown-Skript `static/js/countdown.js` mit einem JS- oder Browser-Test absichern (Ticken, Nullauffüllung, Wechsel Heute/Danach, reduced motion).
  evidence: Review 2026-12-12 — kein JS-Testsetup im Projekt; vertauschte Texte oder falsche Stundenberechnung blieben grün. Spätestens mit Story 4.1 lösen.
