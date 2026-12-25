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
- source_spec: `_bmad-output/implementation-artifacts/spec-1-3-layouts-sprachen-fehlerseiten.md`
  summary: Countdown-Skript `static/js/countdown.js` mit einem JS- oder Browser-Test absichern (Ticken, Nullauffüllung, Wechsel Heute/Danach, reduced motion).
  evidence: Review 2026-12-12 — kein JS-Testsetup im Projekt; vertauschte Texte oder falsche Stundenberechnung blieben grün. Spätestens mit Story 4.1 lösen.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-5-vorschau-gate-kontextpfad-security-header.md`
  summary: → Story 8.4 (Sprint Change Proposal 2026-12-13; Challenge-Weg dort entscheiden, Router-Port 80 zeigt heute auf einen Apache) — Let's-Encrypt-Zertifikat per ACME in der App holen und erneuern, in die PEM-Dateien unter /data/tls/ schreiben (Challenge-Weg offen: Port 80, Port 443 oder DNS-01; Alternative DSM-Zertifikat kopieren).
  evidence: Peter will TLS direkt in Spring Boot ohne DSM-Proxy und ohne nginx (2026-12-13); ACME ist ein eigenes Stück und wurde aus 1.5 ausgelagert, 1.5 liest nur PEM-Dateien.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-5-vorschau-gate-kontextpfad-security-header.md`
  summary: Auf der NAS prüfen, ob `getRemoteAddr()` im App-Container die echte Client-IP zeigt (Docker-NAT/userland-proxy); sonst teilen sich alle Gäste einen Sperrzähler des Vorschau-Gates.
  evidence: Review 2026-12-13 (maybe-false, wäre medium): lokal nicht prüfbar; mit NAT sperren 5 Fehlversuche eines Angreifers alle. Prüfen per einmaligem Debug-Log oder Test auf der NAS; Abhilfe Host-Netz oder userland-proxy aus.
- source_spec: `_bmad-output/implementation-artifacts/spec-1-5-vorschau-gate-kontextpfad-security-header.md`
  summary: TLS-Neuladen testen (PEM-Paar im Ordner tauschen, neues Zertifikat im Handshake) und vor Ablauf des Zertifikats warnen (Log/Health unter z. B. 14 Tagen) → Story 8.4 (Sprint Change Proposal 2026-12-13).
  evidence: Review 2026-12-13: `reload-on-update` nur als Property geprüft; bis Story 8.4 wird alle 90 Tage von Hand ersetzt, ein vergessener Wechsel fällt erst den Gästen auf.
- source_spec: `_bmad-output/implementation-artifacts/spec-2-1-gaeste-liste-und-gast-erfassen-bearbeiten.md`
  summary: Bestehende ITs (MariaDbIT, PostgresIT, RollenmatrixIT, LoginIT, SeitenIT, HeaderIT, Gate-/Kontextpfad-ITs u. a.) auf die gemeinsame Test-Basis `testbasis/MariaDbKontext` bzw. `PostgresKontext` umstellen statt eigener `Datenbank`-Kopien.
  evidence: Story 2.1 führt die Test-Basis nur für neue ITs ein (Spec: „bestehende ITs nicht auf die neue Test-Basis umbauen“); jede Kopie startet einen eigenen Container und Spring-Kontext.
- source_spec: `_bmad-output/implementation-artifacts/spec-2-1-gaeste-liste-und-gast-erfassen-bearbeiten.md`
  summary: Migrationstest-Muster einführen (Flyway bis Version N, Daten einfügen, weiter migrieren), damit Spalten-Defaults wie in V3 (`konto.sprache`, `konto.version`) auf bestehenden Daten geprüft werden.
  evidence: MariaDbIT/PostgresIT starten mit leerem Schema; das Admin-Konto wird erst nach V3 mit expliziter Sprache angelegt, der Default selbst ist ungetestet. Spätestens vor der ersten Migration auf echten Daten (Go-live, Story 8.5).

- source_spec: `_bmad-output/implementation-artifacts/spec-2-2-gast-loeschen-sowie-konto-sperren-und-reaktivieren.md`
  summary: Migrationstest mit Bestandsdaten für V4 (`gesperrt`, `fehlversuche`): bis V3 migrieren, Konto einfügen, auf V4 migrieren, Defaults prüfen.
  evidence: MariaDbIT/PostgresIT laufen gegen eine leere `konto`-Tabelle; das Admin-Konto wird erst nach Flyway per JPA angelegt, die DEFAULT-Klauseln greifen nie. Gleiches Muster wie der zurückgestellte V3-Fund aus Story 2.1.

