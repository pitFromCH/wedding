package ch.janaclaudio.hochzeit.common;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;

/**
 * Vorschau-Betrieb: Kontextpfad {@code /produktion} mit aktivem Vorschau-Gate (Story 1.5).
 * Teilt den Kontext mit {@link VorschauIT} und {@link HeaderIT}.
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
class KontextpfadProduktionIT extends KontextpfadPruefung {

    @Override
    String kontext() {
        return "/produktion";
    }

    @Override
    boolean gateAktiv() {
        return true;
    }
}
