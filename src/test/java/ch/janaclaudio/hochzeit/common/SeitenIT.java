package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * Layouts, Sprachwahl, Fehlerseiten und Assets unter dem Vorschau-Kontextpfad
 * {@code /produktion} (Story 1.3).
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {"server.servlet.context-path=/produktion", "app.basis-url=https://hochzeit.example"})
@Import({SeitenIT.Datenbank.class, SeitenIT.Testseiten.class})
class SeitenIT {

    private static final String KONTEXT = "/produktion";
    private static final Pattern GUEST_CSS = Pattern.compile("/produktion/css/guest-([0-9a-f]{32})\\.css");

    @TestConfiguration(proxyBeanMethods = false)
    static class Datenbank {

        @Bean
        @ServiceConnection
        MariaDBContainer datenbank() {
            return new MariaDBContainer("mariadb:10.11");
        }

        /** Ersetzt die Systemuhr, damit die Countdown-Phasen im selben Kontext pruefbar sind. */
        @Bean
        @Primary
        StellbareUhr stellbareUhr() {
            return new StellbareUhr();
        }
    }

    /** Uhr fuer Tests: Systemzeit, bis ein Zeitpunkt gesetzt wird. */
    static class StellbareUhr extends Clock {

        private volatile Instant fest;

        void stelle(String instant) {
            fest = instant == null ? null : Instant.parse(instant);
        }

        @Override
        public ZoneId getZone() {
            return HochzeitsZiel.ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            Instant f = fest;
            return f != null ? f : Instant.now();
        }
    }

    /** Ausloeser fuer 403/500 und Traeger der Admin-Layout-Testseite; nur im Test vorhanden. */
    @Controller
    static class Testseiten {

        @GetMapping("/test/verboten")
        String verboten() {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        @GetMapping("/test/kaputt")
        String kaputt() {
            throw new IllegalStateException("GeheimeInterna kaputt");
        }

        @GetMapping("/test/konflikt")
        String konflikt() {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }

        @GetMapping("/test/admin")
        String admin() {
            return "test/admin-layout";
        }
    }

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private StellbareUhr uhr;

    @AfterEach
    void uhrZuruecksetzen() {
        uhr.stelle(null);
    }

    // ------------------------------------------------------------- Sprachwahl

    @Test
    void browserspracheFranzoesisch() throws Exception {
        HttpResponse<String> antwort = get("/", "Accept-Language", "fr-CH,fr;q=0.9");

        assertThat(antwort.statusCode()).isEqualTo(200);
        assertThat(antwort.body())
                .contains("<html lang=\"fr-CH\"")
                .contains("Vous avez reçu une invitation ?");
        assertThat(aktivePille(antwort.body())).isEqualTo("FR");
    }

    @Test
    void unbekannteBrowserspracheErgibtDeutsch() throws Exception {
        HttpResponse<String> antwort = get("/", "Accept-Language", "es");

        assertThat(antwort.body())
                .contains("<html lang=\"de-CH\"")
                .contains("Ihr habt eine Einladung bekommen? Meldet euch an, dann seht ihr alles Weitere.");
        assertThat(aktivePille(antwort.body())).isEqualTo("DE");
    }

    @Test
    void ohneAcceptLanguageDeutsch() throws Exception {
        assertThat(get("/").body()).contains("<html lang=\"de-CH\"");
    }

    @Test
    void umschalterSetztCookieUndBleibt() throws Exception {
        HttpResponse<String> wahl = get("/?lang=it", "Accept-Language", "fr");

        assertThat(wahl.statusCode()).isEqualTo(200);
        assertThat(wahl.body()).contains("<html lang=\"it-CH\"").contains("Avete ricevuto un invito?");
        String cookie = wahl.headers().firstValue("Set-Cookie").orElseThrow();
        assertThat(cookie)
                .startsWith("sprache=it;")
                .contains("Path=/produktion")
                .contains("Max-Age=31536000")
                .contains("HttpOnly")
                .contains("SameSite=Lax");

        HttpResponse<String> danach = get("/", "Accept-Language", "fr", "Cookie", "sprache=it");
        assertThat(danach.body()).contains("<html lang=\"it-CH\"");
        assertThat(aktivePille(danach.body())).isEqualTo("IT");
    }

