package ch.janaclaudio.hochzeit.common;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.gesetzteCookies;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static ch.janaclaudio.hochzeit.common.Browser.setCookie;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;

/**
 * Vorschau-Gate ueber HTTP unter {@code /produktion} (Story 1.5): I/O-Matrix der Spec,
 * Cookie-Attribute, Drosselung und Admin-Login hinter dem Gate.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                GateTestKontext.AKTIV,
                GateTestKontext.PASSWORT_PROPERTY,
                GateTestKontext.SCHLUESSEL_PROPERTY,
                GateTestKontext.ADMIN_EMAIL_PROPERTY,
                GateTestKontext.ADMIN_PASSWORT_PROPERTY,
                GateTestKontext.MANAGEMENT_PORT})
@Import(GateTestKontext.Datenbank.class)
@ExtendWith(OutputCaptureExtension.class)
class VorschauIT {

    private static final String KONTEXT = "/produktion";
    private static final String FALSCH = "Das Passwort stimmt nicht.";
    private static final String GESPERRT = "Zu viele Versuche. Bitte versucht es später nochmals.";

    @Value("${local.server.port}")
    private int port;

    @Value("${local.management.port}")
    private int managementPort;

    @Autowired
    private VorschauSperre sperre;

    @Autowired
    private VorschauCookie vorschauCookie;

    @BeforeEach
    void sperreLeeren() {
        sperre.zuruecksetzen();
    }

    private Browser browser() {
        return Browser.http(port, KONTEXT);
    }

    // ------------------------------------------------------------ Ohne Cookie

    @Test
    void ohneCookieZurVorschauMitGemerktemZiel() throws Exception {
        HttpResponse<String> antwort = browser().get("/admin?x=1");

        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/vorschau?ziel=%2Fadmin%3Fx%3D1");
        assertThat(antwort.headers().firstValue("Cache-Control")).hasValue("no-store");
        assertThat(gesetzteCookies(antwort, VorschauCookie.NAME)).isEmpty();

        // Startseite ohne Ziel, POST ohne Ziel
        assertThat(ort(browser().get("/"))).isEqualTo(KONTEXT + "/vorschau");
        assertThat(ort(browser().post("/login", Map.of("email", "x", "passwort", "y"))))
                .isEqualTo(KONTEXT + "/vorschau");
    }

    @Test
    void vorschauSeiteNurDeutschOhneUmschalterUndFooter() throws Exception {
        Browser browser = browser();
        browser.setzeCookie("sprache", "it");
        HttpResponse<String> seite = browser.get("/vorschau?ziel=%2Fadmin%3Fx%3D1&lang=fr", "Accept-Language", "fr");

        assertThat(seite.statusCode()).isEqualTo(200);
        assertThat(seite.body())
                .contains("<html lang=\"de-CH\">")
                .contains("<body class=\"gast\">")
                .contains("gast-login")
                .contains("<title>Vorschau · Jana &amp; Claudio</title>")
                .contains("for=\"passwort\">Vorschau-Passwort</label>")
                .contains("type=\"password\" id=\"passwort\" name=\"passwort\"")
                .contains("action=\"" + KONTEXT + "/vorschau\"")
                .contains("name=\"ziel\" value=\"/admin?x=1\"")
                .doesNotContain("gast-sprachen", "gast-fuss", "/datenschutz", "aria-invalid", "??", FALSCH);
        assertThat(csrf(seite)).isNotBlank();
        assertThat(gesetzteCookies(seite, "sprache")).as("?lang= setzt hier kein Cookie").isEmpty();
    }

    // ------------------------------------------------------------- Passwort

    @Test
    void richtigesPasswortSetztCookieUndLeitetZumZiel() throws Exception {
        Browser browser = browser();
        HttpResponse<String> seite = browser.get("/vorschau?ziel=%2Fadmin%3Fx%3D1");
        HttpResponse<String> antwort = browser.post("/vorschau",
                Map.of("passwort", GateTestKontext.PASSWORT, "ziel", "/admin?x=1", "_csrf", csrf(seite)));

        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/admin?x=1");
        assertThat(setCookie(antwort, VorschauCookie.NAME))
                .contains("HttpOnly")
                .contains("Secure")
                .contains("SameSite=Lax")
                .contains("Path=/produktion;")
                .contains("Max-Age=2592000");

        // Gate passiert: Spring Security schickt zum Login, nicht mehr zur Vorschau.
        HttpResponse<String> admin = browser.get("/admin");
        assertThat(admin.statusCode()).isEqualTo(302);
        assertThat(ort(admin)).endsWith(KONTEXT + "/login");

        // Mit gueltigem Cookie fuehrt die Vorschau-Seite direkt weiter.
        assertThat(ort(browser.get("/vorschau?ziel=%2Fimpressum"))).isEqualTo(KONTEXT + "/impressum");
    }

    @Test
    void adminLoginHinterDemGateWieOhne() throws Exception {
        Browser browser = browser();
        HttpResponse<String> vorschau = browser.get("/vorschau");
        browser.post("/vorschau", Map.of("passwort", GateTestKontext.PASSWORT, "_csrf", csrf(vorschau)));

        HttpResponse<String> seite = browser.get("/login");
        HttpResponse<String> login = browser.post("/login", Map.of("email", GateTestKontext.ADMIN_EMAIL,
                "passwort", GateTestKontext.ADMIN_PASSWORT, "_csrf", csrf(seite)));
        assertThat(ort(login)).isEqualTo(KONTEXT + "/admin");

        for (String pfad : new String[] {"/admin", "/admin/gaeste", "/admin/einstellungen"}) {
            HttpResponse<String> antwort = browser.get(pfad);
            assertThat(antwort.statusCode()).as(pfad).isEqualTo(200);
            assertThat(antwort.body()).as(pfad).contains("navbar-vertical", "aria-current=\"page\"");
        }
        HttpResponse<String> admin = browser.get("/admin");
        HttpResponse<String> logout = browser.post("/logout", Map.of("_csrf", csrf(admin)));
        assertThat(ort(logout)).isEqualTo(KONTEXT + "/login?abgemeldet");
        assertThat(browser.get("/login?abgemeldet").body()).contains("Ihr seid abgemeldet.");
        assertThat(browser.cookie(VorschauCookie.NAME)).as("Abmelden laesst das Vorschau-Cookie").isPresent();
    }

    @Test
    void falschesPasswortNeutralUndAbDemSechstenVersuchGesperrt(CapturedOutput ausgabe) throws Exception {
        Browser browser = browser();
        String token = csrf(browser.get("/vorschau"));

        for (int versuch = 1; versuch <= VorschauSperre.MAX_PRO_ADRESSE; versuch++) {
            HttpResponse<String> antwort = browser.post("/vorschau",
                    Map.of("passwort", "Falsch-" + versuch, "ziel", "/admin", "_csrf", token));
            assertThat(antwort.statusCode()).as("Versuch " + versuch).isEqualTo(200);
            assertThat(antwort.body()).as("Versuch " + versuch)
                    .contains(FALSCH)
                    .contains("aria-invalid=\"true\"")
                    .contains("name=\"ziel\" value=\"/admin\"")
                    .doesNotContain(GESPERRT);
            assertThat(gesetzteCookies(antwort, VorschauCookie.NAME)).isEmpty();
        }

        // Sechster Versuch: gesperrt, auch mit richtigem Passwort (wird nicht geprueft).
        HttpResponse<String> gesperrt = browser.post("/vorschau",
                Map.of("passwort", GateTestKontext.PASSWORT, "_csrf", token));
        assertThat(gesperrt.statusCode()).isEqualTo(429);
        assertThat(gesperrt.body()).contains(GESPERRT).doesNotContain(FALSCH);
        assertThat(gesetzteCookies(gesperrt, VorschauCookie.NAME)).isEmpty();

        assertThat(ausgabe.getAll()).doesNotContain(GateTestKontext.PASSWORT, GateTestKontext.SCHLUESSEL,
                "Falsch-1", "Falsch-5");
    }

    @Test
    void ohneCsrfGibt403() throws Exception {
        HttpResponse<String> antwort = browser().post("/vorschau", Map.of("passwort", GateTestKontext.PASSWORT));

        assertThat(antwort.statusCode()).isEqualTo(403);
        assertThat(gesetzteCookies(antwort, VorschauCookie.NAME)).isEmpty();
    }

    @Test
    void abgelaufeneSessionFuehrtZurueckZurVorschau() throws Exception {
        String altesToken = csrf(browser().get("/vorschau"));

        // Neuer Browser ohne Session-Cookie (abgelaufen), Formular mit dem alten Token absenden.
        HttpResponse<String> antwort = browser().post("/vorschau",
                Map.of("passwort", GateTestKontext.PASSWORT, "ziel", "/admin", "_csrf", altesToken));

        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/vorschau");
        assertThat(gesetzteCookies(antwort, VorschauCookie.NAME)).as("Passwort wurde nicht geprueft").isEmpty();
    }

    // ----------------------------------------------------- Ungueltiges Cookie

    @Test
    void manipuliertesOderAbgelaufenesCookieWieOhneUndGeloescht() throws Exception {
        String echt = vorschauCookie.signiere(Instant.now().plusSeconds(3600));
        String verlaengert = Instant.now().plusSeconds(999_999).getEpochSecond() + echt.substring(echt.indexOf('.'));
        String abgelaufen = vorschauCookie.signiere(Instant.now().minusSeconds(1));

        for (String wert : new String[] {verlaengert, abgelaufen, "kaputt"}) {
            Browser browser = browser();
            browser.setzeCookie(VorschauCookie.NAME, wert);
            HttpResponse<String> antwort = browser.get("/admin");

            assertThat(antwort.statusCode()).as(wert).isEqualTo(302);
            assertThat(ort(antwort)).as(wert).isEqualTo(KONTEXT + "/vorschau?ziel=%2Fadmin");
            assertThat(setCookie(antwort, VorschauCookie.NAME)).as(wert)
                    .startsWith(VorschauCookie.NAME + "=;")
                    .contains("Max-Age=0")
                    .contains("Path=/produktion");
        }

        Browser gueltig = browser();
        gueltig.setzeCookie(VorschauCookie.NAME, echt);
        assertThat(gueltig.get("/datenschutz").statusCode()).isEqualTo(200);
    }

    @Test
    void fremdesZielFuehrtZurStartseite() throws Exception {
        Browser browser = browser();
        String token = csrf(browser.get("/vorschau"));

        for (String ziel : new String[] {"//evil.ch", "https://evil.ch/x", "/\\evil.ch", "evil.ch"}) {
            sperre.zuruecksetzen();
            HttpResponse<String> antwort = browser.post("/vorschau",
                    Map.of("passwort", GateTestKontext.PASSWORT, "ziel", ziel, "_csrf", token));
            assertThat(antwort.statusCode()).as(ziel).isEqualTo(302);
            assertThat(ort(antwort)).as(ziel).isEqualTo(KONTEXT + "/");
        }
        assertThat(browser().get("/vorschau?ziel=%2F%2Fevil.ch").body()).contains("name=\"ziel\" value=\"/\"");
    }

    // ------------------------------------------------------ Ausnahmen vom Gate

    @Test
    void assetsOhneCookie() throws Exception {
        String html = browser().get("/vorschau").body();
        Matcher css = Pattern.compile("/produktion/css/guest-[0-9a-f]{32}\\.css").matcher(html);
        assertThat(css.find()).isTrue();

        HttpResponse<String> asset = Browser.http(port, "").get(css.group());
        assertThat(asset.statusCode()).isEqualTo(200);
        assertThat(asset.body()).contains(".gast-vorschau");
        assertThat(browser().get("/img/favicon.svg").statusCode()).isEqualTo(200);
    }

    @Test
    void healthAufDemManagementPortOhneGate() throws Exception {
        HttpResponse<String> antwort = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + managementPort + "/actuator/health")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(antwort.statusCode()).isEqualTo(200);
        assertThat(antwort.body()).contains("\"status\":\"UP\"");
    }
}
