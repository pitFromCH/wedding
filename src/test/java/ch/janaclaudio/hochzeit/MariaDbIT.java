package ch.janaclaudio.hochzeit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * Startet die App gegen MariaDB 10.11 (Testcontainers) und prueft, dass Flyway die
 * portable Migration V1 erfolgreich angewendet hat (AR-5, NFR-9).
 */
@SpringBootTest
@Import(MariaDbIT.Datenbank.class)
class MariaDbIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class Datenbank {

        @Bean
        @ServiceConnection
        MariaDBContainer datenbank() {
            return new MariaDBContainer("mariadb:10.11");
        }
    }

    @Autowired
    private Flyway flyway;

    @Test
    void flywayHatVersion1Angewendet() {
        MigrationInfo v1 = Arrays.stream(flyway.info().all())
                .filter(info -> info.getVersion() != null && "1".equals(info.getVersion().getVersion()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Migration V1 nicht gefunden"));

        assertThat(v1.getState()).isEqualTo(MigrationState.SUCCESS);
        assertThat(v1.getScript()).isEqualTo("V1__basis.sql");
        assertThat(flyway.info().pending()).isEmpty();
    }
}
