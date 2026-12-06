# Allgemeines

Ich möchte eine Anwendung für eine Hochzeit bauen. Dazu gibt es bereits mehrere Prototypen (`\bootstrap\*`), an denen du dich orientieren kannst.
Zum Starten ist das in Ordnung – das GUI wird später noch so umgestaltet, dass es dem Brautpaar passt.
Die Hochzeit findet am Samstag, 7. August 2027 in der Trinkhalle Matten, Matten bei Interlaken statt. Das Apéro findet im Schloss Hünegg statt, die Ferien in der Toskana.

# Fachliche Anforderungen

## Grundsätzliches
- Die Anwendung ist mehrsprachig: alle Landessprachen der Schweiz plus Englisch, also **DE, FR, IT, Rätoromanisch (RM) und EN**.

## Platzhalter und Vorschau (bis zum Go-live)
- Die Homepage (`/`, heute http://192.168.1.10:8085/) zeigt **immer die Platzhalterseite** gemäss `\platzhalter` (index.html + img).
- Die neue Anwendung läuft in einem **eigenen Bereich**, der durch einen **Vorschau-Gästelogin** geschützt ist (ein gemeinsamer Zugang, z. B. gemerkt über ein spezielles Cookie).
- Nach diesem Vorschau-Login funktioniert die Anwendung vollständig wie in diesen Anforderungen beschrieben (inkl. der persönlichen Logins und Rollen).
- Beim Go-live fällt der Vorschau-Login weg und die Anwendung ersetzt die Platzhalterseite unter `/`.

## Gäste-Seite
- Es gibt eine Seite für die Gäste (Prototypen unter `\bootstrap\*`), auf deren Inhalte sie je nach Rolle Zugriff haben. Nur die Homepage ist für alle sichtbar.
  - Die Homepage enthält minimale Informationen zur Hochzeit und eventuell zu Braut und Bräutigam.
- Es gibt drei unterschiedliche Bereiche plus die Wunschliste:

### Seite Apéro
- Sichtbar mit der Rolle APERO
- Informationen zum Apéro (Ort, Zeit usw.) plus wenige Zusatzinformationen (siehe Prototypen)
- eine coole Fotogalerie

### Seite Hochzeit
- Sichtbar mit der Rolle HOCHZEIT
- Informationen zur Hochzeit (Ort, Zeit usw.) plus wenige Zusatzinformationen (siehe Prototypen)
- eine coole Fotogalerie

### Seite Ferien
- Sichtbar mit der Rolle FERIEN
- Informationen zu den Ferien (Ort, Zeit usw.) plus wenige Zusatzinformationen (siehe Prototypen)
- eine coole Fotogalerie

### Seite Wunschliste
- Hat ein User die Rolle WUNSCHLISTE, wird ihm der Bereich Wunschliste gezeigt.
- Ein Gast kann ein bis n Geschenke auswählen und für sich reservieren (die verfügbare Anzahl wird jeweils um eins reduziert).
- Nach der Auswahl kann der Gast diese bestätigen – der Administrator und der Gast bekommen eine E-Mail mit den minimalen Informationen (nur so viel wie nötig).

## Anmeldung
- Hat man eine der Rollen APERO, HOCHZEIT oder FERIEN, wird zusätzlich der Anmeldedialog gezeigt (plus der Hinweis, bis wann man sich anmelden sollte).
- Je nach Rolle [APERO, HOCHZEIT, FERIEN] werden die entsprechenden Anmeldemöglichkeiten [Apéro, Hochzeit, Ferien] angezeigt und aktiviert (hat man die Rolle nicht, wird die entsprechende Anmeldung nicht angezeigt). So kann ein Gast sich noch entscheiden, ob er trotz Einladung an einem Teil nicht teilnimmt.
- Bei der Anmeldung wird eine E-Mail an den Administrator und die angemeldete Person versendet. Dabei können die Anzahl Personen und eine optionale Bemerkung angegeben werden. In der E-Mail steht nur das Minimum – keine Details.
- Der Administrator hat ein Dashboard mit den Anmeldungen, das er sortieren kann nach Name, Vorname und Anmeldung [APERO, HOCHZEIT, FERIEN]. Die Abmeldungen werden ebenfalls verwaltet, und es wird eine E-Mail versendet.

# Administration

## User
- Die User können verwaltet werden mit Name, Vorname und E-Mail-Adresse.
- Einem User können eine oder mehrere Rollen zugewiesen werden.
- Die Rollen sind ADMINISTRATOR, APERO, HOCHZEIT, FERIEN, WUNSCHLISTE; je nach Rolle hat man unterschiedliche Sichtbarkeiten. Die Rollen können kumuliert werden.
  - ADMINISTRATOR = sieht alles und kann User und Hochzeitsgeschenke administrieren
  - APERO = sieht die Homepage und allen Inhalt des Apéros
  - HOCHZEIT = sieht die Homepage und allen Inhalt der Hochzeit
  - FERIEN = sieht die Homepage und allen Inhalt der Ferien
  - WUNSCHLISTE = sieht die Homepage und allen Inhalt der Wunschliste
- Der Administrator kann einen User sperren und wieder reaktivieren (z. B. nachdem er wegen Fehleingaben gesperrt wurde, siehe Sicherheit).

## Fotos
- Pro Bereich [APERO, HOCHZEIT, FERIEN] können Fotos hochgeladen oder gelöscht werden – nur vom Administrator.

## Wunschliste
- Der Administrator kann die Wunschliste administrieren.
- Er kann beliebig viele Geschenke erfassen und pro Geschenk die Anzahl definieren.
- Wenn der Administrator einen neuen Wunsch erfasst, wird er beim Text unterstützt, und dem Wunsch wird **automatisch ein passendes Icon aus einer festen Icon-Auswahl** zugeordnet (siehe Prototypen). Der Administrator kann das Icon manuell ändern.
  - Vorerst wird **keine KI** angebunden. Idee: Zuordnung über mehrsprachige Stichwortlisten (z. B. „Kaffee/café/caffè/coffee“ → Tassen-Icon) mit Fallback-Icon; Textunterstützung über Vorlagen/Textbausteine.
- Der Administrator hat ein Dashboard mit den reservierten Wünschen pro Gast.
- Der Administrator hat die Übersicht über die ganze Wunschliste (offene und bereits reservierte Wünsche).

# Technische Anforderungen

## Software
- Spring Boot Anwendung (aktueller Stack) für das Backend
- Spring Boot Thymeleaf als Frontend
- Bootstrap als CSS (vorerst das Template der Prototypen)
- Mehrschicht-Architektur (Multi-Tier)
- REST für die API, dokumentiert mit Swagger (OpenAPI)

## Datenbank
- Als DB wird MariaDB 10 verwendet – später wird auf PostgreSQL gewechselt. Alles muss so gebaut sein, dass beide DBs kompatibel sind.
- Die DB läuft unter 192.168.1.10, der Name ist `wedding`, User `wedding`, Passwort `*****`.
  - Das Passwort darf nicht im Code oder Docker-Image stehen, sondern wird zur Laufzeit über Umgebungsvariable bzw. Docker-Secret übergeben.

## E-Mail
- Versand über den Mailserver von gmx.ch; Zugangsdaten werden noch bekannt gegeben (ebenfalls nur über Umgebungsvariable/Secret).

## Domain
- Die Domain heisst janaundclaudio.andreses.ch (später janaundclaudio.ch).
- Zugang nur über TLS.
- Serverzertifikat von Let's Encrypt, das periodisch automatisch erneuert wird.

## Paketierung
- Das Ganze wird als Docker-Image paketiert.
- Nach jedem Release wird ein neues Image gebaut und exportiert.

# Weiteres

## Authentisierung
- Verfahren: **Magic Link** – der User erhält per E-Mail einen persönlichen, zeitlich begrenzten Link, über den er sein Passwort setzt. Danach meldet er sich mit E-Mail und Passwort an (Passwort vergessen erneut per Magic Link).
- Offen: zusätzlicher zweiter Faktor über eine Authenticator-App (TOTP) – mindestens für ADMINISTRATOR prüfen.

## Sicherheit
- Nach **3 Fehleingaben** muss der User **5 Minuten warten**, bevor eine neue Eingabe möglich ist.
- Nach **5 Fehleingaben** wird der User **gesperrt** und kann nur durch den Administrator reaktiviert werden.

## Qualität
- Die Testabdeckung soll > 80 % sein.
- Achte auf sauberen, gut dokumentierten Code – wenn nötig refactore diesen.