    @Test
    void leereOderSternBrowserspracheErgibtDeutsch() throws Exception {
        for (String wert : List.of("", "*")) {
            HttpResponse<String> antwort = get("/", "Accept-Language", wert);
            assertThat(antwort.statusCode()).as(wert).isEqualTo(200);
            assertThat(antwort.body()).as(wert).contains("<html lang=\"de-CH\"");
        }
    }

    @Test
    void umschalterBleibtBeiDoppeltemSchraegstrichAufEigenerOrigin() throws Exception {
        HttpResponse<String> antwort = get("//evil.example/x");

        assertThat(antwort.statusCode()).isEqualTo(404);
        Matcher hrefs = Pattern.compile("class=\"gast-sprachen__pille\"[^>]*?href=\"([^\"]+)\"").matcher(antwort.body());
        int anzahl = 0;
        while (hrefs.find()) {
            assertThat(hrefs.group(1)).startsWith("/produktion/").doesNotContain("//evil.example");
            anzahl++;
        }
        assertThat(anzahl).isEqualTo(4);
    }

    @Test
    void cookieVorBrowsersprache() throws Exception {
        HttpResponse<String> antwort = get("/", "Accept-Language", "fr", "Cookie", "sprache=en");

        assertThat(antwort.body()).contains("<html lang=\"en\"").contains("Have you received an invitation?");
    }

    @Test
    void ungueltigerParameterWirdIgnoriert() throws Exception {
        HttpResponse<String> ohneCookie = get("/?lang=xx");
        assertThat(ohneCookie.statusCode()).isEqualTo(200);
        assertThat(ohneCookie.body()).contains("<html lang=\"de-CH\"");
        assertThat(ohneCookie.headers().firstValue("Set-Cookie")).isEmpty();

        HttpResponse<String> mitCookie = get("/?lang=xx", "Cookie", "sprache=fr");
        assertThat(mitCookie.statusCode()).isEqualTo(200);
        assertThat(mitCookie.body()).contains("<html lang=\"fr-CH\"");
    }

    @Test
    void manipuliertesCookieErgibtDeutsch() throws Exception {
        for (String wert : List.of("xx", "de_XX_%%", "%3Cscript%3E", "-")) {
            HttpResponse<String> antwort = get("/", "Cookie", "sprache=" + wert);
            assertThat(antwort.statusCode()).as(wert).isEqualTo(200);
            assertThat(antwort.body()).as(wert).contains("<html lang=\"de-CH\"");
        }
    }

    @Test
    void umschalterVerlinktAktuelleSeiteMitKontextpfad() throws Exception {
        String html = get("/datenschutz", "Accept-Language", "en").body();

        for (String code : List.of("de", "fr", "it", "en")) {
            assertThat(html).contains("href=\"/produktion/datenschutz?lang=" + code + "\"");
        }
        assertThat(html).contains("aria-pressed=\"false\"");
        assertThat(aktivePille(html)).isEqualTo("EN");
    }

    // -------------------------------------------------------- Fehlerseiten

    @Test
    void unbekannterPfadGibt404InAktiverSprache() throws Exception {
        HttpResponse<String> deutsch = get("/gibtsnicht");
        assertThat(deutsch.statusCode()).isEqualTo(404);
        assertThat(deutsch.body())
                .contains("<html lang=\"de-CH\"")
                .contains("Diese Seite gibt es nicht.")
                .contains("href=\"/produktion/\"")
                .contains("Zur Homepage")
                .contains("href=\"/produktion/gibtsnicht?lang=fr\"");
        assertThat(aktivePille(deutsch.body())).isEqualTo("DE");

        HttpResponse<String> franzoesisch = get("/gibtsnicht?lang=fr");
        assertThat(franzoesisch.statusCode()).isEqualTo(404);
        assertThat(franzoesisch.body()).contains("<html lang=\"fr-CH\"").contains("Cette page n’existe pas.");
        assertThat(franzoesisch.headers().firstValue("Set-Cookie").orElseThrow()).startsWith("sprache=fr;");
    }

