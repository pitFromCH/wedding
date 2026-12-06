# PRD Quality Review – Hochzeits-App Jana & Claudio

## Overall verdict
Das PRD ist für seinen Zweck solide: konkrete Vision, zwei Journeys mit echten Protagonisten, klare Abgrenzung und überwiegend testbare FRs mit Zahlen (14 Tage, 3/5 Fehlversuche, 1–10 Personen, 0 Doppelreservationen). Die Risiken liegen weniger im Text als in unausgesprochenen Annahmen: die automatische RM-Übersetzung mit ausschliesslich kostenlosen Konten, der Massenversand über GMX und das Fehlen jeder zeitlichen Staffelung vor einem festen Hochzeitsdatum. Dazu kommt die Doppelbedeutung von „An-/Abmeldung“ (Login vs. Rückmeldung), die UX und Stories direkt trifft.

## Decision-readiness — adequate
Entscheide werden als Entscheide formuliert: „Reminder werden bewusst manuell ausgelöst“ (Erfolgskriterien, Gegenmetrik), „Texte sind fest in der App hinterlegt“ (Abgrenzung), „Gesamtlöschung … erfolgt manuell“, ein Konto pro Haushalt, gemeinsamer Anmeldeschluss (FR-34), keine Rücknahme durch den Gast (FR-25). Das ist ehrlich und umsetzbar.

Was fehlt, sind die Kosten dieser Entscheide. Das Haushaltskonto mit einer Personenzahl für alle Anlässe (FR-17) verschiebt Abweichungen in ein Freitextfeld – der Preis (Dashboard-Zahlen in FR-44 werden ungenau) wird nicht genannt. Der Konto-Lockout (FR-5) erlaubt es jedem, der eine Gast-E-Mail kennt, das Konto zu sperren; auch das ist ein akzeptabler Trade-off für 60–80 Konten, aber er ist nicht benannt. Echte offene Produktfragen stehen nicht im PRD, sondern im Addendum („Sieht der ADMINISTRATOR auch den Anmeldedialog?“).

### Findings
- **high** RM-Übersetzung mit Gratis-Konten ist ein ungeprüftes Fundament (FR-33, FR-36, Abgrenzung „nur mit kostenlosen Konten“, Addendum „Übersetzungs-API“) — Das Addendum hält selbst fest, dass RM bei DeepL/Google „nicht bestätigt“ ist und nur Supertext/Textshuttle RM anbieten; ob diese ein Gratis-Konto haben, ist offen. FR-33/FR-36 versprechen trotzdem „wird automatisch in FR, IT, RM und EN übersetzt“. Der Fallback „RM ohne API → manuelle Eingabe“ wird an die Architektur delegiert, ist aber eine Produktentscheidung (wer schreibt RM-Texte, ist das akzeptabel?). *Fix:* Im PRD explizit festhalten: „Steht für eine Sprache keine kostenlose API zur Verfügung, erfasst der Administrator die Übersetzung manuell im selben Korrekturdialog“ – als `[ASSUMPTION]` oder `[NOTE FOR PM]` markieren.
- **medium** Offene Produktfrage im Addendum versteckt (Addendum „An UX / Stories weitergereicht“) — „Sieht der ADMINISTRATOR auch den Anmeldedialog?“ betrifft FR-12/FR-16 und ob Peter selbst Gast ist. *Fix:* Als offene Frage ins PRD holen oder entscheiden.
- **low** Trade-offs Haushaltskonto und Lockout nicht benannt (FR-5, FR-17) — *Fix:* Je ein Halbsatz zum bewusst in Kauf genommenen Nachteil.

## Substance over theater — strong
Kaum Möbel. Die Vision ist nicht austauschbar (Datum, Trinkhalle Matten, Schloss Hünegg, Toskana, „Statt Einladungskarten, Chat-Gruppen und Excel-Listen“). Vreni und Peter treiben konkrete FRs (Fehlerseite FR-11, Sperre nach Anmeldeschluss FR-19, Freigabe durch Admin FR-41). NFRs haben meist produktspezifische Grenzen (NFR-11 „höchstens 2 Ausfälle“, NFR-16 konkrete Header, NFR-15 Tonalität „ss statt ß“).

