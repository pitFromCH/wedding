package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;

/**
 * Nach dem Go-live: Kontextpfad {@code /} und Vorschau-Gate aus, ohne Code-Aenderung (Story 1.5).
 * Der Platzhalter-Kontext aus Story 1.6 existiert dann nicht; Unbekanntes ist die 404 der App.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/",
                GateTestKontext.ADMIN_EMAIL_PROPERTY,
                GateTestKontext.ADMIN_PASSWORT_PROPERTY})
@Import(GateTestKontext.Datenbank.class)
class KontextpfadWurzelIT extends KontextpfadPruefung {

    @Override
    String kontext() {
        return "";
    }

    @Override
    boolean gateAktiv() {
        return false;
    }

    @Autowired
    private ApplicationContext anwendung;

    @Test
    void ohnePlatzhalterUnbekanntesIst404DerApp() throws Exception {
        assertThat(anwendung.getBeanNamesForType(PlatzhalterKonfiguration.class)).isEmpty();

        HttpResponse<String> antwort = browser().get("/irgendwas");
        assertThat(antwort.statusCode()).isEqualTo(404);
        assertThat(antwort.headers().firstValue("Content-Security-Policy")).as("Fehlerseite der App").isPresent();
        assertThat(antwort.body()).isNotEqualTo(Files.readString(Path.of("platzhalter", "index.html")))
                .doesNotContain("fonts.googleapis.com");

        HttpResponse<String> start = browser().get("/");
        assertThat(start.statusCode()).isEqualTo(200);
        assertThat(start.body()).doesNotContain("fonts.googleapis.com");
    }
}