    @Test
    void verbotenGibt403() throws Exception {
        HttpResponse<String> antwort = get("/test/verboten", "Cookie", "sprache=it");

        assertThat(antwort.statusCode()).isEqualTo(403);
        assertThat(antwort.body()).contains("Questa pagina non è disponibile per voi.").contains("Alla homepage");
        ohneTechnischeDetails(antwort.body());
    }

    @Test
    void internerFehlerGibt500OhneDetails() throws Exception {
        HttpResponse<String> antwort = get("/test/kaputt");

        assertThat(antwort.statusCode()).isEqualTo(500);
        assertThat(antwort.body()).contains("Da ist etwas schiefgelaufen.").contains("Zur Homepage");
        ohneTechnischeDetails(antwort.body());
        assertThat(antwort.body()).doesNotContain("GeheimeInterna", "IllegalStateException");
    }

    @Test
    void andererFehlerstatusNutztFallback() throws Exception {
        // Seit Story 1.4 blockiert CSRF schreibende Methoden ohne Token (403), darum ein 409 aus dem Test.
        HttpResponse<String> antwort = get("/test/konflikt");

        assertThat(antwort.statusCode()).isEqualTo(409);
        assertThat(antwort.body()).contains("Da ist etwas schiefgelaufen.");
        ohneTechnischeDetails(antwort.body());
    }

    @Test
    void schreibendeMethodeOhneCsrfGibt403() throws Exception {
        HttpRequest anfrage = HttpRequest.newBuilder(uri("/datenschutz"))
                .method("DELETE", HttpRequest.BodyPublishers.noBody())
                .header("Accept", "text/html")
                .build();
        HttpResponse<String> antwort = client.send(anfrage, HttpResponse.BodyHandlers.ofString());

        assertThat(antwort.statusCode()).isEqualTo(403);
        assertThat(antwort.body()).contains("Diese Seite ist für euch nicht freigeschaltet.");
        ohneTechnischeDetails(antwort.body());
    }

    // ---------------------------------------------------- Layout und Footer

    @Test
    void footerFuehrtAufRechtlicheSeitenInAktiverSprache() throws Exception {
        String start = get("/", "Cookie", "sprache=fr").body();
        assertThat(start)
                .contains("href=\"/produktion/datenschutz\"")
                .contains("href=\"/produktion/impressum\"")
                .contains("Protection des données")
                .contains("Mentions légales")
                .contains("Jana &amp; Claudio · 7 août 2027");

        HttpResponse<String> datenschutz = get("/datenschutz", "Cookie", "sprache=fr");
        assertThat(datenschutz.statusCode()).isEqualTo(200);
        assertThat(datenschutz.body()).contains("La déclaration de protection des données suivra prochainement.");

        HttpResponse<String> impressum = get("/impressum", "Cookie", "sprache=it");
        assertThat(impressum.statusCode()).isEqualTo(200);
        assertThat(impressum.body()).contains("Le note legali seguiranno a breve.");
    }

    @Test
    void gaesteseitenNutzenGaestelayout() throws Exception {
        for (String pfad : List.of("/", "/datenschutz", "/impressum", "/gibtsnicht")) {
            String html = get(pfad).body();
            assertThat(html).as(pfad)
                    .contains("<body class=\"gast\">")
                    .contains("class=\"gast-sprachen\"")
                    .contains("class=\"gast-fuss\"")
                    .contains("/produktion/vendor/bootstrap/bootstrap.min-")
                    .contains("/produktion/css/theme-guest-")
                    .doesNotContain("tabler")
                    .doesNotContain("??");
            nurEigeneOrigin(html);
        }
    }