### Findings
- **low** NFR-13 enthält Adjektiv-Boilerplate — „sauberer, dokumentierter Code“ ist nicht prüfbar; „Testabdeckung über 80 %“ lässt offen, welche Abdeckung (Zeilen/Branches). *Fix:* „Zeilenabdeckung ≥ 80 % (gemessen mit JaCoCo); öffentliche REST-Endpunkte in OpenAPI dokumentiert“ – „sauber“ streichen.
- **low** NFR-14 „übliche Anwendungslogs“ — der positive Teil ist vage, der negative („keine Passwörter oder Magic-Link-Tokens“) ist gut. *Fix:* Mindestens nennen, was geloggt wird (Fehler mit Stacktrace, Login-Fehlversuche, Mailversand-Fehler).

## Strategic coherence — adequate
Die These ist klar: eine personalisierte, rollenbasierte App ersetzt Karten/Chats/Excel, und die Gäste nutzen sie tatsächlich. S1/S2 validieren genau diese These, S3/S4 sichern die zwei Vertrauensversprechen (keine Doppelgeschenke, keine fremden Inhalte), die Gegenmetrik zu Remindern ist durchdacht. Das Feature-Set dient diesem Bogen.

Die Schwäche ist die Zeitachse. Das Projekt hat ein unverrückbares Datum (7.8.2027), und der Wert hängt am Einladungsversand – trotzdem gibt es keine Staffelung: Was muss zum Einladungsversand stehen (F1, F2, F4, F5, F6), was erst nach dem Fest (F8 Fotos-Upload, FR-33 Rundmail)? Es fehlt ein Zieldatum für Go-live/Einladung und ein ungefährer Anmeldeschluss. Alle 51 FRs sind implizit gleich wichtig.

### Findings
- **high** Keine zeitliche Staffelung trotz festem Datum (Vision, UJ-2, UJ-3) — Ohne „bis wann was“ kann die Story-Planung nicht priorisieren; Galerie (FR-15/FR-42) und Rundmail (FR-33) sind erst nach dem Fest nötig, Login/Einladung/Anmeldung/Wunschliste vor dem Versand. *Fix:* Kurzer Abschnitt „Meilensteine“: Zieldatum Go-live + Einladungsversand, geplanter Anmeldeschluss, Zuordnung der Features zu „vor Einladung“ / „vor dem Fest“ / „nach dem Fest“.
- **medium** S5 „Ausfall“ nicht definiert (S5, NFR-11) — Ist ein Ausfall ein Container-Neustart, 5 Minuten Nichterreichbarkeit, ein Tag? Wie wird gemessen? *Fix:* „Ausfall = Anmeldung, Wunschliste oder Admin länger als 15 Min. nicht erreichbar, festgestellt durch [Monitoring/Meldung]“.

## Done-ness clarity — adequate
Die meisten FRs sind direkt testbar (FR-4/5/8/9/11/13/17/20/23/26/30). Lücken gibt es dort, wo Zustände ineinandergreifen.

### Findings
- **medium** Auswahl-vs.-Bestätigung bei der Wunschliste unscharf (FR-22, FR-23) — Bleibt eine unbestätigte Auswahl über die Sitzung hinaus erhalten? Was sieht der Gast, wenn ein ausgewähltes Geschenk zwischenzeitlich vergeben wurde? Kann er mehrere Exemplare desselben Geschenks reservieren („um eins reduziert“ legt nein nahe)? *Fix:* Drei Sätze ergänzen: Auswahl ist nur sitzungsgebunden (oder nicht); bei Konflikt wird die Bestätigung für dieses Geschenk abgelehnt mit Hinweis; pro Geschenk und Gast genau ein Exemplar.
- **medium** Wunschliste nach dem Anmeldeschluss nicht geregelt (FR-19, FR-21–25, FR-34) — FR-19 sperrt nur den Anmeldedialog. Können Gäste nach dem Schluss (oder nach dem Fest) noch Geschenke reservieren? *Fix:* Explizit festlegen.
- **medium** Importformat nicht spezifiziert (FR-26) — Spaltennamen/-reihenfolge, Rollenkodierung (mehrere Rollen in einer Zelle?), Sprachcodes (DE/FR/…?), Pflichtfelder. *Fix:* Vorlage-Datei referenzieren oder Format in drei Zeilen festhalten.
- **medium** Foto-Upload ohne Grenzen (FR-42, NFR-12) — Erlaubte Formate (HEIC vom iPhone?), Max. Dateigrösse, Anzahl pro Upload. *Fix:* „JPEG/PNG (HEIC optional), max. X MB pro Foto, bis Y Fotos pro Vorgang“.
- **low** Personenzahl bei vollständiger Absage (FR-17) — „Anzahl Personen 1–10, gilt für alle Anlässe“: Muss bei Absage zu allem trotzdem 1–10 angegeben werden? *Fix:* Personenzahl nur bei mindestens einer Zusage verlangen.
- **low** NFR-12 „normale Mobilfunkverbindung“ — *Fix:* Referenzprofil nennen (z. B. 4G, Lighthouse „Fast 4G“).
- **low** NFR-6 „voll nutzbar“ — gilt das auch für Excel-Import und Massen-Foto-Upload auf dem Handy? *Fix:* Admin-Funktionen Import/Upload ggf. auf PC/Tablet beschränken oder bestätigen.

