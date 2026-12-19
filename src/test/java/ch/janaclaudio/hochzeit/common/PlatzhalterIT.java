package ch.janaclaudio.hochzeit.common;

import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;

/**
 * Platzhalter unter {@code /} neben der App unter {@code /produktion} mit aktivem Gate
 * (Story 1.6, I/O-Matrix Zeilen 1-6). Teilt den Kontext mit {@link VorschauIT}.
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
class PlatzhalterIT {

    @Value("${local.server.port}")
    private int port;

    private Browser wurzel() {
        return Browser.http(port, "");
    }

    private static String index() throws Exception {
        return Files.readString(Path.of("platzhalter", "index.html"));
    }

    private static void platzhalterHeader(HttpResponse<?> antwort, String cache) {
        var header = antwort.headers();
        assertThat(header.allValues("X-Content-Type-Options")).containsExactly("nosniff");
        assertThat(header.allValues("Referrer-Policy")).containsExactly("strict-origin-when-cross-origin");
        assertThat(header.allValues("Cache-Control")).containsExactly(cache);
        assertThat(header.firstValue("Server")).isEmpty();
        assertThat(header.firstValue("Strict-Transport-Security")).isEmpty();
        assertThat(header.firstValue("Content-Security-Policy")).as("bewusst keine CSP").isEmpty();
        assertThat(header.allValues("Set-Cookie")).as("keine Session, kein Cookie").isEmpty();
    }

    private void istPlatzhalter(String pfad) throws Exception {
        HttpResponse<String> antwort = wurzel().get(pfad);

        assertThat(antwort.statusCode()).as(pfad).isEqualTo(200);
        assertThat(antwort.headers().firstValue("Content-Type")).as(pfad).hasValue("text/html;charset=UTF-8");
        assertThat(antwort.body()).as(pfad).isEqualTo(index());
        platzhalterHeader(antwort, "no-cache");
    }

    @Test
    void startseiteIstDerPlatzhalter() throws Exception {
        istPlatzhalter("/");
        istPlatzhalter("/index.html");
    }

    @Test
    void bildMitSiebenTagenCache() throws Exception {
        HttpResponse<byte[]> antwort = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/img/jana-claudio.jpg")).build(),
                HttpResponse.BodyHandlers.ofByteArray());

        assertThat(antwort.statusCode()).isEqualTo(200);
        assertThat(antwort.headers().firstValue("Content-Type")).hasValue("image/jpeg");
        assertThat(antwort.body()).isEqualTo(Files.readAllBytes(Path.of("platzhalter", "img", "jana-claudio.jpg")));
        platzhalterHeader(antwort, "max-age=604800");
    }

    @Test
    void unbekanntesAusserhalbDerAppIstDerPlatzhalter() throws Exception {
        istPlatzhalter("/irgendwas/tief");
        istPlatzhalter("/produktionX");
        istPlatzhalter("/produktionX/login");
        istPlatzhalter("/vorschau");
        istPlatzhalter("/login");
    }

    @Test
    void appBleibtUnterProduktion() throws Exception {
        HttpResponse<String> app = wurzel().get("/produktion/");
        assertThat(app.statusCode()).isEqualTo(302);
        assertThat(ort(app)).isEqualTo("/produktion/vorschau");

        HttpResponse<String> vorschau = wurzel().get("/produktion/vorschau");
        assertThat(vorschau.statusCode()).isEqualTo(200);
        assertThat(vorschau.body()).contains("Vorschau-Passwort").isNotEqualTo(index());
        assertThat(vorschau.headers().firstValue("Content-Security-Policy")).isPresent();

        HttpResponse<String> fehlt = wurzel().get("/produktion/img/gibtsnicht.jpg");
        assertThat(fehlt.statusCode()).as("App-404, kein Platzhalter-Fallback").isEqualTo(404);
    }

    @Test
    void andereMethodenGeben405OhneDetails() throws Exception {
        for (String pfad : new String[] {"/", "/irgendwas"}) {
            HttpResponse<String> antwort = wurzel().post(pfad, Map.of("x", "y"));

            assertThat(antwort.statusCode()).as(pfad).isEqualTo(405);
            assertThat(antwort.body()).as(pfad).isEmpty();
            assertThat(antwort.headers().firstValue("Server")).as(pfad).isEmpty();
            assertThat(antwort.headers().allValues("Set-Cookie")).as(pfad).isEmpty();
        }
        HttpResponse<String> put = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/"))
                        .PUT(HttpRequest.BodyPublishers.ofString("x")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(put.statusCode()).isEqualTo(405);
        assertThat(put.body()).doesNotContainIgnoringCase("tomcat").doesNotContain("Exception");
    }

    @Test
    void headWieGetOhneBody() throws Exception {
        HttpResponse<String> antwort = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/"))
                        .method("HEAD", HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(antwort.statusCode()).isEqualTo(200);
        assertThat(antwort.body()).isEmpty();
        platzhalterHeader(antwort, "no-cache");
    }
}