    @Test
    void adminTestseiteNutztAdminlayout() throws Exception {
        HttpResponse<String> antwort = get("/test/admin", "Cookie", "sprache=fr");

        assertThat(antwort.statusCode()).isEqualTo(200);
        String html = antwort.body();
        assertThat(html)
                .contains("<html lang=\"de-CH\"")
                .contains("<body class=\"admin\">")
                .contains("navbar-vertical navbar-expand-lg")
                .contains("/produktion/vendor/tabler/tabler.min-")
                .contains("/produktion/css/theme-admin-")
                .contains("Übersicht", "Gäste", "Rückmeldungen", "Wunschliste", "Fotos", "Rundmail",
                        "Einstellungen", "Gästeansicht", "Abmelden")
                .contains("<li class=\"nav-item active\">")
                .contains("aria-current=\"page\"")
                .contains("Diese Seite folgt in einer späteren Version.")
                .doesNotContain("bootstrap.min")
                .doesNotContain("??");
        assertThat(Pattern.compile("class=\"nav-item active\"").matcher(html).results().count()).isEqualTo(1);
        nurEigeneOrigin(html);
    }

    // ------------------------------------------------ Startseite ohne Login (Story 4.1)

    @Test
    void ohneLoginAnmeldenAberKeineNavigationUndKeineBereiche() throws Exception {
        String html = get("/").body();

        assertThat(html)
                .contains("href=\"/produktion/login\">Anmelden</a>", "class=\"gast-kopf\"")
                .doesNotContain("gast-navigation", "gast-bereich", "gast-anlass", "google", "/produktion/logout", "/produktion/admin", "??");
        for (Bereich bereich : Bereich.values()) {
            assertThat(html).doesNotContain("\"" + bereich.pfad(), "#" + bereich.pfad());
        }
        assertThat(html).doesNotContainIgnoringCase("brautpaar").doesNotContain("portraet", "gast-gruss", "Willkommen");
    }

    /** Orte bleiben ohne Login privat, auch in title, Meta-Angaben und Alternativtext (ganzes HTML). */
    @Test
    void ohneLoginKeineOrtsangabeInAllenSprachen() throws Exception {
        List<String> orte = List.of("Trinkhalle", "Matten", "Interlaken", "Hünegg", "Huenegg", "Hunegg", "Hilterfingen",
                "Toskana", "Toscana", "Toscane", "Tuscany", "Buvette", "Pump Room", "Schloss", "Château", "Castello",
                "Castle", "Italien", "Italie", "Italy");
        for (Sprache sprache : Sprache.values()) {
            for (String zeitpunkt : List.of("2026-12-12T10:00:00Z", "2027-08-07T10:00:00Z", "2027-08-09T10:00:00Z")) {
                uhr.stelle(zeitpunkt);
                String html = get("/", "Cookie", "sprache=" + sprache.code()).body();
                assertThat(html).as(sprache.code()).contains("<html lang=\"" + sprache.htmlTag() + "\"", "og:title",
                        " alt=\"");
                for (String ort : orte) {
                    assertThat(html).as(sprache + " " + zeitpunkt).doesNotContainIgnoringCase(ort);
                }
                // Als ganzes Wort: "Italiano" im Sprachumschalter ist erlaubt.
                assertThat(html).as(sprache + " " + zeitpunkt).doesNotContainPattern("(?i)\\bItalia\\b");
            }
        }
    }