## Scope honesty — adequate
Die Abgrenzung ist vorbildlich konkret (Gästebuch, Export, TOTP, Inhaltspflege, Gesamtlöschung, Bezahl-Dienste) und tut echte Arbeit – sie verhindert genau die Features, die man sonst annehmen würde. FR-35 bleibt sauber als „entfällt“ mit Begründung.

Es gibt jedoch keinerlei `[ASSUMPTION]`- oder `[NOTE FOR PM]`-Markierungen, obwohl mehrere tragende Annahmen ungeprüft sind. Die Open-Items-Dichte ist damit scheinbar null, tatsächlich aber versteckt.

### Findings
- **high** E-Mail-Versand über GMX als ungeprüfte Annahme (FR-20, FR-24, FR-30, FR-32, FR-33; Addendum „E-Mail: Versand über gmx.ch“) — Einladung an 60–80 Haushalte „mit einer Aktion“ plus Benachrichtigungen an Gast und Admin bei jeder Änderung; private Freemail-SMTP-Konten haben typischerweise Versandlimits und Zustellbarkeitsprobleme (Absender gmx.ch vs. Domain janaundclaudio.ch, Spam-Einstufung von Magic-Link-Mails). Fällt der Versand aus, scheitern S1/S2. *Fix:* Als `[ASSUMPTION]` markieren („GMX erlaubt ≥ N Mails/Tag“) und im PRD festhalten, ob gestaffelter Versand oder ein anderer Gratis-Dienst zulässig ist.
- **medium** Herkunft der mehrsprachigen Festtexte offen (FR-3, FR-14, FR-51, NFR-7) — Alle UI- und Anlass-Texte sowie Mailvorlagen müssen in 5 Sprachen fest in der App stehen; wer liefert FR/IT/RM/EN, und bis wann? Die Übersetzungs-API ist nur für Rundmail und Geschenke vorgesehen. *Fix:* Verantwortung und Zeitpunkt nennen; ggf. `[ASSUMPTION]`.
- **medium** Datenschutzhinweis/Impressum fehlt (NFR-5, FR-1) — Die App verarbeitet Personendaten von ~150 Personen und gibt Texte an externe Dienste; eine Datenschutzerklärung auf der öffentlichen Homepage ist weder gefordert noch als Non-Goal ausgeschlossen. *Fix:* Als FR aufnehmen oder bewusst ausschliessen.
- **low** Ausstehende Zulieferung nicht markiert (FR-37 „Liste der Bausteine liefert Peter“) — *Fix:* Als `[NOTE FOR PM]` mit Termin.

## Downstream usability — thin
Das PRD speist UX, Architektur und Stories – hier zählt diese Dimension. IDs sind eindeutig, Querverweise (S4 ↔ FR-13/NFR-3, S5 ↔ NFR-11, FR-32 in der Gegenmetrik, FR-6 → FR-8) lösen auf. Es gibt aber kein Glossar, und mehrere Kernbegriffe sind mehrdeutig – Story-Schreiber werden genau daran stolpern.

