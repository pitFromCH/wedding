package ch.janaclaudio.hochzeit.testbasis;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * Gemeinsame Test-Basis (ab Story 2.1): MariaDB 10.11 per Testcontainers fuer
 * {@code @Import(MariaDbKontext.class)}. ITs mit gleicher Konfiguration teilen sich Spring-Kontext
 * und Container. Aeltere ITs haben noch eigene Kopien (deferred-work).
 */
@TestConfiguration(proxyBeanMethods = false)
public class MariaDbKontext {

    @Bean
    @ServiceConnection
    MariaDBContainer mariaDb() {
        return new MariaDBContainer("mariadb:10.11");
    }
}
