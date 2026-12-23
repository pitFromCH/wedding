package ch.janaclaudio.hochzeit.versand.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/**
 * Zeitfenster fuer „Passwort vergessen“ (Story 3.5) und Drosselung der Massenlaeufe (Story 3.6): Vorgaben und
 * Mindestwerte beim Binden, geschaetzte Dauer daraus.
 */
class VersandEigenschaftenTest {

    private static final String FENSTER = "app.versand.passwort-vergessen-fenster";

    private static VersandEigenschaften.Takt takt(Map<String, String> werte) {
        return new Binder(new MapConfigurationPropertySource(werte))
                .bindOrCreate("app", VersandEigenschaften.class).versand();
    }

    private static Duration fenster(Map<String, String> werte) {
        return takt(werte).passwortVergessenFenster();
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

    @Test
    void vorgabenFuerMassenlaeufe() {
        VersandEigenschaften.Takt vorgabe = takt(Map.of());
        assertThat(vorgabe.etappe()).isEqualTo(50);
        assertThat(vorgabe.pause()).isEqualTo(Duration.ofMinutes(1));
        assertThat(vorgabe.tageskontingent()).isEqualTo(500);

        assertThat(takt(Map.of("app.versand.etappe", "", "app.versand.pause", "", "app.versand.tageskontingent", "")))
                .as("leer wie nicht gesetzt").isEqualTo(vorgabe);

        VersandEigenschaften.Takt eigene = takt(Map.of("app.versand.etappe", "1", "app.versand.pause", "PT1S",
                "app.versand.tageskontingent", "1"));
        assertThat(eigene.etappe()).isEqualTo(1);
        assertThat(eigene.pause()).isEqualTo(Duration.ofSeconds(1));
        assertThat(eigene.tageskontingent()).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({"etappe,0,ETAPPE", "etappe,-1,ETAPPE", "tageskontingent,0,TAGESKONTINGENT",
            "pause,PT0S,PAUSE", "pause,-PT1M,PAUSE", "pause,1,PAUSE"})
    void ungueltigeWerteBrechenMitKlarerMeldungAb(String name, String wert, String variable) {
        assertThatThrownBy(() -> takt(Map.of("app.versand." + name, wert)))
                .rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_VERSAND_" + variable)
                .hasMessageContaining("mindestens 1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"fuenfzig", "1.5"})
    void keineZahlBrichtAb(String wert) {
        assertThatThrownBy(() -> takt(Map.of("app.versand.etappe", wert))).hasMessageContaining("app.versand");
    }

    /** Pausen zwischen den Etappen plus 1 s pro Mail, auf Minuten aufgerundet. */
    @ParameterizedTest
    @CsvSource({"0,0,0", "1,1,1", "50,1,1", "51,2,2", "60,2,2", "61,2,3", "70,2,3", "500,10,18"})
    void planMitVorgaben(int empfaenger, int etappen, long minuten) {
        VersandPlan plan = VersandPlan.fuer(empfaenger, takt(Map.of()), 0);
        assertThat(plan.etappen()).isEqualTo(etappen);
        assertThat(plan.minuten()).isEqualTo(minuten);
        assertThat(plan.restAnFolgetagen()).isFalse();
    }

    @Test
    void restGehtAnDenFolgetagenHinausWennDasKontingentNichtReicht() {
        VersandEigenschaften.Takt takt = takt(Map.of());
        assertThat(VersandPlan.fuer(70, takt, 430).restAnFolgetagen()).isFalse();
        assertThat(VersandPlan.fuer(70, takt, 431).restAnFolgetagen()).isTrue();
        assertThat(VersandPlan.fuer(1, takt, 600).restAnFolgetagen()).isTrue();
        assertThat(VersandPlan.fuer(0, takt, 600).restAnFolgetagen()).isFalse();
    }
}