### Findings
- **high** „Anmeldung/Abmeldung“ bedeutet zwei verschiedene Dinge (FR-2, FR-4, FR-5 vs. F4, FR-16–20, UJ-1 Schritt 5) — FR-2 „anmelden und wieder abmelden“ = Login/Logout; F4 „An- & Abmeldung“ = Zu-/Absage zum Anlass; FR-18 „sich abmelden“ ist dann unklar (alle Anlässe absagen? oder ausloggen?); UJ-1 Schritt 5 „loggt sich … ein … oder meldet sich ab“ ist nicht entscheidbar. *Fix:* Glossar mit festen Begriffen: „Login/Logout“ für die Sitzung, „Rückmeldung“ (Zusage/Absage) für Anlässe; konsequent ersetzen.
- **medium** Gast / Haushalt / Konto / Person / Besucher ohne Definition (Vision, UJ-2 „rund 150 Gäste“, FR-27/28, Addendum „60–80 Konten“) — „Gast“ meint mal das Haushaltskonto, mal Personen; UJ-2 spricht von 150 Gästen, das Addendum von 60–80 Konten. FR-28 „Einem Gast können … Rollen zugewiesen werden: ADMINISTRATOR …“ macht den Admin zum Gast. *Fix:* Glossar: Haushalt = Konto = „Gast“ im Sinn der FRs; Personen nur als Zahl in der Rückmeldung; Administrator ist ein Konto mit Rolle ADMINISTRATOR.
- **low** „Bereich“ überladen (FR-12, FR-15, FR-42 vs. FR-46 „unter einem eigenen Bereich erreichbar“) — Rollenbereich vs. URL-Pfad der Vorschau. *Fix:* In FR-46 „Pfad/Subdomain“ statt „Bereich“.

## Shape fit — strong
Passende Form für ein Single-Admin-Produkt mit echter Gäste-UX: zwei Journeys mit benannten Protagonisten (Vreni als Gast, Peter als Admin), dazu UJ-3 als knapper Betriebsablauf. Keine Persona-Inflation, Länge im Zielrahmen (ca. 5 Seiten). Technische Vorgaben sind korrekt ins Addendum ausgelagert; die verbliebenen Technik-NFRs (NFR-9 MariaDB/PostgreSQL, NFR-10 Docker) sind echte Randbedingungen und dürfen bleiben. Erfolgskriterien sind teils operativ (S5) – für dieses Produkt angemessen.

### Findings
- **low** UJ-3 ohne Protagonist in der Überschrift (UJ-3) — Peter ist im Text Akteur, die Überschrift nennt ihn nicht. *Fix:* „UJ-3 – Peter bringt die App vom Platzhalter zum Go-live“.

## Mechanical notes
- **ID-Reihenfolge:** FR-51 steht zwischen FR-14 und FR-15; NFR-16/17 zwischen NFR-4 und NFR-5; NFR-15 zwischen NFR-7 und NFR-8; NFR-14 nach NFR-12, NFR-13 am Ende (bekannt, wird im Polish behoben). FR-35 „entfällt“ bewusst für ID-Stabilität – in Ordnung.
- **Kein Glossar** – siehe Downstream usability.
- **Assumptions Index:** nicht vorhanden; es gibt auch keine inline `[ASSUMPTION]`-Tags. Roundtrip formal konsistent, inhaltlich fehlen die Tags (siehe Scope honesty).
- **Konsistenz S5 ↔ NFR-11:** „< 3“ und „höchstens 2“ sind gleichbedeutend – ok, aber eine Formulierung wählen.
- **Mengengerüst:** Vision nennt Personen pro Anlass, UJ-2 „rund 150 Gäste“, Addendum „60–80 Konten“ – Einheiten vereinheitlichen.
- **FR-1 vs. FR-51:** FR-1 sagt „ohne Login … minimale Informationen“, FR-51 schliesst die Kurzvorstellung ohne Login aus – konsistent.
- **NFR-17 vs. Abgrenzung:** „Externe Dienste nur mit kostenlosen Konten“ steht doppelt (Abgrenzung + NFR-17) – unschädlich, aber ein Ort genügt.
- **Required sections:** Vision, Erfolgskriterien mit Gegenmetrik, Abgrenzung, UJs, FRs, NFRs vorhanden; fehlend für diese Stakes: Glossar, offene Fragen/Annahmen, Meilensteine.
