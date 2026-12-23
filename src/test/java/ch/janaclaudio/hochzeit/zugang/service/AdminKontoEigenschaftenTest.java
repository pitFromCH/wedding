package ch.janaclaudio.hochzeit.zugang.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Erkennt das Admin-Konto aus der Konfiguration, das nie dauerhaft gesperrt wird (Story 3.4). */
class AdminKontoEigenschaftenTest {

    @Test
    void erkenntAdminKontoAuchBeiNichtNormalisierterKonfiguration() {
        assertThat(istAdmin(" Admin@Example.CH ", "admin@example.ch")).isTrue();
        assertThat(istAdmin(" Admin@Example.CH ", "anna@example.ch")).isFalse();
        assertThat(istAdmin("", "admin@example.ch")).isFalse();
        assertThat(istAdmin("", "")).isFalse();
        assertThat(istAdmin(null, "admin@example.ch")).isFalse();
    }

    private static boolean istAdmin(String konfiguriert, String kontoEmail) {
        return new AdminKontoAnlage.Eigenschaften(konfiguriert, "x").istAdminKonto(kontoEmail);
    }
}
