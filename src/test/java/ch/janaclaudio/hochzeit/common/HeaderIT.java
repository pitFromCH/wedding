package ch.janaclaudio.hochzeit.common;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.junit.jupiter.api.Test;

/**
 * Security-Header auf jeder Antwort (Story 1.5): Seite, Fehlerseite, Asset und Gate-Redirect
 * tragen CSP, {@code nosniff} und {@code Referrer-Policy} genau einmal; kein {@code Server}, kein
 * HSTS (auch nicht hinter HTTPS); dynamische Seiten {@code no-store}, Assets 365 Tage.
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
class HeaderIT {

    private static final String CSP = "default-src 'self'; img-src 'self' data:; object-src 'none'; "
            + "base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    @Value("${local.server.port}")
    private int port;

    @Test
    void headerAufAllenAntwortarten() throws Exception {
        Browser ohneCookie = Browser.http(port, "/produktion");
        HttpResponse<String> gate = ohneCookie.get("/admin");
        HttpResponse<String> vorschau = ohneCookie.get("/vorschau");
        Matcher css = Pattern.compile("/produktion/css/guest-[0-9a-f]{32}\\.css").matcher(vorschau.body());
        assertThat(css.find()).isTrue();

        Browser browser = Browser.http(port, "/produktion");
        HttpResponse<String> seite = browser.get("/vorschau");
        browser.post("/vorschau", Map.of("passwort", GateTestKontext.PASSWORT, "_csrf", csrf(seite)));

        Map<String, HttpResponse<String>> antworten = new LinkedHashMap<>();
        antworten.put("Gate-Redirect", gate);
        antworten.put("Vorschau-Seite", vorschau);
        antworten.put("Seite", browser.get("/datenschutz"));
        antworten.put("Fehlerseite", browser.get("/gibtsnicht"));
        antworten.put("Login-Redirect", browser.get("/admin"));
        antworten.put("Asset", Browser.http(port, "").get(css.group()));
        antworten.put("Hinter HTTPS", browser.get("/impressum", "X-Forwarded-Proto", "https"));

        assertThat(antworten.get("Seite").statusCode()).isEqualTo(200);
        assertThat(antworten.get("Fehlerseite").statusCode()).isEqualTo(404);
        assertThat(antworten.get("Asset").statusCode()).isEqualTo(200);
        assertThat(antworten.get("Hinter HTTPS").statusCode()).isEqualTo(200);

        for (Map.Entry<String, HttpResponse<String>> eintrag : antworten.entrySet()) {
            var header = eintrag.getValue().headers();
            String art = eintrag.getKey();
            assertThat(header.allValues("Content-Security-Policy")).as(art).containsExactly(CSP);
            assertThat(header.allValues("X-Content-Type-Options")).as(art).containsExactly("nosniff");
            assertThat(header.allValues("Referrer-Policy")).as(art).containsExactly("strict-origin-when-cross-origin");
            assertThat(header.firstValue("Server")).as(art).isEmpty();
            assertThat(header.firstValue("Strict-Transport-Security")).as(art).isEmpty();
            String cache = header.firstValue("Cache-Control").orElse("");
            if (art.equals("Asset")) {
                assertThat(cache).as(art).contains("max-age=31536000").contains("public").doesNotContain("no-store");
            } else {
                assertThat(cache).as(art).contains("no-store");
            }
        }
    }
}
