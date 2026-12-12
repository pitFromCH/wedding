package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;

/** Reine Hilfsfunktionen der Sprachwahl (Story 1.3). */
class SprachKonfigurationTest {

    @Test
    void cookiePfadOhneKontextIstWurzel() {
        assertThat(SprachKonfiguration.cookiePfad("/")).isEqualTo("/");
        assertThat(SprachKonfiguration.cookiePfad("")).isEqualTo("/");
        assertThat(SprachKonfiguration.cookiePfad(null)).isEqualTo("/");
    }

    @Test
    void cookiePfadWirdNormalisiert() {
        assertThat(SprachKonfiguration.cookiePfad("produktion/")).isEqualTo("/produktion");
        assertThat(SprachKonfiguration.cookiePfad("/produktion")).isEqualTo("/produktion");
    }

    @Test
    void browserspracheNachGewichtung() {
        assertThat(SprachKonfiguration.browserSprache("fr-CH,fr;q=0.9")).isEqualTo(Locale.of("fr"));
        assertThat(SprachKonfiguration.browserSprache("es,it;q=0.8,en;q=0.9")).isEqualTo(Locale.of("en"));
    }

    @Test
    void leerSternUnbekanntOderUnparsebarErgibtDeutsch() {
        for (String header : new String[] {null, "", "  ", "*", "es", "fr;q=0", ";;;q=x", "de_CH@@"}) {
            assertThat(SprachKonfiguration.browserSprache(header)).as(header).isEqualTo(Locale.of("de"));
        }
    }
}
