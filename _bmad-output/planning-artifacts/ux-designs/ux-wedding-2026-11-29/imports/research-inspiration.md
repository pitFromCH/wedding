# UX-Inspiration – Recherche (Stand 2026-11-29)

Kontext: private Hochzeits-Web-App (Spring Boot + Thymeleaf + Bootstrap 5, server-rendered). 1 Admin, ~70 Haushalte. Gästeseite "eher modern".
Hinweis: Viele Feature-Angaben stammen von Herstellerseiten (Marketing) – als Muster-Inspiration, nicht als geprüfte Fakten lesen.

---

## 1. Admin-Templates (Bootstrap 5, frei)

| Template | Lizenz | Stack | Look / Eignung |
|---|---|---|---|
| **Tabler** | MIT (Attribution erwünscht, nicht Pflicht) | Bootstrap 5, Tabler Icons (5000+ SVG) | Ruhig, viel Weissraum, flache Cards, dezente Farben, Top- oder Sidebar-Layout, gute Tabellen-/Badge-/Empty-State-Komponenten. **Bester Fit für "calm, low-chrome".** Achtung: mitgeliefertes ApexCharts ist seit v5 nicht mehr MIT (Community-Lizenz) – für uns irrelevant, Charts nicht nötig. |
| **AdminLTE 4** | MIT | Bootstrap 5.3, Vanilla JS/TS, kein jQuery | Klassisch, dichter, "Backoffice-Look" mit dunkler Sidebar; solide, aber mehr Chrome. Responsive Off-Canvas-Sidebar. |
| **CoreUI Free** (v5.x) | MIT (Weiterverteilung als Stock-Template eingeschränkt – LICENSE prüfen) | Bootstrap 5 (eigener Fork `@coreui/coreui`) | Modern, aber eigener Bootstrap-Fork = Abweichung von Standard-BS-Klassen; Pro-Features hinter Paywall. |

**Empfehlung:** Tabler als *Stil-Referenz* (nicht zwingend komplett einbinden) – vertikales Layout mit schmaler Sidebar (Desktop) bzw. Off-Canvas/Bottom-Nav (Mobile), KPI-Cards oben ("Zusagen Apéro 42/70"), Tabelle mit Status-Badges, Checkbox-Spalte + kontextuelle Bulk-Action-Bar, die erst bei Auswahl erscheint. Auf Mobile Tabellen als Card-Liste rendern.

Quellen:
- https://tabler.io/ · https://docs.tabler.io/ui/getting-started/license · https://packagist.org/packages/tabler/tabler
- https://docs.adminlte.io/html/introduction · https://heise.de/-11306526 · https://unpkg.com/admin-lte@4.1.0/README.md
- https://github.com/coreui/coreui-free-bootstrap-admin-template · https://coreui.io/product/free-bootstrap-admin-template-for-saas/

---

## 2. Wedding-SaaS Admin-Muster (Zola, Joy, The Knot, RSVPify)

Beobachtete Muster:
- **Zola Guest List:** in chronologische Sektionen gegliedert ("Your Guest List" → "Super Link"/Kontaktsammler → "Your Events"). Status "Definitely Invited" vs. "Maybe". RSVP inkl. Plus-Ones/Kinder, Push/Mail bei jeder neuen Antwort, Export als Spreadsheet.
- **Zola Gift Tracker:** Geschenk erscheint als "Purchased", Suche nach Schenkenden, Liste "wer – was – wann", Häkchen "Dankeskarte gesendet".
- **Joy (withjoy):** Haushalte/Parties antworten gemeinsam (mit Plus-One-Limit); **ein Formular für mehrere Events**, Gästeliste zeigt Antwort *pro Event* in einer Ansicht; Gast-Profil-Drawer mit RSVP-Historie + Mail-Tracking (geöffnet/gelesen); Tags steuern, wer welches Event sieht; A/B/C-Listen für gestaffelte Einladungen; Nachrichten an alle / Gruppe / Einzelperson, planbar.
- **The Knot:** RSVP-Tally (Headcount + Menü-Zählung) direkt im Dashboard; Gift-Tracking als Checkbox in der Gästeliste; RSVP-Zugang privat (nur Gästeliste) vs. öffentlich.
- **RSVPify:** Live-Dashboard "geantwortet / offen"; Filter nach RSVP-Status, Event, Custom Fields; CSV/Excel-Import; **Reminder gezielt an Segmente "nicht geöffnet / nicht geklickt / nicht geantwortet"**; Senden sofort oder geplant.