    @Test
    void linkVorschauNurAufDerStartseiteUndNieAusDemRequest() throws Exception {
        String html = get("/", "X-Forwarded-Host", "boese.example", "X-Forwarded-Prefix", "/boese").body();
        assertThat(html)
                .contains("<meta property=\"og:title\" content=\"Jana &amp; Claudio – Wir heiraten\">")
                .contains("<meta property=\"og:description\" content=\"Wir heiraten am Samstag, 7. August 2027.\">")
                .contains("<meta property=\"og:url\" content=\"https://hochzeit.example/produktion/\">")
                .contains("<meta property=\"og:image:width\" content=\"1200\">")
                .contains("<meta property=\"og:image:height\" content=\"630\">");
        assertThat(html.substring(html.indexOf("og:type"), html.indexOf("og:image:alt"))).doesNotContain("boese");

        Matcher bild = Pattern.compile("<meta property=\"og:image\" content=\"https://hochzeit\\.example"
                + "(/produktion/img/jana-claudio-vorschau-[0-9a-f]{32}\\.jpg)\">").matcher(html);
        assertThat(bild.find()).as("og:image absolut mit Hash").isTrue();
        BufferedImage foto = ImageIO.read(uri("").resolve(bild.group(1)).toURL());
        assertThat(foto.getWidth()).isEqualTo(1200);
        assertThat(foto.getHeight()).isEqualTo(630);

        for (String pfad : List.of("/login", "/datenschutz", "/gibtsnicht")) {
            assertThat(get(pfad).body()).as(pfad).doesNotContain("og:");
        }
    }

    @Test
    void cssUndJsKomprimiertFotoUndHtmlNicht() throws Exception {
        String html = get("/").body();
        for (String muster : List.of("css/guest", "js/countdown", "vendor/bootstrap/bootstrap.min")) {
            Matcher asset = Pattern.compile("/produktion/" + muster + "-[0-9a-f]{32}\\.(css|js)").matcher(html);
            assertThat(asset.find()).as(muster).isTrue();
            assertThat(getRoh(asset.group(), "Accept-Encoding", "gzip").headers().firstValue("Content-Encoding"))
                    .as(muster).contains("gzip");
        }
        Matcher foto = Pattern.compile("srcset=\"([^\"]+)\"").matcher(html);
        assertThat(foto.find()).isTrue();
        for (String pfad : List.of(foto.group(1), KONTEXT + "/", KONTEXT + "/login")) {
            HttpResponse<String> antwort = getRoh(pfad, "Accept-Encoding", "gzip");
            assertThat(antwort.statusCode()).isEqualTo(200);
            assertThat(antwort.headers().firstValue("Content-Encoding")).as(pfad).isEmpty();
        }
    }

    // ---------------------------------------------------------- Countdown

    @Test
    void countdownVorherMitZielUndLabelsInAktiverSprache() throws Exception {
        uhr.stelle("2026-12-12T10:00:00Z");

        String html = get("/", "Cookie", "sprache=de").body();
        assertThat(html)
                .contains("<p class=\"gast-eyebrow\">Wir heiraten</p>")
                .contains("<time datetime=\"2027-08-07\">Samstag, 7. August 2027</time>")
                .contains("id=\"countdown\"")
                .contains("data-ziel=\"2027-08-07T00:00+02:00\"")
                .contains("data-ende=\"2027-08-08T00:00+02:00\"")
                .contains("data-text-heute=\"Heute ist unser grosser Tag!\"")
                .contains("data-text-danach=\"Wir haben Ja gesagt.\"")
                .contains(">Tage<", ">Stunden<", ">Minuten<", ">Sekunden<")
                .contains("data-einheit=\"sekunden\">–</span>")
                .doesNotContain("gast-countdown-fertig");
        Matcher skript = Pattern.compile("<script src=\"(/produktion/js/countdown-[0-9a-f]{32}\\.js)\" defer>")
                .matcher(html);
        assertThat(skript.find()).as("countdown.js mit Hash").isTrue();

        HttpResponse<String> js = getRoh(skript.group(1));
        assertThat(js.statusCode()).isEqualTo(200);
        assertThat(js.headers().firstValue("Cache-Control").orElseThrow()).contains("max-age=31536000");
        assertThat(js.body()).contains("data", "prefers-reduced-motion");

        String englisch = get("/", "Cookie", "sprache=en").body();
        assertThat(englisch)
                .contains("Saturday 7 August 2027")
                .contains(">Days<", ">Seconds<")
                .contains("data-text-heute=\"Today is our big day!\"");
    }

