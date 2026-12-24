package ch.janaclaudio.hochzeit;

import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.zugang.service.AdminKontoAnlage;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Startet die App gegen PostgreSQL 17 (Testcontainers) und prueft, dass Flyway die
 * portablen Migrationen V1 bis V4 erfolgreich angewendet hat (AR-5, NFR-9), und dass das
 * Admin-Konto aus der Konfiguration genau einmal angelegt wird (Story 1.4).
 */
@SpringBootTest(properties = {
        "zugang.admin.email= Admin@Example.CH ",
        "zugang.admin.passwort=nur-fuer-den-test"})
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

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AdminKontoAnlage anlage;

    @Test
    void flywayHatAlleVersionenAngewendet() {
        assertThat(migration("1").getScript()).isEqualTo("V1__basis.sql");
        assertThat(migration("2").getScript()).isEqualTo("V2__konto.sql");
        assertThat(migration("3").getScript()).isEqualTo("V3__gaeste.sql");
        assertThat(migration("4").getScript()).isEqualTo("V4__konto_sperre.sql");
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM konto_rolle", Integer.class)).isNotNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM haushalt", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM anmeldeschluss", Integer.class)).isOne();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM anmeldeschluss WHERE ende IS NULL AND version = 0",
                Integer.class)).isOne();
    }

    @Test
    void adminKontoGenauEinmalAngelegt() {
        anlage.run(null); // zweiter Start

        List<Map<String, Object>> konten = jdbc.queryForList(
                "SELECT id, email, passwort_hash, sprache, version, gesperrt, fehlversuche FROM konto");
        assertThat(konten).hasSize(1);
        assertThat(konten.getFirst().get("email")).isEqualTo("admin@example.ch");
        assertThat((String) konten.getFirst().get("passwort_hash")).startsWith("{bcrypt}");
        assertThat(konten.getFirst().get("sprache")).isEqualTo("DE");
        assertThat(((Number) konten.getFirst().get("version")).longValue()).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM konto WHERE gesperrt = FALSE AND fehlversuche = 0",
                Integer.class)).isOne();
        assertThat(jdbc.queryForList("SELECT rolle FROM konto_rolle", String.class)).containsExactly("ADMINISTRATOR");
    }

    private MigrationInfo migration(String version) {
        MigrationInfo info = Arrays.stream(flyway.info().all())
                .filter(i -> i.getVersion() != null && version.equals(i.getVersion().getVersion()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Migration V" + version + " nicht gefunden"));
        assertThat(info.getState()).isEqualTo(MigrationState.SUCCESS);
        return info;
    }
}
