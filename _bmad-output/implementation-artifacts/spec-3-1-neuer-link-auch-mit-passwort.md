---
title: '„Neuen Link senden“ auch für Gäste mit Passwort (Nachtrag zu Story 3.1)'
type: 'feature'
created: '2026-12-25'
status: 'done'
baseline_commit: 'e2dac257b65754457ae2c3adb01628a9d2935e34'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Hat ein Gast sein Passwort gesetzt und vergessen, kann Peter ihm aus der Gäste-Liste keinen neuen Link schicken; der Menüpunkt fehlt und ein direkter Aufruf wird abgelehnt.

**Approach:** „Neuen Link senden“ im ⋯-Menü geht auch für Gäste mit Passwort. Sie bekommen in ihrer Profilsprache die Mail zum Zurücksetzen des Passworts, nicht die Einladung. Das bisherige Passwort gilt, bis über den Link ein neues gesetzt ist. Der Link gilt 14 Tage, ist einmal verwendbar und macht ältere ungültig. Gesperrte Gäste bekommen nichts; der Sammelversand „Neue Links senden“ geht weiterhin nur an Gäste ohne Passwort. Keine Migration.

</frozen-after-approval>

## Implementation Notes

- Der Mailtyp `PASSWORT_VERGESSEN` und die Link-Regel dazu bestehen schon. Neu ist nur `Versand.sendePasswortLinkSofort`: sofort wie beim Einzellink, ohne das Zeitfenster von „Passwort vergessen“.
- Der Mailtext bleibt: „wurde ein neues Passwort angefordert“ sagt nicht, von wem, und passt auch bei Auslösung durch den Admin.
- Eine solche Mail zählt für das Zeitfenster von „Passwort vergessen“: Fordert der Gast kurz danach selbst einen Link an, hat er den vom Admin schon. `docs/betrieb.md` ist nachgeführt.
- Der Hinweis „noch unterwegs“ verwies auf den Status in der Liste. Bei Gästen mit Passwort ändert der sich nicht, darum ist er neu formuliert.
- Die Mail zum Zurücksetzen nennt jetzt auch, dass ältere Links nicht mehr gelten (Teil von Retro-Item 19).

## Review Triage Log

| Fund (Blind Hunter) | Urteil | Weg | Beleg |
|---|---|---|---|
| Offene eigene Anforderung ersetzt kurz danach den Link des Admins | low | reject | Nur in den Sekunden bis zum Scheduler; der Link in der neuesten Mail gilt, und die Mail sagt das jetzt. |
| Mail sagt nicht, dass ältere Links ungültig sind | medium | patch | `mail.link.hinweis` durch `mail.neuer-link.hinweis` ersetzt. |
| Zeitfenster nach Admin-Mail ohne Test | medium | patch | Test ergänzt, bestehender Test treffender benannt. |
| Zeitfenster blockiert nach korrigierter Adresse | medium | reject | Bestand schon vorher und ist als Retro-Item 17 geplant; der Admin kann sofort nochmals senden. |
| Meldung unterscheidet die beiden Mails nicht | low | reject | Die Spalte „Passwort gesetzt“ zeigt den Fall; ein Fehlklick schadet nicht, das alte Passwort gilt weiter. |
| Anmeldung mit altem und neuem Passwort nicht geprüft | low | reject | Das Einlösen ist unverändert und mit den Stories 3.2 und 3.5 getestet; hier ist geprüft, dass der Hash bis dahin bleibt. |
| SMTP-Fehler mit Passwort ungeprüft | low | reject | Gleicher Weg `sendeSofort` wie beim geprüften Fall ohne Passwort. |
| Gesperrter Gast mit Passwort ungeprüft | medium | patch | Der Seitentest nutzt jetzt einen gesperrten Gast mit Passwort; ohne Passwort prüft `VersandIT`. |
| Kommentar in `application.yaml` veraltet | low | patch | Angepasst. |
| AD-5 und AR-13 widersprechen dem Verhalten | medium | defer | Änderung an Planungsdokumenten, zusammen mit Retro-Item 22. |
| Mail-Tabelle in `EXPERIENCE.md` | low | defer | Wie oben. |
| Restore-Anleitung nennt Gäste mit Passwort nicht | low | reject | Gilt seit Story 3.5 genauso; diese Gäste holen sich über „Passwort vergessen“ selbst einen Link. |
| „Noch unterwegs“ nennt den Weg zum Ausgang nicht mehr | low | reject | Eigene Texte je Fall lohnen sich nicht; fehlgeschlagene Einzelmails zeigt Retro-Item 18 an. |
| Javadoc zu lang und widersprüchlich | low | patch | Umbrochen, „Wer noch keines hat“ ergänzt. |