    @Test
    void datumInAllenVierSprachen() throws Exception {
        uhr.stelle("2026-12-12T10:00:00Z");

        assertThat(get("/", "Cookie", "sprache=de").body()).contains(">Samstag, 7. August 2027</time>",
                ogBeschreibung("Wir heiraten am Samstag, 7. August 2027."));
        assertThat(get("/", "Cookie", "sprache=fr").body()).contains(">samedi 7 août 2027</time>", ">Jours<",
                ogBeschreibung("Nous nous marions le samedi 7 août 2027."));
        assertThat(get("/", "Cookie", "sprache=it").body()).contains(">sabato 7 agosto 2027</time>", ">Giorni<",
                ogBeschreibung("Ci sposiamo sabato 7 agosto 2027."));
        assertThat(get("/", "Cookie", "sprache=en").body()).contains(">Saturday 7 August 2027</time>",
                ogBeschreibung("We’re getting married on Saturday 7 August 2027."));
    }

    @Test
    void countdownAmTagZeigtTextServerseitig() throws Exception {
        // 00:30 in Zuerich am Hochzeitstag
        uhr.stelle("2027-08-06T22:30:00Z");

        String html = get("/", "Cookie", "sprache=de").body();
        assertThat(html)
                .contains(">Heute ist unser grosser Tag!</p>")
                .contains("Samstag, 7. August 2027")
                // Skript bleibt aktiv, damit um Mitternacht auf den Danach-Text gewechselt wird.
                .contains("data-ende=\"2027-08-08T00:00+02:00\"")
                .contains("data-text-danach=\"Wir haben Ja gesagt.\"")
                .contains("/produktion/js/countdown-")
                .doesNotContain("data-ziel=", "class=\"gast-countdown\"");

        assertThat(get("/", "Cookie", "sprache=it").body())
                .contains(">Oggi è il nostro grande giorno!</p>");
    }

    @Test
    void countdownDanachZeigtTextServerseitig() throws Exception {
        // 00:00 in Zuerich nach dem Hochzeitstag
        uhr.stelle("2027-08-07T22:00:00Z");

        assertThat(get("/", "Cookie", "sprache=de").body())
                .contains("<p class=\"gast-countdown-fertig\">Wir haben Ja gesagt.</p>")
                .contains("<meta name=\"description\" content=\"Wir haben Ja gesagt.\">")
                .contains(ogBeschreibung("Wir haben Ja gesagt."))
                .contains("<meta property=\"og:title\" content=\"Jana &amp; Claudio – Wir heiraten\">")
                .doesNotContain("id=\"countdown\"", "/js/countdown", "Heute ist unser grosser Tag!", "Wir heiraten am");
        assertThat(get("/", "Cookie", "sprache=fr").body())
                .contains("<p class=\"gast-countdown-fertig\">Nous nous sommes dit oui.</p>")
                .contains(ogBeschreibung("Nous nous sommes dit oui."));
    }

    // ------------------------------------------------------------- Assets

    @Test
    void assetsMitHashUndLangemCache() throws Exception {
        String html = get("/").body();
        Matcher css = GUEST_CSS.matcher(html);
        assertThat(css.find()).isTrue();

        HttpResponse<String> asset = getRoh(css.group());
        assertThat(asset.statusCode()).isEqualTo(200);
        assertThat(asset.headers().firstValue("Cache-Control").orElseThrow())
                .contains("max-age=31536000")
                .contains("public");
    }

    @Test
    void startfotoMitHashUndLangemCache() throws Exception {
        Matcher foto = Pattern.compile("src=\"(/produktion/img/jana-claudio-[0-9a-f]{32}\\.jpg)\"")
                .matcher(get("/").body());
        assertThat(foto.find()).as("Startfoto mit Hash").isTrue();

        HttpResponse<String> bild = getRoh(foto.group(1));
        assertThat(bild.statusCode()).isEqualTo(200);
        assertThat(bild.headers().firstValue("Cache-Control").orElseThrow()).contains("max-age=31536000");
    }

