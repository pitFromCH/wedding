# Betrieb auf der NAS

Anleitung für den Betrieb der Hochzeits-App auf der Synology-NAS (DS925+). Stand: Story 1.6.

## Aufbau

| Was | Adresse | Läuft wie |
|-----|---------|-----------|
| Platzhalter | `https://janaundclaudio.andreses.ch:8086/` | in der App (Story 1.6), ohne Gate, ohne Session |
| Hochzeits-App (Vorschau) | `https://janaundclaudio.andreses.ch:8086/produktion` | `deploy/nas/compose.yaml`: App + MariaDB 10.11 |
| Platzhalter (bisherige Adresse) | `http://janaundclaudio.andreses.ch:8085/` | unverändert, eigener Container unter `platzhalter/`, läuft bis Go-live parallel |

- **Kein Reverse-Proxy:** Weder DSM-Reverse-Proxy noch nginx stehen vor der App. Die App spricht auf Port 8086 selbst HTTPS (Spring Boot, Zertifikat aus PEM-Dateien). Am DSM ändert sich nichts.
- **Platzhalter unter `/`:** Solange der Kontextpfad nicht `/` ist, liefert die App auf demselben Port (und per HTTPS) unter `/` den unveränderten Platzhalter aus `platzhalter/index.html` und `platzhalter/img/` aus (beim Build ins Image übernommen, die `*.tar` daneben nie). Alles ausserhalb von `/produktion` zeigt den Platzhalter (wie bisher nginx: existierende Datei, sonst `index.html`), nur GET/HEAD, andere Methoden 405. Ohne Spring, Gate, Session und Cookie; Header wie bisher nginx (`X-Content-Type-Options`, `Referrer-Policy`, kein `Server`, `index.html` `no-cache`, Bilder 7 Tage), **keine** strikte CSP (der Platzhalter nutzt Inline-Code und Google Fonts). Mit `APP_CONTEXT_PATH=/` gibt es diesen Bereich nicht. Den Platzhalter ändern: `platzhalter/index.html` bzw. `platzhalter/img/` anpassen und ein neues Release bauen.
- **Vorschau-Gate:** Bis zum Go-live verlangt die App vor jeder Seite ein gemeinsames Vorschau-Passwort (Seite `/produktion/vorschau`). Danach gilt ein signiertes Cookie 30 Tage lang. Dahinter funktionieren Login, Rollen und Abmelden wie ohne Gate.
- **Ports:** Nur `8086` ist publiziert (öffentlich, HTTPS). MariaDB hat keinen publizierten Port. Health (`/actuator/health`) läuft auf dem internen Management-Port `8081` im Container und ist nicht publiziert (Docker-Healthcheck).
- **Weitergeleitete Header:** Im Profil `nas` gilt `server.forward-headers-strategy: none`. Da kein Proxy vorgeschaltet ist, wertet die App `X-Forwarded-*` von Clients nie aus.
- **Logs:** nur stdout, Docker-Log-Rotation (3 × 10 MB). Ohne Passwörter, Cookie-Werte oder Schlüssel.

## Router

Portfreigabe im Router: TCP `8086` → NAS `8086`. Die Freigabe für `8085` (alter Platzhalter-Container) bleibt bis zum Go-live, wie sie ist.

## Warum kein HSTS

Die App sendet bewusst **keinen** `Strict-Transport-Security`-Header (auch Spring Security ist dafür abgeschaltet). HSTS gilt für den ganzen Host über **alle Ports**. Ein Browser, der HSTS von `janaundclaudio.andreses.ch:8086` bekommen hat, würde danach auch `http://janaundclaudio.andreses.ch:8085/` nur noch per HTTPS aufrufen, und der Platzhalter wäre für ihn kaputt. HSTS kommt erst in Frage, wenn auf diesem Host nichts mehr per HTTP läuft (Go-live, Epic 8).

