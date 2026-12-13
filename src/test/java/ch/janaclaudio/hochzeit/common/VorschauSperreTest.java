package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/**
 * Drosselung der Vorschau-Logins (Story 1.5): pro Adresse, global, Ablauf, Pruefen und Zaehlen
 * atomar (auch parallel), WARN beim Beginn einer Sperre.
 */
@ExtendWith(OutputCaptureExtension.class)
class VorschauSperreTest {

    private static final String A = "192.0.2.1";
    private static final String B = "192.0.2.2";

    private final StellbareUhr uhr = new StellbareUhr(Instant.parse("2026-12-13T10:00:00Z"));
    private final VorschauSperre sperre = new VorschauSperre(uhr);

    @Test
    void proAdresseFuenfVersucheDannGesperrt(CapturedOutput ausgabe) {
        for (int i = 1; i <= VorschauSperre.MAX_PRO_ADRESSE; i++) {
            assertThat(sperre.versuch(A)).as("Versuch " + i).isTrue();
        }
        assertThat(sperre.versuch(A)).as("sechster Versuch").isFalse();
        assertThat(sperre.versuch(B)).as("andere Adresse").isTrue();
        assertThat(ausgabe.getAll()).contains("Vorschau-Login fuer eine Adresse gesperrt").doesNotContain(A);
    }

    @Test
    void parallelHoechstensFuenfVersuche() throws Exception {
        AtomicInteger erlaubt = new AtomicInteger();
        try (ExecutorService pool = Executors.newFixedThreadPool(16)) {
            List<Callable<Boolean>> aufgaben = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                aufgaben.add(() -> sperre.versuch(A));
            }
            for (Future<Boolean> f : pool.invokeAll(aufgaben)) {
                if (f.get()) {
                    erlaubt.incrementAndGet();
                }
            }
        }
        assertThat(erlaubt.get()).isEqualTo(VorschauSperre.MAX_PRO_ADRESSE);
    }

    @Test
    void sperreLaeuftNach15MinutenAb() {
        versuche(A, VorschauSperre.MAX_PRO_ADRESSE);
        uhr.weiter(Duration.ofMinutes(14).plusSeconds(59));
        assertThat(sperre.versuch(A)).isFalse();

        uhr.weiter(Duration.ofSeconds(1));
        // Zaehler beginnt neu
        versuche(A, VorschauSperre.MAX_PRO_ADRESSE - 1);
        assertThat(sperre.versuch(A)).isTrue();
        assertThat(sperre.versuch(A)).isFalse();
    }

    @Test
    void alteVersucheVerfallen() {
        versuche(A, VorschauSperre.MAX_PRO_ADRESSE - 1);
        uhr.weiter(Duration.ofMinutes(15));
        versuche(A, VorschauSperre.MAX_PRO_ADRESSE - 1);

        assertThat(sperre.versuch(A)).isTrue();
    }

    @Test
    void erfolgSetztAdresseZurueckUndZaehltNichtGlobal() {
        versuche(A, VorschauSperre.MAX_PRO_ADRESSE - 1);
        sperre.erfolg(A);
        versuche(A, VorschauSperre.MAX_PRO_ADRESSE - 1);
        assertThat(sperre.versuch(A)).isTrue();

        // Erfolgreiche Logins belegen keine globalen Fehlversuche.
        sperre.zuruecksetzen();
        for (int i = 0; i < VorschauSperre.MAX_GLOBAL * 2; i++) {
            assertThat(sperre.versuch(B)).isTrue();
            sperre.erfolg(B);
        }
    }

    @Test
    void globalHoechstens50VersuchePro15Minuten(CapturedOutput ausgabe) {
        for (int i = 0; i < VorschauSperre.MAX_GLOBAL; i++) {
            assertThat(sperre.versuch("198.51.100." + i)).isTrue();
        }
        assertThat(sperre.versuch(B)).as("neue Adresse, global gesperrt").isFalse();
        assertThat(ausgabe.getAll()).contains("Vorschau-Login global gesperrt");

        uhr.weiter(Duration.ofMinutes(15));
        assertThat(sperre.versuch(B)).isTrue();
    }

    @Test
    void zuruecksetzenVergisstAlles() {
        versuche(A, VorschauSperre.MAX_PRO_ADRESSE);
        sperre.zuruecksetzen();

        assertThat(sperre.versuch(A)).isTrue();
    }

    private void versuche(String adresse, int anzahl) {
        for (int i = 0; i < anzahl; i++) {
            assertThat(sperre.versuch(adresse)).isTrue();
        }
    }

    /** Uhr, die nur auf Anweisung weiterlaeuft. */
    static final class StellbareUhr extends Clock {

        private Instant jetzt;

        StellbareUhr(Instant start) {
            this.jetzt = start;
        }

        void weiter(Duration dauer) {
            jetzt = jetzt.plus(dauer);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return jetzt;
        }
    }
}
