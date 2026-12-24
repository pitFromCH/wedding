package ch.janaclaudio.hochzeit.rueckmeldung.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.janaclaudio.hochzeit.common.HochzeitsZiel;
import ch.janaclaudio.hochzeit.rueckmeldung.repository.Anmeldeschluss;
import ch.janaclaudio.hochzeit.rueckmeldung.repository.AnmeldeschlussRepository;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Frist, Resttage und Grenzen des Anmeldeschlusses mit gestellter Uhr (Story 5.1). */
class AnmeldeschlussVerwaltungTest {

    private final StellbareUhr uhr = new StellbareUhr();
    private final Anmeldeschluss zeile = mock(Anmeldeschluss.class, CALLS_REAL_METHODS);
    private final AnmeldeschlussRepository repository = mock(AnmeldeschlussRepository.class);
    private final AnmeldeschlussVerwaltung verwaltung = new AnmeldeschlussVerwaltung(repository,
            new HochzeitsZiel(LocalDate.of(2027, 8, 7).atStartOfDay(), uhr), uhr);

    @BeforeEach
    void zeileDerMigration() {
        when(repository.findById(Anmeldeschluss.ID)).thenReturn(Optional.of(zeile));
        uhr.stelle(Instant.parse("2026-01-01T12:00:00Z"));
    }

    @Test
    void nichtGesetztIstNichtVorbei() {
        assertThat(verwaltung.stand()).isEqualTo(new AnmeldeschlussStand(null, false, 0, 0));
        assertThat(verwaltung.stand().gesetzt()).isFalse();
    }

    /** Ende in Sommer- und Winterzeit, dazu der letzte Tag vor und der Tag der Zeitumstellung. */
    @ParameterizedTest
    @CsvSource({
            "2027-05-31, 2027-05-31T22:00:00Z",
            "2027-01-31, 2027-01-31T23:00:00Z",
            "2027-03-27, 2027-03-27T23:00:00Z",
            "2027-03-28, 2027-03-28T22:00:00Z",
            "2026-10-24, 2026-10-24T22:00:00Z",
            "2026-10-25, 2026-10-25T23:00:00Z"})
    void offenBisMitternachtInZuerich(LocalDate tag, Instant ende) {
        verwaltung.setzen(tag, 0, false);
        assertThat(zeile.getEnde()).isEqualTo(ende);

        uhr.stelle(ende.minusSeconds(1));
        assertThat(verwaltung.stand()).isEqualTo(new AnmeldeschlussStand(tag, false, 0, 0));
        uhr.stelle(ende);
        assertThat(verwaltung.stand()).isEqualTo(new AnmeldeschlussStand(tag, true, 0, 0));
    }

    /** Kalendertage in Zuerich, nicht 24-Stunden-Bloecke und nicht UTC-Tage; auch ueber die Zeitumstellung. */
    @ParameterizedTest
    @CsvSource({
            "2027-05-30T21:59:59Z, 1",
            "2027-05-30T22:00:00Z, 0",
            "2027-05-29T21:59:59Z, 2",
            "2027-03-27T22:59:59Z, 65",
            "2027-03-27T23:00:00Z, 64"})
    void resttageSindKalendertage(Instant jetzt, long resttage) {
        verwaltung.setzen(LocalDate.of(2027, 5, 31), 0, false);
        uhr.stelle(jetzt);
        assertThat(verwaltung.stand().resttage()).isEqualTo(resttage);
        assertThat(verwaltung.stand().vorbei()).isFalse();
    }

    @Test
    void vergangenesDatumNurMitBestaetigungHeuteOhne() {
        uhr.stelle(Instant.parse("2027-05-31T21:59:59Z"));
        LocalDate gestern = LocalDate.of(2027, 5, 30);
        assertThatThrownBy(() -> verwaltung.setzen(gestern, 0, false))
                .isInstanceOf(AnmeldeschlussVergangenException.class);
        assertThat(zeile.getEnde()).isNull();

        assertThat(verwaltung.setzen(LocalDate.of(2027, 5, 31), 0, false).vorbei()).isFalse();
        assertThat(verwaltung.setzen(gestern, 0, true).vorbei()).isTrue();
        assertThat(verwaltung.setzen(LocalDate.of(2027, 6, 1), 0, false).vorbei()).isFalse();
    }

    @Test
    void erlaubtAbEinemJahrVorherBisZumHochzeitstag() {
        for (LocalDate erlaubt : new LocalDate[] {LocalDate.of(2026, 8, 7), LocalDate.of(2027, 8, 7)}) {
            assertThat(verwaltung.setzen(erlaubt, 0, true).datum()).isEqualTo(erlaubt);
        }
        Instant vorher = zeile.getEnde();
        for (LocalDate daneben : new LocalDate[] {LocalDate.of(2026, 8, 6), LocalDate.of(2027, 8, 8),
                LocalDate.MAX, LocalDate.MIN}) {
            assertThatThrownBy(() -> verwaltung.setzen(daneben, 0, true))
                    .isInstanceOf(AnmeldeschlussUngueltigException.class);
        }
        assertThat(zeile.getEnde()).isEqualTo(vorher);
    }

    @Test
    void veralteteVersionGehtVorBestaetigung() {
        uhr.stelle(Instant.parse("2027-05-20T10:00:00Z"));
        assertThatThrownBy(() -> verwaltung.setzen(LocalDate.of(2027, 5, 1), 7, false))
                .isInstanceOf(AnmeldeschlussKonfliktException.class);
        assertThat(zeile.getEnde()).isNull();
    }
}
