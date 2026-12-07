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
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Startet die App gegen PostgreSQL 17 (Testcontainers) und prueft, dass Flyway die
 * portable Migration V1 erfolgreich angewendet hat (AR-5, NFR-9).
 */
@SpringBootTest
@Import(PostgresIT.Datenbank.class)
class PostgresIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class Datenbank {

        @Bean
        @ServiceConnection
        PostgreSQLContainer datenbank() {
            return new PostgreSQLContainer("postgres:17-alpine");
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
