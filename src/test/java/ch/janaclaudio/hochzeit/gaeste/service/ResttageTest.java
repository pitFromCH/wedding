package ch.janaclaudio.hochzeit.gaeste.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Resttage fuer „Link offen · n T.“ (Story 3.1): {@code ceil((gueltigBis - jetzt) / 1 Tag)}. */
class ResttageTest {

    private static final Instant JETZT = Instant.parse("2026-12-21T10:00:00Z");

    @Test
    void direktNachDemSendenVierzehn() {
        assertThat(Resttage.bis(JETZT.plus(Duration.ofDays(14)), JETZT)).isEqualTo(14);
    }

    @Test
    void angebrochenerTagZaehltVoll() {
        assertThat(Resttage.bis(JETZT.plus(Duration.ofDays(13)).plusSeconds(1), JETZT)).isEqualTo(14);
        assertThat(Resttage.bis(JETZT.plus(Duration.ofDays(13)), JETZT)).isEqualTo(13);
        assertThat(Resttage.bis(JETZT.plusSeconds(1), JETZT)).isEqualTo(1);
        assertThat(Resttage.bis(JETZT.plusMillis(500), JETZT)).as("weniger als 1 s, noch verwendbar").isEqualTo(1);
    }

    @Test
    void abgelaufenNull() {
        assertThat(Resttage.bis(JETZT, JETZT)).isZero();
        assertThat(Resttage.bis(JETZT.minus(Duration.ofDays(1)), JETZT)).isZero();
    }
}
