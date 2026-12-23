package ch.janaclaudio.hochzeit.versand;

import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.Einladungen;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.testbasis.Mailpit;
import ch.janaclaudio.hochzeit.testbasis.MailpitKontext;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.Zustand;
import ch.janaclaudio.hochzeit.versand.service.Massenversand;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;

/**
 * Verdrahtung des Schedulers (Story 3.6): Spring raeumt beim Start auf und versendet im Intervall. Ruft
 * bewusst weder {@code sendeOffene()} noch {@code raeumeNachNeustartAuf()} selbst auf.
 */
@SpringBootTest(properties = {
        "app.versand.intervall=PT0.2S",
        "app.versand.etappe=2",
        "app.versand.pause=PT1S"})
@Import({MariaDbKontext.class, MailpitKontext.class, VersandSchedulerIT.HaengendeAuftraege.class})
@WithMockUser(roles = "ADMINISTRATOR")
class VersandSchedulerIT {

    /** Legt nach der Migration, also vor dem Aufraeumen beim Start, zwei Auftraege in Versand an. */
    @TestConfiguration(proxyBeanMethods = false)
    static class HaengendeAuftraege {

        @Bean
        FlywayMigrationStrategy migrationMitHaengendenAuftraegen() {
            return flyway -> {
                flyway.migrate();
                JdbcTemplate jdbc = new JdbcTemplate(flyway.getConfiguration().getDataSource());
                jdbc.update("INSERT INTO mail_auftrag (id, typ, prioritaet, status, konto_id, anrede, erstellt_am)"
                        + " VALUES (1000001, 'MAGIC_LINK', 'EINZEL', 'IN_VERSAND', 1, 'Anna', CURRENT_TIMESTAMP)");
                jdbc.update("INSERT INTO mail_auftrag (id, typ, prioritaet, status, empfaenger, sprache, anrede,"
                        + " erstellt_am) VALUES (1000002, 'TESTMAIL', 'EINZEL', 'IN_VERSAND', 'admin@x.ch', 'DE',"
                        + " 'Anna', CURRENT_TIMESTAMP)");
            };
        }
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private Einladungen einladungen;

    @Autowired
    private Massenversand massenversand;

    @Autowired
    private Mailpit mailpit;

    @Test
    void beimStartWerdenHaengendeAuftraegeFehlgeschlagen() {
        assertThat(jdbc.queryForMap("SELECT status, fehler, anrede FROM mail_auftrag WHERE id = 1000001"))
                .containsEntry("status", "FEHLGESCHLAGEN")
                .containsEntry("fehler", "Abgebrochen durch Neustart")
                .containsEntry("anrede", "Anna");
        assertThat(jdbc.queryForMap("SELECT status, empfaenger, anrede FROM mail_auftrag WHERE id = 1000002"))
                .as("Testmail ohne Personendaten")
                .containsEntry("status", "FEHLGESCHLAGEN")
                .containsEntry("empfaenger", null)
                .containsEntry("anrede", null);
    }

    @Test
    void schedulerVersendetDenLaufVonSelbstBisFertig() throws Exception {
        for (int i = 1; i <= 3; i++) {
            gaeste.erfassen(new GastDaten("Muster", "Anna", "gast" + i + "@x.ch", Set.of(Rolle.HOCHZEIT), Sprache.DE));
        }
        einladungen.starten(einladungen.vorschau(Optional.empty()).stand());

        Instant ende = Instant.now().plus(Duration.ofSeconds(30));
        while (stand().zustand() != Zustand.FERTIG && Instant.now().isBefore(ende)) {
            Thread.sleep(100);
        }

        assertThat(stand()).extracting(Fortschritt::zustand, Fortschritt::gesendet, Fortschritt::etappe)
                .containsExactly(Zustand.FERTIG, 3, 2);
        assertThat(mailpit.warteAuf(3)).extracting(m -> m.path("To").get(0).path("Address").asString())
                .containsExactlyInAnyOrder("gast1@x.ch", "gast2@x.ch", "gast3@x.ch");
    }

    private Fortschritt stand() {
        return massenversand.fortschritt().orElseThrow();
    }
}