    @Test
    void schriftenImThemeVersioniertUndAusgeliefert() throws Exception {
        Matcher theme = Pattern.compile("/produktion/css/theme-guest-[0-9a-f]{32}\\.css").matcher(get("/").body());
        assertThat(theme.find()).isTrue();
        String css = getRoh(theme.group()).body();

        // CssLinkResourceTransformer schreibt url(...) auf die versionierte Adresse unter dem Kontextpfad um.
        Matcher schrift = Pattern.compile(
                        "url\\(\"?(/produktion/vendor/fonts/cormorant-garamond-latin-400-normal-[0-9a-f]{32}\\.woff2)")
                .matcher(css);
        assertThat(schrift.find()).as(css.substring(0, Math.min(css.length(), 800))).isTrue();
        assertThat(css).doesNotContain("http://", "https://");
        Matcher urls = Pattern.compile("url\\(\"?([^\")]+)").matcher(css);
        while (urls.find()) {
            assertThat(urls.group(1)).matches("/produktion/(vendor/fonts|img)/[^/]+-[0-9a-f]{32}\\.[a-z0-9]+");
        }

        HttpResponse<String> font = getRoh(schrift.group(1));
        assertThat(font.statusCode()).isEqualTo(200);
        assertThat(font.headers().firstValue("Cache-Control").orElseThrow()).contains("max-age=31536000");
    }

    // --------------------------------------------------------------- Hilfen

    /** Alle link/script/img-Ziele zeigen auf die eigene Origin unter dem Kontextpfad. */
    private static void nurEigeneOrigin(String html) {
        assertThat(html).doesNotContainPattern("(?i)(src|href)=\"(https?:)?//");
        Matcher ziele = Pattern.compile("<(?:link|script)[^>]*?(?:src|href)=\"([^\"]+)\"").matcher(html);
        int anzahl = 0;
        while (ziele.find()) {
            assertThat(ziele.group(1)).startsWith(KONTEXT + "/");
            anzahl++;
        }
        assertThat(anzahl).isGreaterThanOrEqualTo(4);
    }

    /**
     * Keine Exception, kein Stacktrace, keine internen Pfade. Die aufgerufene Adresse darf nur
     * in den Links des Sprachumschalters stehen (Wechsel bleibt auf derselben Seite).
     */
    private static void ohneTechnischeDetails(String html) {
        assertThat(html).doesNotContain("Exception", "trace", "Whitelabel", "/error", "java", "\\");
        assertThat(html).doesNotContainPattern("\\bat [a-z]+\\.[a-z]+\\.");
        String ohneUmschalter = html.replaceAll("href=\"/produktion/test/[a-z]+\\?lang=[a-z]{2}\"", "");
        assertThat(ohneUmschalter).doesNotContain("/test/");
    }

    private static String ogBeschreibung(String text) {
        return "<meta property=\"og:description\" content=\"" + text + "\">";
    }

    private static String aktivePille(String html) {
        Matcher m = Pattern.compile("<a[^>]*aria-pressed=\"true\"[^>]*>([A-Z]{2})</a>").matcher(html);
        assertThat(m.find()).as("aktive Sprachpille").isTrue();
        String code = m.group(1);
        assertThat(m.find()).as("genau eine aktive Pille").isFalse();
        return code;
    }

    private HttpResponse<String> get(String pfad, String... header) throws IOException, InterruptedException {
        return getRoh(KONTEXT + pfad, header);
    }

    private HttpResponse<String> getRoh(String pfad, String... header) throws IOException, InterruptedException {
        HttpRequest.Builder anfrage = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + pfad))
                .header("Accept", "text/html,*/*");
        for (int i = 0; i < header.length; i += 2) {
            anfrage.header(header[i], header[i + 1]);
        }
        return client.send(anfrage.GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String pfad) {
        return URI.create("http://127.0.0.1:" + port + KONTEXT + pfad);
    }
}
