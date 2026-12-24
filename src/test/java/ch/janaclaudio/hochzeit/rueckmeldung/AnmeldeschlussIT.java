package ch.janaclaudio.hochzeit.rueckmeldung;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussKonfliktException;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussStand;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussVerwaltung;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Anmeldeschluss speichern (Story 5.1) gegen eine echte Datenbank; laeuft ueber {@link AnmeldeschlussMariaDbIT} und
 * {@link AnmeldeschlussPostgresIT} auf beiden DBs.
 */
@WithMockUser(roles = "ADMINISTRATOR")
abstract class AnmeldeschlussIT {

    private static final LocalDate MAI = LocalDate.of(2027, 5, 31);
    private static final LocalDate JUNI = LocalDate.of(2027, 6, 15);

    @Autowired
    private AnmeldeschlussVerwaltung anmeldeschluss;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transaktionen;

    @BeforeEach
    void leer() {
        Testdaten.ohneAnmeldeschluss(jdbc);
    }

    @Test
    void migrationLegtGenauEineLeereZeileAn() {
        assertThat(anzahl("1 = 1")).isOne();
        assertThat(anmeldeschluss.stand()).isEqualTo(new AnmeldeschlussStand(null, false, 0, 0));
        assertThatThrownBy(() -> jdbc.update("INSERT INTO anmeldeschluss (id, version) VALUES (2, 0)")).isNotNull();
    }

    @Test
    void setzenUndAendernSpeichertDasEndeInUtc() {
        AnmeldeschlussStand gesetzt = anmeldeschluss.setzen(MAI, 0, true);
        assertThat(gesetzt.datum()).isEqualTo(MAI);
        assertThat(gesetzt.version()).isEqualTo(1);
        assertThat(anmeldeschluss.stand().datum()).isEqualTo(MAI);
        assertThat(anzahl("ende = '2027-05-31 22:00:00'")).isOne();

        assertThat(anmeldeschluss.setzen(JUNI, 1, true).version()).isEqualTo(2);
        assertThat(anmeldeschluss.stand().datum()).isEqualTo(JUNI);
    }

    @Test
    void veralteteVersionUeberschreibtNichts() {
        anmeldeschluss.setzen(MAI, 0, true);
        assertThatThrownBy(() -> anmeldeschluss.setzen(JUNI, 0, true))
                .isInstanceOf(AnmeldeschlussKonfliktException.class);
        assertThat(anmeldeschluss.stand().datum()).isEqualTo(MAI);
    }

    /** Beide haben Version 0 gelesen; die andere Transaktion ist zuerst fertig, der Konflikt faellt erst beim Schreiben auf. */
    @Test
    void gleichzeitigesSetzenUeberschreibtNichts() {
        TransactionTemplate aussen = new TransactionTemplate(transaktionen);
        TransactionTemplate daneben = new TransactionTemplate(transaktionen);
        daneben.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> aussen.executeWithoutResult(status -> {
            anmeldeschluss.stand();
            daneben.executeWithoutResult(innen -> anmeldeschluss.setzen(MAI, 0, true));
            anmeldeschluss.setzen(JUNI, 0, true);
        })).isInstanceOf(AnmeldeschlussKonfliktException.class);
        assertThat(anmeldeschluss.stand().datum()).isEqualTo(MAI);
    }

    @Test
    @WithMockUser(roles = {"APERO", "HOCHZEIT", "FERIEN", "WUNSCHLISTE"})
    void gastDarfLesenAberNichtSetzen() {
        assertThat(anmeldeschluss.stand().gesetzt()).isFalse();
        assertThatThrownBy(() -> anmeldeschluss.setzen(MAI, 0, true)).isInstanceOf(AccessDeniedException.class);
        assertThat(anzahl("ende IS NULL AND version = 0")).isOne();
    }

    @Test
    @WithMockUser(roles = "WUNSCHLISTE")
    void ohneAnlassRolleAuchNichtLesen() {
        assertThatThrownBy(() -> anmeldeschluss.stand()).isInstanceOf(AccessDeniedException.class);
    }

    private int anzahl(String bedingung) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM anmeldeschluss WHERE " + bedingung, Integer.class);
    }
}