Die übrigen Security-Header setzt die App auf jeder Antwort unter `/produktion` selbst, auch auf Gate-, Fehler- und Asset-Antworten: CSP `default-src 'self'; img-src 'self' data:; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, kein `Server`-Header. Dynamische Seiten haben `Cache-Control: no-store`, Assets (mit Hash im Namen) 365 Tage.

## Ordner auf der NAS

Beispiel `/volume1/docker/wedding/` mit dem Inhalt von `deploy/nas/`:

```
wedding/
├── compose.yaml                  (aus deploy/nas/)
├── .env                          WEDDING_VERSION=0.1.0
│                                 DB_USERNAME=hochzeit
│                                 SMTP_HOST=<Infomaniak-SMTP>, SMTP_PORT=587
│                                 MAIL_ABSENDER=<Absenderadresse>
│                                 APP_BASIS_URL=https://janaundclaudio.andreses.ch:8086
├── secrets/                      chmod 700, Dateien chmod 444
│   ├── db_password
│   ├── vorschau_passwort
│   ├── vorschau_hmac_schluessel
│   ├── admin_email
│   ├── admin_passwort
│   ├── smtp_username
│   └── smtp_passwort
└── tls/                          chown -R 10001:10001, chmod 700, Dateien chmod 600
    ├── fullchain.pem
    └── privkey.pem
