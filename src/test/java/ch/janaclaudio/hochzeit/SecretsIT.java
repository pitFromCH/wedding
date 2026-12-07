package ch.janaclaudio.hochzeit;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * Das DB-Passwort kommt als Datei aus einem configtree-Verzeichnis (wie
 * {@code /run/secrets/DB_PASSWORD} im Container), nicht aus Env (Story 1.2).
 */
class SecretsIT {

    private static final String PASSWORT = "nur-aus-der-secret-datei";

    @Test
    void dbPasswortAusSecretDatei(@TempDir Path secrets) throws Exception {
        assertThat(System.getenv("DB_PASSWORD"))
                .as("DB_PASSWORD ist in Env gesetzt und haette Vorrang vor der Secret-Datei; fuer diesen Test entfernen")
                .isNull();

        try (MariaDBContainer db = new MariaDBContainer("mariadb:10.11").withPassword(PASSWORT)) {
            db.start();
            // Dateiname = Property-Name, wie bei Docker-Secrets unter /run/secrets/.
            // Mit Zeilenumbruch wie typische Secret-Dateien; configtree schneidet ihn ab.
            Files.writeString(secrets.resolve("DB_PASSWORD"), PASSWORT + "\n", StandardCharsets.UTF_8);

            SpringApplication app = new SpringApplication(WeddingApplication.class);
            try (ConfigurableApplicationContext kontext = app.run(
                    "--spring.config.import=optional:configtree:" + verzeichnis(secrets),
                    "--DB_URL=" + db.getJdbcUrl(),
                    "--DB_USERNAME=" + db.getUsername(),
                    "--server.port=0",
                    "--management.server.port=0")) {

                assertThat(kontext.getEnvironment().getProperty("DB_PASSWORD")).isEqualTo(PASSWORT);
                Integer eins = new JdbcTemplate(kontext.getBean(DataSource.class))
                        .queryForObject("SELECT 1", Integer.class);
                assertThat(eins).isEqualTo(1);
                assertThat(kontext.getBean(Flyway.class).info().pending()).isEmpty();
            }
        }
    }

    private static String verzeichnis(Path pfad) {
        return pfad.toAbsolutePath().toString().replace('\\', '/') + "/";
    }
}
