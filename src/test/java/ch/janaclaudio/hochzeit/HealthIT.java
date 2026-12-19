package ch.janaclaudio.hochzeit;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * Health laeuft nur auf dem separaten Management-Port, ohne Details und ohne Kontextpfad;
 * auf dem App-Port existiert {@code /actuator/health} nicht (Story 1.2). Gestartet mit dem
 * Vorschau-Kontextpfad {@code /produktion}: der Docker-Healthcheck bleibt unveraendert;
 * {@code /actuator/health} ausserhalb des Kontextpfads ist der Platzhalter (Story 1.6).
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {"management.server.port=0", "server.servlet.context-path=/produktion"})
@Import(HealthIT.Datenbank.class)
class HealthIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class Datenbank {

        @Bean
        @ServiceConnection
        MariaDBContainer datenbank() {
            return new MariaDBContainer("mariadb:10.11");
        }
    }

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int appPort;

    @Value("${local.management.port}")
    private int managementPort;

    @Test
    void healthAufManagementPortIstUpOhneDetails() throws Exception {
        HttpResponse<String> antwort = get(managementPort, "/actuator/health");

        assertThat(antwort.statusCode()).isEqualTo(200);
        assertThat(antwort.body()).contains("\"status\":\"UP\"").doesNotContain("components", "details");
    }

    @Test
    void managementPortExponiertNurHealth() throws Exception {
        assertThat(get(managementPort, "/actuator/env").statusCode()).isEqualTo(404);
        assertThat(get(managementPort, "/actuator/info").statusCode()).isEqualTo(404);
    }

    @Test
    void healthAufAppPortGibtEs404() throws Exception {
        assertThat(appPort).isNotEqualTo(managementPort);
        assertThat(get(appPort, "/produktion/actuator/health").statusCode()).isEqualTo(404);
        // Ausserhalb des Kontextpfads antwortet der Platzhalter (Story 1.6), nie Health.
        HttpResponse<String> wurzel = get(appPort, "/actuator/health");
        assertThat(wurzel.statusCode()).isEqualTo(200);
        assertThat(wurzel.headers().firstValue("Content-Type")).hasValue("text/html;charset=UTF-8");
        assertThat(wurzel.body()).doesNotContain("\"status\"");
    }

    private HttpResponse<String> get(int port, String pfad) throws IOException, InterruptedException {
        HttpRequest anfrage = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + pfad)).GET().build();
        return client.send(anfrage, HttpResponse.BodyHandlers.ofString());
    }
}