```

`secrets/` und `tls/` gehören nie ins Repo (`.gitignore`). Jede Secret-Datei enthält nur den Wert (ein abschliessender Zeilenumbruch ist erlaubt).

### Secrets

| Datei | Wird in der App zu | Hinweis |
|-------|--------------------|---------|
| `db_password` | `DB_PASSWORD` | auch MariaDB liest es; nur beim ersten Start mit leerem Volume wirksam |
| `vorschau_passwort` | `VORSCHAU_PASSWORT` | gemeinsames Vorschau-Passwort; ein neues Passwort macht alle Vorschau-Cookies ungültig |
| `vorschau_hmac_schluessel` | `VORSCHAU_HMAC_SCHLUESSEL` | mindestens 32 Zeichen, z. B. `openssl rand -base64 48`; ein neuer Schlüssel macht ebenfalls alle Cookies ungültig |
| `admin_email` | `ADMIN_EMAIL` | erstes Admin-Konto, wird nur angelegt, wenn es noch fehlt |
| `admin_passwort` | `ADMIN_PASSWORT` | höchstens 72 Bytes |
| `smtp_username` | `SMTP_USERNAME` | Infomaniak-SMTP (Auth und STARTTLS sind auf der NAS Vorgabe) |
| `smtp_passwort` | `SMTP_PASSWORD` | Infomaniak-SMTP-Passwort |

Links in Mails bauen auf `APP_BASIS_URL` (aus `.env`) plus Kontextpfad auf, nie auf dem Request.

Ist das Gate aktiv und fehlt das Passwort oder ist der Schlüssel kürzer als 32 Bytes, startet die App nicht. Die Meldung im Log nennt die Variable, nie den Wert.

### Zertifikat

Die App liest `fullchain.pem` (Zertifikat mit Zwischenzertifikaten) und `privkey.pem` (privater Schlüssel, unverschlüsselt) aus `/data/tls/` im Container, also aus `tls/` neben der `compose.yaml`. Fehlt eine Datei oder ist sie nicht lesbar, bricht der Start mit einer klaren Meldung ab.

Bis Story 8.4 (die App holt und erneuert das Let's-Encrypt-Zertifikat selbst per ACME) kommt das Zertifikat **von Hand**, z. B. aus dem DSM exportiert (Systemsteuerung → Sicherheit → Zertifikat → Exportieren) oder mit einem ACME-Client erstellt. Danach:

```sh
cp fullchain.pem privkey.pem /volume1/docker/wedding/tls/
chown -R 10001:10001 /volume1/docker/wedding/tls
chmod 700 /volume1/docker/wedding/tls && chmod 600 /volume1/docker/wedding/tls/*.pem
```

Ändern sich die Dateien, sollte die App das Zertifikat selbst neu laden (`reload-on-update`). Zeigt der Browser danach noch das alte Zertifikat, die App neu starten: `docker compose restart app`. Let's-Encrypt-Zertifikate laufen nach 90 Tagen ab, also rechtzeitig ersetzen.

## Erstinstallation

1. Ordner wie oben anlegen, `deploy/nas/compose.yaml` hineinkopieren, `.env`, `secrets/` und `tls/` füllen.
2. Image übertragen und laden: `docker load -i wedding-<version>-amd64.tar` (von `./build-release <version>`).
3. Prüfen: `docker compose config` (zeigt Fehler, wenn `.env`-Werte fehlen; nur Port 8086 publiziert).
4. Starten: `docker compose up -d`, dann `docker compose ps` (beide Container `healthy`) und `docker compose logs app`.
5. Im Browser `https://janaundclaudio.andreses.ch:8086/` → Platzhalter; `https://janaundclaudio.andreses.ch:8086/produktion` → Vorschau-Passwort → Seite. Admin: `/produktion/login`.

## Release einspielen

1. **DB-Dump vor jedem Release** (Pflicht), nur wenn kein Massenversand läuft (die Admin-Übersicht zeigt dann keinen Hinweis „Ein Versand läuft.“); einen laufenden abwarten oder unter „Zum Fortschritt“ mit „Versand abbrechen“ stoppen und nach dem Release an die offenen Empfänger senden:
   ```sh
   docker compose exec db sh -c 'MYSQL_PWD="$(cat /run/secrets/DB_PASSWORD)" mariadb-dump --single-transaction -u"$MARIADB_USER" hochzeit' > dump-$(date +%F)-vor-<version>.sql
   ```
2. Neues Image laden: `docker load -i wedding-<neue-version>-amd64.tar`.
3. In `.env` `WEDDING_VERSION=<neue-version>` setzen.
4. `docker compose up -d` (startet nur die App neu; Flyway migriert beim Start).
5. `docker compose ps` und `docker compose logs app` prüfen.

## Rollback

Flyway migriert nur vorwärts. Ein Rollback ist darum **vorheriges Image + Restore des Dumps**:

1. `docker compose stop app`
2. Dump zurückspielen:
   ```sh
   docker compose exec -T db sh -c 'MYSQL_PWD="$(cat /run/secrets/DB_PASSWORD)" mariadb -u"$MARIADB_USER" hochzeit' < dump-<datum>-vor-<version>.sql
   ```
   (Bei neuen Tabellen vorher die Datenbank leeren oder neu anlegen, damit keine Reste bleiben.)
   Das Passwort geht per `MYSQL_PWD` nur innerhalb des Containers an den Client, nicht über die Kommandozeile.
3. Stammt der Dump aus einem laufenden Massenversand oder ist das unklar: **vor dem Start der App** die offenen Aufträge stilllegen, sonst gehen schon versendete Einladungen oder neue Links nochmals hinaus. Welcher Befehl, hängt von der Version ab, die danach **startet**.

   Ab Version mit Story 3.7 („Versand abbrechen“); der Lauf steht nach dem Start als „Abgebrochen“ im Fortschritt:
   ```sh
   docker compose exec db sh -c 'MYSQL_PWD="$(cat /run/secrets/DB_PASSWORD)" mariadb -u"$MARIADB_USER" hochzeit -e "UPDATE mail_auftrag SET status = '"'ABGEBROCHEN'"', anrede = NULL WHERE status IN ('"'OFFEN'"', '"'IN_VERSAND'"')"'
   ```

   Ältere Version (kennt `ABGEBROCHEN` nicht); der Lauf endet nach dem Start als „Fertig“ mit Fehlgeschlagenen:
   ```sh
   docker compose exec db sh -c 'MYSQL_PWD="$(cat /run/secrets/DB_PASSWORD)" mariadb -u"$MARIADB_USER" hochzeit -e "UPDATE mail_auftrag SET status = '"'FEHLGESCHLAGEN'"', fehler = '"'Restore'"' WHERE status IN ('"'OFFEN'"', '"'IN_VERSAND'"')"'
   ```

   Nach einem späteren Update auf 3.7 stehen diese in der Fehlerliste: dort nicht einfach „Erneut senden“, die Mails können schon angekommen sein.

   Sobald es einen Versand neuer Links („Neue Links senden“, ab Story 3.8) oder auch nur eine Testmail aus dessen Vorschau gab, kann nur eine Version ab 3.8 die Datenbank lesen, ältere kennen diese Arten nicht. Das gilt für einen Dump genauso wie für den Wechsel auf ein älteres Image ohne Restore.

   Beide Befehle halten auch offene einzelne Mails an („Neuen Link senden“, „Passwort vergessen“): bei Bedarf neu auslösen. Links, die nach dem Dump versendet wurden, kennt die Datenbank nicht mehr: Diese Gäste stehen wieder auf „Nicht eingeladen“ und brauchen einen neuen Link. Wer vorher schon eingeladen war, steht mit dem Link aus dem Dump auf „Link offen“ oder „Link abgelaufen“; der später gesendete Link in seinem Postfach funktioniert nicht mehr, auch er braucht einen neuen. Darum auch „An die offenen n Empfänger senden“ erst nutzen, wenn klar ist, wer schon eine Mail bekommen hat.
4. In `.env` die vorherige `WEDDING_VERSION` setzen, `docker compose up -d`.

## Schalter

| Variable | Vorgabe Profil `nas` | Wirkung |
|----------|----------------------|---------|
| `VORSCHAU_AKTIV` | `true` | `false` schaltet das Gate ab; `/vorschau` gibt dann 404 |
| `APP_CONTEXT_PATH` | `/produktion` | Kontextpfad der App |
| `APP_TLS_AKTIV` | `true` | `false` = reines HTTP (nur für Tests ohne Zertifikat; mit aktivem Gate nicht nutzbar, siehe „Lokal“) |
| `APP_TLS_ORDNER` | `/data/tls` | Ordner mit `fullchain.pem` und `privkey.pem` |
| `APP_VERSAND_PASSWORT_VERGESSEN_FENSTER` | `PT15M` | „Passwort vergessen“: höchstens eine Link-Mail pro Konto in dieser Zeit (ISO-8601, z. B. `PT30M`; mindestens `PT1M`, sonst bricht der Start ab); fehlgeschlagene Mails und vom Admin gesendete Links an Gäste ohne Passwort zählen nicht |
| `APP_VERSAND_ETAPPE` | `50` | Massenversand: Mails pro Etappe (mindestens 1); ein laufender Versand behält den Wert, mit dem er gestartet wurde |
| `APP_VERSAND_PAUSE` | `PT1M` | Pause zwischen zwei Etappen (ISO-8601, mindestens `PT1S`) |
| `APP_VERSAND_TAGESKONTINGENT` | `500` | Mails pro Kalendertag (Europe/Zurich, mindestens 1). Es zählen alle gesendeten Mails; ist es erreicht, wartet nur der Massenversand bis 00:00, einzelne Mails gehen weiter hinaus |

Ungültige Werte bei den drei Massenversand-Schaltern brechen den Start ab. Ein Neustart während eines Versands ist unkritisch: Der Lauf geht weiter, eine Pause bleibt. Nur eine Mail, die gerade gesendet wurde, gilt danach als fehlgeschlagen (kein automatischer zweiter Versuch); sie steht in der Fehlerliste, vor „Erneut senden“ beim Gast nachfragen, ob sie ankam. Dasselbe gilt beim Grund „Verbindung beim Senden abgebrochen“: Der Mailserver kann die Mail schon angenommen haben. Nur beim Versand neuer Links brauchst du in beiden Fällen nicht nachzufragen, sondern kannst gleich erneut senden: Der Link aus einer solchen Mail funktioniert nicht, der bisherige gilt weiter. Ein abgebrochener Versand bleibt abgebrochen.

Bleibt ein Versand stehen, obwohl weder Pause noch Tageskontingent angezeigt wird (z. B. nach einem Ausfall der Datenbank), hängt ein Auftrag in Versand und blockiert auch neue Läufe: `docker compose restart app`. Der Auftrag gilt danach als fehlgeschlagen, der Lauf geht weiter. „Versand abbrechen“ allein löst das nicht, weil der Lauf auf die begonnene Mail wartet.

Gate an/aus: in `.env` `VORSCHAU_AKTIV=false` (bzw. `true`) setzen und `docker compose up -d`.

### Sperre bei Fehlversuchen

Das Vorschau-Login erlaubt pro Client-Adresse 5 Versuche, danach ist diese Adresse 15 Minuten gesperrt. Zusätzlich gelten global höchstens 50 Versuche pro 15 Minuten; ist diese Grenze erreicht, ist das Vorschau-Login für **alle** gesperrt, bis die Versuche älter als 15 Minuten sind. Gesperrt zeigt die Seite eine neutrale Meldung und prüft das Passwort nicht. Der Beginn einer Sperre steht als eine WARN-Zeile im Log (`Vorschau-Login fuer eine Adresse gesperrt` bzw. `Vorschau-Login global gesperrt`, ohne Adresse oder Passwort): `docker compose logs app | grep Vorschau-Login`. Die Zähler liegen nur im Arbeitsspeicher; `docker compose restart app` hebt alle Sperren sofort auf.

## Go-live (Epic 8)

Ohne Code-Änderung umschaltbar: `APP_CONTEXT_PATH=/` und `VORSCHAU_AKTIV=false`, dann `docker compose up -d`. Der Platzhalter in der App entfällt damit von selbst. Was mit Port 8085 und `/produktion/**` (301-Umleitung) passiert und ob dann HSTS kommt, regelt Epic 8.

**Link-Vorschau:** Bild und Adresse, die WhatsApp & Co. beim Teilen zeigen, kommen aus `APP_BASIS_URL` und dem Kontextpfad; Titel und Beschreibung stehen in den `messages*.properties`. Beim Go-live prüfen, dass `APP_BASIS_URL` der öffentlichen Adresse entspricht. Hinter dem Vorschau-Gate lässt sich die Link-Vorschau extern nicht testen.

**Lighthouse-Lauf vor dem Go-live (von Hand):** Ziel ist, dass die Startseite über Mobilfunk in unter 3 Sekunden lädt. In Chrome `https://janaundclaudio.andreses.ch:8086/produktion/` öffnen und das Vorschau-Passwort eingeben (ohne Login in der App), dann DevTools (F12) → „Lighthouse“ → Gerät „Mobil“, Kategorie „Leistung“, „Clear storage“ in den Einstellungen **aus** (sonst ist das Vorschau-Cookie weg) → „Seitenaufbau analysieren“. „Largest Contentful Paint“ soll unter 3 s liegen. Das Gewicht des ersten Aufrufs (höchstens 400 KB) prüft schon jeder Build.

## Build und Browser-Tests

`./mvnw verify` (auch in `./build-release`) testet die eigenen Skripte in einem headless Chromium (Playwright). Vor den Integrationstests installiert der Build nur diese Chromium-Variante, beim ersten Mal rund 140 MB, nach `%USERPROFILE%\AppData\Local\ms-playwright` (Windows) bzw. `~/.cache/ms-playwright` (Linux). Das braucht einmalig Internet, danach erst wieder nach einem Playwright-Update in `pom.xml`. Unter Linux fehlen allenfalls Systembibliotheken: einmalig `npx playwright install-deps chromium`. Ins Image kommt davon nichts, der Docker-Build lädt beim ersten Mal aber ebenfalls die grossen Playwright-Bibliotheken in seinen Maven-Cache. Für Tests aus der IDE Chromium einmal so installieren: `./mvnw test-compile exec:exec@chromium-installieren`.

## Lokal

`compose.yaml` im Projektordner startet App, MariaDB und Mailpit auf `127.0.0.1` ohne TLS. Für die Vorschau wie auf der NAS in `.env`: `APP_CONTEXT_PATH=/produktion`, `VORSCHAU_AKTIV=true`, `VORSCHAU_PASSWORT`, `VORSCHAU_HMAC_SCHLUESSEL` (≥ 32 Zeichen), dann `docker compose up --build -d` und `http://127.0.0.1:8086/produktion/` (App) bzw. `http://127.0.0.1:8086/` (Platzhalter). Das Vorschau-Cookie ist immer `Secure`. Über reines HTTP nehmen es nur Chrome und Firefox an, und nur auf `http://localhost` bzw. `http://127.0.0.1`; Safari nicht. Auf jeder anderen Adresse (LAN-IP, NAS mit `APP_TLS_AKTIV=false`) verwirft der Browser das Cookie und das Gate führt immer wieder zur Passwort-Seite. Das Gate braucht darum HTTPS, ausser lokal in Chrome/Firefox.
