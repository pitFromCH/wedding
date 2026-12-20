package ch.janaclaudio.hochzeit.testbasis;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Gemeinsame Test-Basis (ab Story 2.1): PostgreSQL 17 per Testcontainers fuer
 * {@code @Import(PostgresKontext.class)}. ITs mit gleicher Konfiguration teilen sich Spring-Kontext
 * und Container.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresKontext {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:17-alpine");
    }
}
