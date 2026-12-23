package ch.janaclaudio.hochzeit.testbasis;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Ersetzt die Systemuhr fuer {@code @Import(UhrKontext.class)} durch eine stehende, stellbare Uhr. */
@TestConfiguration(proxyBeanMethods = false)
public class UhrKontext {

    @Bean
    @Primary
    StellbareUhr stellbareUhr() {
        return new StellbareUhr();
    }

    /** Steht auf dem gestellten Zeitpunkt, bis sie vorgestellt wird. */
    public static class StellbareUhr extends Clock {

        private volatile Instant jetzt = Instant.now();

        public void stelle(Instant zeitpunkt) {
            jetzt = zeitpunkt;
        }

        public void vor(Duration dauer) {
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
