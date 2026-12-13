package ch.janaclaudio.hochzeit.common;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;

/**
 * Nach dem Go-live: Kontextpfad {@code /} und Vorschau-Gate aus, ohne Code-Aenderung (Story 1.5).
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
}
