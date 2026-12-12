package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Pfad fuer die Umschalter-Links: nie host-relativ ({@code //host}, {@code /\host}). */
class SeitenModellTest {

    @Test
    void kontextpfadWirdEntfernt() {
        assertThat(SeitenModell.pfadOhneKontext("/produktion/datenschutz", "/produktion")).isEqualTo("/datenschutz");
        assertThat(SeitenModell.pfadOhneKontext("/produktion", "/produktion")).isEqualTo("/");
        assertThat(SeitenModell.pfadOhneKontext("/impressum", "")).isEqualTo("/impressum");
    }

    @Test
    void hostRelativeAdressenWerdenGefaltet() {
        assertThat(SeitenModell.pfadOhneKontext("//a", "")).isEqualTo("/a");
        assertThat(SeitenModell.pfadOhneKontext("/\\a", "")).isEqualTo("/a");
        assertThat(SeitenModell.pfadOhneKontext("/produktion//evil.example/x", "/produktion"))
                .isEqualTo("/evil.example/x");
    }

    @Test
    void nullErgibtWurzel() {
        assertThat(SeitenModell.pfadOhneKontext(null, "/produktion")).isEqualTo("/");
        assertThat(SeitenModell.pfadOhneKontext(null, null)).isEqualTo("/");
    }
}
