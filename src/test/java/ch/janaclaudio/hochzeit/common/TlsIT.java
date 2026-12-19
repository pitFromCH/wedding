package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;

/**
 * HTTPS direkt in der App aus PEM-Dateien (Story 1.5, Test-Zertifikat fuer localhost und
 * 127.0.0.1 unter {@code src/test/resources/tls}): der App-Port spricht nur HTTPS, Health
 * bleibt auf dem internen Management-Port per HTTP (Docker-Healthcheck). Der Platzhalter unter
 * {@code /} (Story 1.6) laeuft ueber denselben TLS-Connector.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                "app.tls.aktiv=true",
                "app.tls.ordner=src/test/resources/tls",
                GateTestKontext.MANAGEMENT_PORT})
@Import(GateTestKontext.Datenbank.class)
class TlsIT {

    @Value("${local.server.port}")
    private int port;

    @Value("${local.management.port}")
    private int managementPort;

    @Test
    void appPortSprichtHttps() throws Exception {
        HttpClient client = HttpClient.newBuilder().sslContext(vertrautTestzertifikat()).build();
        HttpResponse<String> antwort = client.send(
                HttpRequest.newBuilder(URI.create("https://127.0.0.1:" + port + "/produktion/login")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(antwort.statusCode()).isEqualTo(200);
        assertThat(antwort.body()).contains("action=\"/produktion/login\"");
        assertThat(antwort.headers().firstValue("Strict-Transport-Security")).isEmpty();
    }

    @Test
    void platzhalterUnterWurzelPerHttps() throws Exception {
        HttpClient client = HttpClient.newBuilder().sslContext(vertrautTestzertifikat()).build();
        HttpResponse<String> antwort = client.send(
                HttpRequest.newBuilder(URI.create("https://127.0.0.1:" + port + "/")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(antwort.statusCode()).isEqualTo(200);
        assertThat(antwort.body()).isEqualTo(Files.readString(Path.of("platzhalter", "index.html")));
        assertThat(antwort.headers().firstValue("Strict-Transport-Security")).isEmpty();
    }

    @Test
    void appPortSprichtKeinHttp() {
        int status;
        try {
            status = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/produktion/login")).build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode();
        } catch (IOException | InterruptedException e) {
            status = -1;
        }
        assertThat(status).as("HTTP auf dem TLS-Port").isNotEqualTo(200);
    }

    @Test
    void healthBleibtHttpAufDemManagementPort() throws Exception {
        HttpResponse<String> antwort = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + managementPort + "/actuator/health")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(antwort.statusCode()).isEqualTo(200);
    }

    private static SSLContext vertrautTestzertifikat() throws Exception {
        Certificate zertifikat;
        try (InputStream pem = Files.newInputStream(TlsKonfigurationTest.TEST_PEM.resolve("fullchain.pem"))) {
            zertifikat = CertificateFactory.getInstance("X.509").generateCertificate(pem);
        }
        KeyStore vertraut = KeyStore.getInstance(KeyStore.getDefaultType());
        vertraut.load(null, null);
        vertraut.setCertificateEntry("test", zertifikat);
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(vertraut);
        SSLContext ssl = SSLContext.getInstance("TLS");
        ssl.init(null, tmf.getTrustManagers(), null);
        return ssl;
    }
}
