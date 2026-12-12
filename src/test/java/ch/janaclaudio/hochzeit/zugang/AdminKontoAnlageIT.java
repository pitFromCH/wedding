package ch.janaclaudio.hochzeit.zugang;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.janaclaudio.hochzeit.WeddingApplication;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * Admin-Konto aus {@code zugang.admin.*} (Env {@code ADMIN_EMAIL}/{@code ADMIN_PASSWORT}) beim
 * echten App-Start gegen MariaDB (Story 1.4): Anlage, Idempotenz, Normalisierung, Hash-Praefix,
 * leere und halb gesetzte Werte, Logs ohne E-Mail und Passwort.
 */
@ExtendWith(OutputCaptureExtension.class)
class AdminKontoAnlageIT {

    private static final String PASSWORT = "Erstes-Passwort-42";
    private static final String NEUES_PASSWORT = "Ganz-anderes-Passwort-7";

    private static MariaDBContainer db;
    private static JdbcTemplate jdbc;

    @BeforeAll
    static void datenbank() {
        db = new MariaDBContainer("mariadb:10.11");
        db.start();
        jdbc = new JdbcTemplate(new DriverManagerDataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword()));
    }

    @AfterAll
    static void stopp() {
        db.stop();
    }

    @BeforeEach
    void leereTabellen() {
        // Beim allerersten Test gibt es die Tabellen noch nicht (Flyway laeuft beim App-Start).
        if (!jdbc.queryForList("SELECT table_name FROM information_schema.tables WHERE table_name = 'konto'",
                String.class).isEmpty()) {
            jdbc.update("DELETE FROM konto_rolle");
            jdbc.update("DELETE FROM konto");
        }
    }

    @Test
    void anlegenNormalisiertUndIdempotent(CapturedOutput ausgabe) {
        starte(" Peter@Example.CH ", PASSWORT).close();

        List<Map<String, Object>> konten = konten();
        assertThat(konten).hasSize(1);
        Map<String, Object> konto = konten.getFirst();
        assertThat(konto.get("email")).isEqualTo("peter@example.ch");
        String hash = (String) konto.get("passwort_hash");
        assertThat(hash).startsWith("{bcrypt}").doesNotContain(PASSWORT);
        assertThat(konto.get("erstellt_am")).isNotNull();
        assertThat(jdbc.queryForList("SELECT rolle FROM konto_rolle WHERE konto_id = ?", String.class,
                konto.get("id"))).containsExactly("ADMINISTRATOR");
        assertThat(ausgabe.getOut()).contains("Admin-Konto angelegt");

        // Zweiter Start mit anderer Schreibweise und geaendertem Passwort: Konto bleibt, wie es ist.
        starte("PETER@example.ch", NEUES_PASSWORT).close();

        assertThat(konten()).containsExactly(konto);
        assertThat(ausgabe.getOut()).contains("Admin-Konto existiert bereits");
        ohneGeheimnisse(ausgabe);
    }

    @Test
    void ohneWerteStartetOhneKontoMitWarnung(CapturedOutput ausgabe) {
        starte("", "").close();

        assertThat(konten()).isEmpty();
        assertThat(ausgabe.getOut()).contains("ADMIN_EMAIL und ADMIN_PASSWORT sind nicht gesetzt");
    }

    @Test
    void nurEinWertBrichtStartAb(CapturedOutput ausgabe) {
        for (String[] halb : List.of(new String[] {"peter@example.ch", ""}, new String[] {"", PASSWORT})) {
            assertThatThrownBy(() -> starte(halb[0], halb[1]))
                    .satisfies(e -> assertThat(NestedExceptionUtils.getMostSpecificCause(e))
                            .isInstanceOf(IllegalStateException.class)
                            .hasMessage("ADMIN_EMAIL und ADMIN_PASSWORT muessen beide gesetzt oder beide leer sein"));
        }
        assertThat(konten()).isEmpty();
        ohneGeheimnisse(ausgabe);
    }

    @Test
    void zuLangesPasswortBrichtStartAb(CapturedOutput ausgabe) {
        String zuLang = "x".repeat(73);

        assertThatThrownBy(() -> starte("peter@example.ch", zuLang))
                .satisfies(e -> assertThat(NestedExceptionUtils.getMostSpecificCause(e))
                        .hasMessage("ADMIN_PASSWORT ist laenger als 72 Bytes"));
        assertThat(konten()).isEmpty();
        assertThat(ausgabe.getAll()).doesNotContain(zuLang).doesNotContainIgnoringCase("peter@example.ch");
    }

    private static void ohneGeheimnisse(CapturedOutput ausgabe) {
        assertThat(ausgabe.getAll())
                .doesNotContainIgnoringCase("peter@example.ch")
                .doesNotContain(PASSWORT, NEUES_PASSWORT);
    }

    private static List<Map<String, Object>> konten() {
        return jdbc.queryForList("SELECT id, email, passwort_hash, erstellt_am FROM konto");
    }

    private static ConfigurableApplicationContext starte(String email, String passwort) {
        List<String> argumente = new ArrayList<>(List.of(
                "--DB_URL=" + db.getJdbcUrl(),
                "--DB_USERNAME=" + db.getUsername(),
                "--DB_PASSWORD=" + db.getPassword(),
                "--server.port=0",
                "--management.server.port=0",
                "--spring.main.banner-mode=off",
                "--zugang.admin.email=" + email,
                "--zugang.admin.passwort=" + passwort));
        return new SpringApplication(WeddingApplication.class).run(argumente.toArray(String[]::new));
    }
}