- source_spec: `_bmad-output/implementation-artifacts/spec-3-1-versand-outbox-und-persoenlicher-link.md`
  summary: Offene Magic Links bleiben nach dem Sperren eines Kontos gültig (`MagicLink.verwendbar` kennt die Sperre nicht); Story 3.2 muss beim Einlösen gesperrte Konten ablehnen (oder `sperren` macht Links ungültig).
  evidence: `KontoVerwaltung.sperren` ruft `machUngueltig` nicht auf; ohne Prüfung beim Einlösen könnte ein gesperrter Gast mit einem vorher versendeten Link ein Passwort setzen.

- source_spec: `_bmad-output/implementation-artifacts/spec-3-2-passwort-ueber-den-magic-link-setzen.md`
  summary: Story 3.5 (Passwort vergessen): `LinkEinloesung.einloesen` überschreibt ein vorhandenes Passwort ohne Prüfung und beendet die übrigen Sessions des Kontos nicht; beim Zurücksetzen per Link müssen andere Sessions enden (SessionRegistry) und `MagicLinks.erzeuge` muss Konten mit Passwort dann zulassen.
  evidence: In 3.2 unerreichbar, weil `MagicLinks.erzeuge` Konten mit Passwort ablehnt (Patch aus 3.1); mit 3.5 werden genau solche Links gewollt, und eine alte Session mit dem alten Passwort bliebe sonst aktiv.

- source_spec: `_bmad-output/implementation-artifacts/spec-3-3-gaeste-seite-mit-bereichen-nach-rolle.md`
  summary: Verhalten der Gäste-Navigation im Browser automatisch testen (Menü schliesst nach dem Tippen, mit Escape und beim Tippen daneben; Sprungziel nicht verdeckt), zusammen mit dem Browser-Testsetup für `countdown.js` in Story 4.1.
  evidence: Review 2026-12-23 — kein JS-/Browser-Testsetup im Projekt; eine verdrehte Bedingung in `gast-navigation.js` oder das Entfernen von `scroll-padding-top` bricht keinen Test. In 3.3 nur von Hand geprüft.

- source_spec: `_bmad-output/implementation-artifacts/spec-3-3-gaeste-seite-mit-bereichen-nach-rolle.md`
  summary: Gäste-Navigation für weitere Punkte vorbereiten: „Brautpaar“ (Story 4.2) und „Rückmeldung“ (Story 5.2) brauchen einen höheren Umbruchpunkt (UX nennt 1200 px) oder engere Abstände.
  evidence: Browser-Messung bei der Umsetzung: bei 992 px sind auf Französisch neben der Marke nur rund 25 px frei; Links haben `white-space: nowrap`, weitere Punkte laufen über.
  status: erledigt mit den Stories 4.2 (Umbruchpunkt 1200 px) und 5.2 („Rückmeldung“, 2026-12-25).
- source_spec: `_bmad-output/implementation-artifacts/spec-3-4-login-sperre-nach-fehlversuchen.md`
  summary: Notfallablauf in `docs/betrieb.md` für ein blockiertes Admin-Konto beschreiben (SQL, das `fehlversuche` und `wartezeit_bis` zurücksetzt), spätestens mit Story 8.5.
  evidence: Wer die Admin-Adresse kennt, kann mit einem falschen Login alle 5 Minuten die Wartezeit immer wieder neu starten; der Admin kommt dann nicht hinein, und eine IP-Sperre ist ausgeschlossen.
- source_spec: `_bmad-output/implementation-artifacts/spec-3-6-einladungen-in-etappen-versenden.md`
  summary: Verhalten von `versand-fortschritt.js` automatisch testen (Nachladen, Countdown, Ende, Neuladen bei abgelaufener Session, Fehler beim Anzeigen nicht verschlucken), zusammen mit dem Browser-Testsetup in Story 4.1.
  evidence: Review 2026-12-23 — kein JS-/Browser-Testsetup im Projekt; eine verdrehte Bedingung im Skript bricht keinen Test. In 3.6 nur von Hand im Browser geprüft. Seit 3.7 auch die Fehlerliste: neue Einträge mit richtigen Links, unveränderte Einträge bleiben stehen, Fokus bleibt erhalten.

- source_spec: `_bmad-output/implementation-artifacts/spec-4-1-oeffentliche-homepage-mit-countdown.md`
  summary: Countdown bei `prefers-reduced-motion` auf die Minutengrenze ausrichten; er zeigt sonst bis 59 s lang die alte Minute und wechselt entsprechend später auf „Heute“ und „Danach“.
  evidence: `static/js/countdown.js` (Story 1.3) startet `setInterval` mit 60 s ab dem Ladezeitpunkt; `StartseiteBrowserIT.beiReduzierterBewegungNurMinuetlichUndOhneSekunden` hält das heutige Verhalten fest und ist mit anzupassen.

