package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * Platzhalter-Servlet (Story 1.6) gegen die echten Dateien aus {@code platzhalter/} (per
 * {@code pom.xml} unter {@code classpath:platzhalter/}): Datei, Fallback, {@code ..}, Methode, Header.
 */
class PlatzhalterServletTest {

    private final PlatzhalterServlet servlet = new PlatzhalterServlet();

    private static MockHttpServletResponse anfrage(String methode, String pfad) throws Exception {
        return anfrage(new PlatzhalterServlet(), methode, pfad);
    }

    private static MockHttpServletResponse anfrage(PlatzhalterServlet servlet, String methode, String pfad)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(methode, pfad);
        request.setServletPath(pfad);
        MockHttpServletResponse response = new MockHttpServletResponse();
        servlet.service(request, response);
        return response;
    }

    private static byte[] quelle(String datei) throws IOException {
        return Files.readAllBytes(Path.of("platzhalter", datei));
    }

    @Test
    void startseiteIstDerUnveraenderteIndex() throws Exception {
        MockHttpServletResponse antwort = anfrage("GET", "/");

        assertThat(antwort.getStatus()).isEqualTo(200);
        assertThat(antwort.getContentType()).isEqualTo("text/html;charset=UTF-8");
        assertThat(antwort.getContentAsByteArray()).isEqualTo(quelle("index.html"));
        assertThat(antwort.getContentLength()).isEqualTo(quelle("index.html").length);
        assertThat(antwort.getHeader("Cache-Control")).isEqualTo("no-cache");
        assertThat(antwort.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(antwort.getHeader("Referrer-Policy")).isEqualTo("strict-origin-when-cross-origin");
        assertThat(antwort.getHeader("Content-Security-Policy")).as("bewusst keine CSP").isNull();
        assertThat(antwort.getHeader("Server")).isNull();
        assertThat(antwort.getCookies()).isEmpty();
    }

    @Test
    void indexDirektWieStartseite() throws Exception {
        MockHttpServletResponse antwort = anfrage("GET", "/index.html");

        assertThat(antwort.getContentAsByteArray()).isEqualTo(quelle("index.html"));
        assertThat(antwort.getHeader("Cache-Control")).isEqualTo("no-cache");
    }

    @Test
    void bildMitSiebenTagenCache() throws Exception {
        MockHttpServletResponse antwort = anfrage("GET", "/img/jana-claudio.jpg");

        assertThat(antwort.getStatus()).isEqualTo(200);
        assertThat(antwort.getContentType()).isEqualTo("image/jpeg");
        assertThat(antwort.getContentAsByteArray()).isEqualTo(quelle("img/jana-claudio.jpg"));
        assertThat(antwort.getHeader("Cache-Control")).isEqualTo("max-age=604800");
        assertThat(antwort.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/irgendwas/tief", "/img", "/img/", "/img/gibtsnicht.jpg", "/../pom.xml",
            "/img/../index.html", "/img/./jana-claudio.jpg", "//img/jana-claudio.jpg", "/img\\jana-claudio.jpg",
            "/.hidden.html", "/nginx.conf", "/Dockerfile", "/wedding-platzhalter.tar", "/index.html.bak",
            "/ch/janaclaudio/hochzeit/WeddingApplication.class"})
    void unbekanntOderUnzulaessigGibtDenIndex(String pfad) throws Exception {
        MockHttpServletResponse antwort = anfrage("GET", pfad);

        assertThat(antwort.getStatus()).as(pfad).isEqualTo(200);
        assertThat(antwort.getContentType()).as(pfad).isEqualTo("text/html;charset=UTF-8");
        assertThat(antwort.getContentAsByteArray()).as(pfad).isEqualTo(quelle("index.html"));
        assertThat(antwort.getHeader("Cache-Control")).as(pfad).isEqualTo("no-cache");
    }

    @Test
    void headOhneBody() throws Exception {
        MockHttpServletResponse antwort = anfrage("HEAD", "/img/jana-claudio.jpg");

        assertThat(antwort.getStatus()).isEqualTo(200);
        assertThat(antwort.getContentType()).isEqualTo("image/jpeg");
        assertThat(antwort.getContentLength()).isEqualTo(quelle("img/jana-claudio.jpg").length);
        assertThat(antwort.getContentAsByteArray()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"POST", "PUT", "DELETE", "PATCH", "OPTIONS", "TRACE"})
    void andereMethodenGeben405OhneBody(String methode) throws Exception {
        MockHttpServletResponse antwort = anfrage(methode, "/");

        assertThat(antwort.getStatus()).as(methode).isEqualTo(405);
        assertThat(antwort.getHeader("Allow")).isEqualTo("GET, HEAD");
        assertThat(antwort.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(antwort.getContentAsByteArray()).isEmpty();
        assertThat(antwort.isCommitted()).as("festgeschrieben, keine Tomcat-Fehlerseite").isTrue();
    }

    @Test
    void normalisierungLaesstNurSaubereDateipfadeDurch() {
        assertThat(PlatzhalterServlet.normalisiert("/img/jana-claudio.jpg")).isEqualTo("/img/jana-claudio.jpg");
        assertThat(PlatzhalterServlet.normalisiert("/index.HTML")).isEqualTo("/index.HTML");
        assertThat(PlatzhalterServlet.normalisiert(null)).isNull();
        assertThat(PlatzhalterServlet.normalisiert("")).isNull();
        assertThat(PlatzhalterServlet.normalisiert("/")).isNull();
        assertThat(PlatzhalterServlet.normalisiert("img/x.jpg")).isNull();
        assertThat(PlatzhalterServlet.normalisiert("/../x.jpg")).isNull();
        assertThat(PlatzhalterServlet.normalisiert("/img/..")).isNull();
        assertThat(PlatzhalterServlet.normalisiert("/img/x")).isNull();
        assertThat(PlatzhalterServlet.normalisiert("/img.d/x")).isNull();
        assertThat(PlatzhalterServlet.normalisiert("/x.class")).isNull();
    }

    @Test
    void ohneIndexImClasspathKlarerFehler() throws Exception {
        try (URLClassLoader leer = new URLClassLoader(new URL[0], null)) {
            PlatzhalterServlet ohne = new PlatzhalterServlet(leer);
            assertThatThrownBy(() -> anfrage(ohne, "GET", "/"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("platzhalter/index.html");
        }
    }

    @Test
    void startBrichtOhneIndexAb() throws Exception {
        try (URLClassLoader leer = new URLClassLoader(new URL[0], null)) {
            assertThatThrownBy(() -> PlatzhalterKonfiguration.pruefeIndex(leer))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("classpath:platzhalter/index.html fehlt");
        }
        PlatzhalterKonfiguration.pruefeIndex(getClass().getClassLoader());
    }

    @Test
    void indexStammtAusDemPlatzhalterOrdner() throws Exception {
        try (InputStream ein = getClass().getClassLoader().getResourceAsStream("platzhalter/index.html")) {
            assertThat(ein).as("pom.xml uebernimmt platzhalter/ in den Classpath").isNotNull();
            assertThat(ein.readAllBytes()).isEqualTo(quelle("index.html"));
        }
        assertThat(servlet.finde("/").inhalt()).isEqualTo(quelle("index.html"));
    }

    @Test
    void kontextpfadEntscheidetUeberDenPlatzhalter() {
        assertThat(PlatzhalterKonfiguration.brauchtPlatzhalter("/produktion")).isTrue();
        assertThat(PlatzhalterKonfiguration.brauchtPlatzhalter("/produktion/")).isTrue();
        assertThat(PlatzhalterKonfiguration.brauchtPlatzhalter("/")).isFalse();
        assertThat(PlatzhalterKonfiguration.brauchtPlatzhalter(" / ")).isFalse();
        assertThat(PlatzhalterKonfiguration.brauchtPlatzhalter("")).isFalse();
        assertThat(PlatzhalterKonfiguration.brauchtPlatzhalter(null)).isFalse();
    }
}
