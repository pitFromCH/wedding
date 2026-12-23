package ch.janaclaudio.hochzeit.versand.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/** Zeitfenster fuer „Passwort vergessen“ (Story 3.5): Vorgabe und Mindestwert beim Binden. */
class VersandEigenschaftenTest {

    private static final String FENSTER = "app.versand.passwort-vergessen-fenster";

    private static Duration fenster(Map<String, String> werte) {
        return new Binder(new MapConfigurationPropertySource(werte))
                .bindOrCreate("app", VersandEigenschaften.class).versand().passwortVergessenFenster();
    }

    @Test
    void vorgabeUndMindestwert() {
        assertThat(fenster(Map.of())).isEqualTo(Duration.ofMinutes(15));
        assertThat(fenster(Map.of(FENSTER, "PT1M"))).isEqualTo(Duration.ofMinutes(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PT0S", "-PT15M", "15", "PT59S"})
    void zuKurzesFensterBrichtMitKlarerMeldungAb(String wert) {
        assertThatThrownBy(() -> fenster(Map.of(FENSTER, wert)))
                .rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(FENSTER)
                .hasMessageContaining("mindestens 1 Minute");
    }
}