**Zum Übernehmen:**
1. **Status-Chips** pro Haushalt: Einladung (Entwurf → versendet → geöffnet → Link genutzt) und RSVP pro Event (offen / ja / nein / teilweise) als farbige Badges.
2. **Filter-Tabs** über der Gästeliste: Alle · Nicht eingeladen · Eingeladen, keine Antwort · Zugesagt · Abgesagt – mit Zähler im Tab.
3. **Event-Matrix:** Zeilen = Haushalte, Spalten = Apéro/Hochzeit/Ferien, Zellen = Personenanzahl/Status (Joy-Muster); KPI-Cards oben mit Fortschrittsbalken (zugesagt/abgesagt/offen gestapelt).
4. **Reminder-Segmente** wie RSVPify: "Alle ohne Antwort" mit 1 Klick vorauswählen.
5. **Bulk-Send mit Fortschritt:** Auswahl → Vorschau (Empfängerzahl, Mail-Preview inkl. Übersetzung) → Bestätigen → Fortschrittsbalken "Batch 2/5, 28 von 70 versendet" mit Fehlerliste (eigenes Muster wegen Drosselung; SaaS zeigen eher nur "scheduled").
6. **Gast-Detail als Seitenpanel/Offcanvas** mit Historie (Mails, RSVP-Änderungen, Reservierungen).
7. **Wishlist-Admin** wie Gift Tracker: Item-Liste mit Menge "2 von 4 reserviert"-Balken, aufklappbar "reserviert von …", optional "Danke gesendet"-Häkchen.

Quellen:
- https://www.zola.com/faq/115002148572-What-is-the-Guest-List-tool- · https://www.zola.com/faq/360002575731-How-do-I-control-who-s-invited-to-an-Event-And-how-can-I-control-who-RSVPs-to-an-Event- · https://www.zola.com/expert-advice/best-online-wedding-rsvp-tools
- https://www.zola.com/faq/115002837012-how-do-we-keep-track-of-who-gave-us-what- · https://help.zola.com/hc/en-us/articles/115002837032-What-about-thank-you-notes-
- https://withjoy.com/guest-list/ · https://withjoy.com/online-rsvp/ · https://withjoy.com/guest-messaging/ · https://withjoy.com/help/en/articles/8343484-guest-list-overview
- https://www.theknot.com/gs/guest-list-manager · https://helpcenter.theknot.com/hc/en-us/articles/9638977891092-What-is-my-Guest-List-Manager
- https://rsvpify.com/dashboard/ · https://rsvpify.com/online-rsvp/ · https://www.softwareadvice.com/event-check-in/rsvpify-profile/

---

## 3. Gästeseite: Design-Trends 2025/2026 + Galerie

**Trends (meist aus Papeterie/Editorial, gut aufs Web übertragbar):**
- **Typografie als Hauptdarsteller:** übergrosse Initialen, dramatisch gesetztes Datum, geschichtete Serifen (Display-Serif + ruhige Sans für Fliesstext), Layouts wie Indie-Modemagazine.
- **Minimal, aber mutiger:** reduzierte Struktur, dafür ein kräftiger Akzent; viel Weissraum, asymmetrische Editorial-Grids.
- **Farbe:** warme Off-White-Basis ("Cloud Dancer", Pantone 2026), dazu Schokobraun bzw. ein satter Akzent; insgesamt bolder als 2025.
- **Website als Hub:** Joy sieht die Hochzeitswebsite 2026 als *die* zentrale Anlaufstelle für Gäste (Infos, RSVP, Wunschliste, Fotos).
- Umsetzung für uns: Hero mit grossem Serif-Datum "07.08.2027", Editorial-Sektionen mit Vollbild-Fotos, sparsame Animation (Fade/Reveal on scroll).

**Galerie-Muster mit "Wow":**
1. **PhotoSwipe v5** (MIT, aktuell 5.4.x): Vollbild-Lightbox mit Swipe, Pinch-Zoom, Zoom-Animation aus dem Thumbnail heraus, Drag-to-close; Lightbox-Modul lädt den Core erst bei Klick nach (dynamic import) → sehr leicht im Initial-Load. Braucht Bildbreite/-höhe im Markup (data-pswp-width/height) – serverseitig beim Upload speichern. *Top-Empfehlung.*
2. **GLightbox** (MIT, ca. 11 KB gzipped): einfacher, kann auch Video/iframe; weniger "nativ" im Gestenverhalten als PhotoSwipe. Alternative, falls Videos dazukommen.
3. **Masonry-Layout:** neu nativ per CSS `display: grid-lanes` (Safari 26.4; anderswo noch nicht überall) → als Progressive Enhancement in `@supports`, Fallback CSS-Grid mit festen Seitenverhältnissen oder `columns` (CSS Multi-Column). Kein JS-Masonry nötig. Ergänzend: Event-Filter (Apéro/Hochzeit/Ferien) als Chips über der Galerie, grosses Hero-Bild pro Event, Lazy-Loading + Blur-Placeholder.

Quellen:
- https://www.photobox.co.uk/blog/special-occasions/2026-wedding-trends-design · https://paperlust.co/blog/?p=15083 · https://www.100layercake.com/2026/01/06/2026-wedding-trends/ · https://withjoy.com/blog/2026-wedding-trends-what-couples-are-actually-doing-this-year/
- https://npmjs.com/package/photoswipe · https://npm-compare.com/glightbox,lightbox2,lightgallery,magnific-popup,photoswipe,viewerjs · https://npmjs.com/package/glightbox
- https://webkit.org/blog/17660/introducing-css-grid-lanes/ · https://developer.mozilla.org/en-US/docs/Web/CSS/Guides/Grid_layout/Grid_lanes · https://tools.simonwillison.net/grid-lanes-polyfill