- source_spec: `_bmad-output/implementation-artifacts/spec-4-1-oeffentliche-homepage-mit-countdown.md`
  summary: Vor dem Go-live entscheiden, ob Suchmaschinen die öffentliche Startseite aufnehmen dürfen (`robots`-Angabe im Gäste-Layout), und das testen.
  evidence: Nur `vorschau.html` hat `noindex`; der Prototyp V1 hatte `noindex, nofollow` mit der Empfehlung, es in Produktion beizubehalten. Die Startseite zeigt Namen, Datum und Foto.

- source_spec: `_bmad-output/implementation-artifacts/spec-4-2-begruessung-und-kurzvorstellung.md`
  summary: Porträts und Texte der Kurzvorstellung vor dem Go-live durch die endgültigen von Jana und Claudio ersetzen (`portraet-jana.jpg`, `portraet-claudio.jpg`, `brautpaar.*` in vier Sprachen).
  evidence: Story 4.2 verwendet auf Entscheid von Peter (2026-12-24) die älteren Porträts und die erfundenen Texte aus Prototyp V1 als Platzhalter.

- source_spec: `_bmad-output/implementation-artifacts/spec-4-2-begruessung-und-kurzvorstellung.md`
  summary: Vor Story 5.2 den Platz in der Navigation neu messen; „Rückmeldung“ passt bei 1200 px voraussichtlich nur mit engeren Abständen oder höherem Umbruchpunkt.
  evidence: Messung bei der Umsetzung von 4.2: Beim Admin auf Französisch sind bei 1200 px noch rund 107 px frei. `StartseiteBrowserIT.navigationIstAb1200PixelEinzeiligInAllenSprachen` prüft nur die heutigen Punkte.
  status: erledigt mit Story 5.2 (2026-12-25) — mit kurzen Namen („Réponse“, „Risposta“, „RSVP“) passt der neue Punkt bei 1200 px in allen vier Sprachen auf eine Zeile, auch beim Admin; Abstände und Umbruchpunkt unverändert, der Test prüft ihn mit.

- source_spec: `_bmad-output/implementation-artifacts/spec-4-3-info-karten-apero-hochzeit-ferien.md`
  summary: Vor dem ersten echten Einladungsversand Zeiten, Programm, Kleidung und Shuttle (Apéro, Hochzeit) sowie Zeitraum, Unterkunft und Anreise der Ferien bestätigen lassen, die Texte anpassen und den Hinweis „Vorläufiges Programm – Änderungen möglich“ entfernen (`anlass.*` in vier Sprachen, Zeiten der Programmpunkte in `GastSeite`; 02:00 in `anlass.hochzeit.programm.tanz` und 02:15 in `anlass.hochzeit.hinweis` stehen als Text in allen vier Bundles). Strassenadresse der Trinkhalle ergänzen (`anlass.hochzeit.adresse`). Vor dem Go-live prüft Peter die Texte auf Französisch, Italienisch und Englisch.
  evidence: Story 4.3 zeigt auf Entscheid von Peter (2026-12-24) die unbestätigten Angaben aus Prototyp V1 mit diesem Hinweis; die Unterkunft steht als „Noch nicht gebucht“. Als Adresse der Trinkhalle steht nur „Matten bei Interlaken“; Italienisch und Englisch sind neu übersetzt.

- source_spec: `_bmad-output/implementation-artifacts/spec-3-1-neuer-link-auch-mit-passwort.md`
  summary: Ausnahme „Admin sendet Gästen mit Passwort jederzeit einen Link zum Zurücksetzen“ in AD-5 der Architektur, AR-13 in `epics.md` und in der Mail-Tabelle von `EXPERIENCE.md` nachführen, zusammen mit Retro-Item 22.
  evidence: AD-5 und AR-13 nennen höchstens eine Link-Mail pro Konto und Zeitfenster; `EXPERIENCE.md` nennt bei „Passwort vergessen“ nur den Gast als Auslöser.

- source_spec: `_bmad-output/implementation-artifacts/spec-5-2-rueckmeldung-abgeben-und-aendern.md`
  summary: Vor dem ersten echten Einladungsversand die Datenschutzerklärung schreiben (vier Sprachen), auch zu Angaben über Allergien in der Bemerkung und dazu, wann die Daten nach der Hochzeit gelöscht werden.
  evidence: Das Bemerkungsfeld nennt „Allergien“ als Beispiel, also Gesundheitsangaben im Freitext; `datenschutz.text` lautet noch „Die Datenschutzerklärung folgt in Kürze.“
