package ch.janaclaudio.hochzeit.rueckmeldung.service;

import ch.janaclaudio.hochzeit.common.HochzeitsZiel;
import ch.janaclaudio.hochzeit.rueckmeldung.repository.Anmeldeschluss;
import ch.janaclaudio.hochzeit.rueckmeldung.repository.AnmeldeschlussRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gemeinsamer Anmeldeschluss fuer alle Anlaesse. Einzige Stelle, die „vorbei“ und die Resttage berechnet. Die
 * Frist gilt bis zum Ende des Tages in {@link HochzeitsZiel#ZONE}; gespeichert ist der Beginn des Folgetages.
 */
@Service
public class AnmeldeschlussVerwaltung {

    private static final Logger LOG = LoggerFactory.getLogger(AnmeldeschlussVerwaltung.class);

    private final AnmeldeschlussRepository repository;
    private final HochzeitsZiel ziel;
    private final Clock uhr;

    AnmeldeschlussVerwaltung(AnmeldeschlussRepository repository, HochzeitsZiel ziel, Clock uhr) {
        this.repository = repository;
        this.ziel = ziel;
        this.uhr = uhr;
    }

    /** Aktueller Stand; nur fuer Konten mit mindestens einer Anlass-Rolle (ADMINISTRATOR eingeschlossen). */
    @Transactional(readOnly = true)
    @PreAuthorize("@berechtigung.hatAnlass()")
    public AnmeldeschlussStand stand() {
        return stand(laden());
    }

    /** Erster erlaubter Tag: genau ein Jahr vor der Hochzeit. */
    public LocalDate fruehestens() {
        return ziel.tag().minusYears(1);
    }

    /** Letzter erlaubter Tag: der Hochzeitstag. */
    public LocalDate spaetestens() {
        return ziel.tag();
    }

    /**
     * Setzt oder aendert den Anmeldeschluss, wenn die Version noch stimmt.
     *
     * @param datum letzter Tag, an dem Rueckmeldungen moeglich sind
     * @param bestaetigt noetig, wenn die Frist damit schon vorbei ist
     * @throws AnmeldeschlussUngueltigException ausserhalb von {@link #fruehestens()} bis {@link #spaetestens()}
     * @throws AnmeldeschlussKonfliktException wenn der Anmeldeschluss inzwischen geaendert wurde
     * @throws AnmeldeschlussVergangenException wenn die Frist damit schon vorbei ist und {@code bestaetigt} fehlt
     */
    @Transactional
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public AnmeldeschlussStand setzen(LocalDate datum, long version, boolean bestaetigt) {
        if (datum.isBefore(fruehestens()) || datum.isAfter(spaetestens())) {
            throw new AnmeldeschlussUngueltigException();
        }
        Anmeldeschluss anmeldeschluss = laden();
        if (anmeldeschluss.getVersion() != version) {
            throw new AnmeldeschlussKonfliktException(null);
        }
        Instant ende = datum.plusDays(1).atStartOfDay(HochzeitsZiel.ZONE).toInstant();
        if (!bestaetigt && vorbei(ende, uhr.instant())) {
            throw new AnmeldeschlussVergangenException();
        }
        anmeldeschluss.aendereEnde(ende);
        try {
            repository.flush();
        } catch (OptimisticLockingFailureException e) {
            throw new AnmeldeschlussKonfliktException(e);
        }
        LOG.info("Anmeldeschluss auf {} gesetzt", datum);
        return stand(anmeldeschluss);
    }

    private Anmeldeschluss laden() {
        return repository.findById(Anmeldeschluss.ID)
                .orElseThrow(() -> new IllegalStateException("Zeile in anmeldeschluss fehlt"));
    }

    private AnmeldeschlussStand stand(Anmeldeschluss anmeldeschluss) {
        Instant ende = anmeldeschluss.getEnde();
        if (ende == null) {
            return new AnmeldeschlussStand(null, false, 0, anmeldeschluss.getVersion());
        }
        Instant jetzt = uhr.instant();
        LocalDate datum = LocalDate.ofInstant(ende, HochzeitsZiel.ZONE).minusDays(1);
        boolean vorbei = vorbei(ende, jetzt);
        long resttage = vorbei ? 0 : ChronoUnit.DAYS.between(LocalDate.ofInstant(jetzt, HochzeitsZiel.ZONE), datum);
        return new AnmeldeschlussStand(datum, vorbei, resttage, anmeldeschluss.getVersion());
    }

    private static boolean vorbei(Instant ende, Instant jetzt) {
        return !jetzt.isBefore(ende);
    }
}
