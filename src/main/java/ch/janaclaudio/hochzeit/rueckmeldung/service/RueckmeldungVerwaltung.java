package ch.janaclaudio.hochzeit.rueckmeldung.service;

import ch.janaclaudio.hochzeit.common.Anlass;
import ch.janaclaudio.hochzeit.common.Berechtigung;
import ch.janaclaudio.hochzeit.common.KontoBenutzer;
import ch.janaclaudio.hochzeit.rueckmeldung.repository.Rueckmeldung;
import ch.janaclaudio.hochzeit.rueckmeldung.repository.RueckmeldungRepository;
import ch.janaclaudio.hochzeit.zugang.service.KontoWirdGeloescht;
import java.time.Clock;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Rueckmeldung des angemeldeten Kontos. Konto und Anlaesse kommen immer aus dem {@code SecurityContext}, nie vom
 * Aufrufer: Ein Konto liest und schreibt nur die eigene Antwort und nur zu Anlaessen der eigenen Rollen.
 */
@Service
public class RueckmeldungVerwaltung {

    public static final int MAX_PERSONEN = 10;
    public static final int MAX_BEMERKUNG = 500;

    private static final Logger LOG = LoggerFactory.getLogger(RueckmeldungVerwaltung.class);

    private final RueckmeldungRepository repository;
    private final AnmeldeschlussVerwaltung anmeldeschluss;
    private final Berechtigung berechtigung;
    private final Clock uhr;
    private final TransactionTemplate transaktion;

    RueckmeldungVerwaltung(RueckmeldungRepository repository, AnmeldeschlussVerwaltung anmeldeschluss,
            Berechtigung berechtigung, Clock uhr, PlatformTransactionManager transaktionen) {
        this.repository = repository;
        this.anmeldeschluss = anmeldeschluss;
        this.berechtigung = berechtigung;
        this.uhr = uhr;
        this.transaktion = new TransactionTemplate(transaktionen);
    }

    /** Gespeicherte Antwort zu den eigenen Anlaessen, bei jedem Aufruf frisch gelesen. */
    @Transactional(readOnly = true)
    @PreAuthorize("@berechtigung.hatAnlass()")
    public RueckmeldungStand eigene() {
        List<Anlass> anlaesse = berechtigung.anlaesse();
        return kontoId().flatMap(repository::findByKontoId)
                .map(r -> {
                    Map<Anlass, Boolean> antworten = nur(anlaesse, r.getAntworten());
                    // Die Zusage kann zu einem Anlass gehoeren, dessen Rolle entzogen wurde.
                    Integer personen = antworten.containsValue(true) ? r.getPersonen() : null;
                    return new RueckmeldungStand(anlaesse, antworten, personen, r.getBemerkung(), r.getVersion());
                })
                .orElseGet(() -> new RueckmeldungStand(anlaesse, Map.of(), null, null, null));
    }

    /**
     * Ersetzt die ganze Antwort, wenn die Version noch stimmt. Ist genau dieser Inhalt schon gespeichert (doppelt
     * gesendet), wird nichts geschrieben. Bewusst ohne eigene Transaktion um alles: Nach einem Konflikt beim
     * Schreiben braucht der Vergleich mit dem gespeicherten Stand eine neue.
     *
     * @throws RueckmeldungGeschlossenException wenn der Anmeldeschluss vorbei ist, auch bei ungueltigen Eingaben
     * @throws RueckmeldungUngueltigException wenn ein eigener Anlass offen, die Personenzahl ungueltig oder die
     *         Bemerkung zu lang ist
     * @throws RueckmeldungKonfliktException wenn die Antwort inzwischen geaendert wurde
     */
    @PreAuthorize("@berechtigung.hatAnlass()")
    public void speichern(RueckmeldungEingabe eingabe) {
        if (anmeldeschluss.stand().vorbei()) {
            throw new RueckmeldungGeschlossenException();
        }
        Inhalt inhalt = pruefe(eingabe);
        long kontoId = kontoId().orElseThrow(() -> new AccessDeniedException("Anmeldung ohne Konto"));
        try {
            transaktion.executeWithoutResult(status -> schreibe(kontoId, inhalt, eingabe.version()));
        } catch (ConcurrencyFailureException | DataIntegrityViolationException e) {
            // Gleichzeitig gespeichert: Zeile zuerst geaendert oder zweite Erstantwort (Unique auf konto_id).
            boolean gleich = Boolean.TRUE.equals(transaktion.execute(
                    status -> repository.findByKontoId(kontoId).filter(inhalt::entspricht).isPresent()));
            if (!gleich) {
                throw new RueckmeldungKonfliktException(e);
            }
        }
    }

    /** Entfernt die Rueckmeldung in der Transaktion, die das Konto loescht. */
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void kontoWirdGeloescht(KontoWirdGeloescht ereignis) {
        repository.findByKontoId(ereignis.kontoId()).ifPresent(rueckmeldung -> {
            repository.delete(rueckmeldung);
            repository.flush(); // vor dem Konto, wegen des Fremdschluessels
        });
    }

    private void schreibe(long kontoId, Inhalt inhalt, Long version) {
        Optional<Rueckmeldung> gespeichert = repository.findByKontoId(kontoId);
        if (gespeichert.filter(inhalt::entspricht).isPresent()) {
            return;
        }
        if (!Objects.equals(version, gespeichert.map(Rueckmeldung::getVersion).orElse(null))) {
            throw new RueckmeldungKonfliktException(null);
        }
        Rueckmeldung rueckmeldung = gespeichert.orElseGet(() -> new Rueckmeldung(kontoId));
        rueckmeldung.ersetze(inhalt.antworten(), inhalt.personen(), inhalt.bemerkung(), uhr.instant());
        repository.saveAndFlush(rueckmeldung);
        LOG.info("Rueckmeldung zu Konto {} gespeichert", kontoId);
    }

    private Inhalt pruefe(RueckmeldungEingabe eingabe) {
        List<Anlass> anlaesse = berechtigung.anlaesse();
        Map<Anlass, Boolean> antworten = nur(anlaesse, eingabe.antworten());
        List<Anlass> offen = anlaesse.stream().filter(a -> !antworten.containsKey(a)).toList();
        boolean zusage = antworten.containsValue(true);
        Integer personen = zusage ? eingabe.personen() : null;
        boolean personenUngueltig = zusage && (personen == null || personen < 1 || personen > MAX_PERSONEN);
        String bemerkung = normalisiert(eingabe.bemerkung());
        boolean zuLang = bemerkung != null && bemerkung.length() > MAX_BEMERKUNG;
        if (!offen.isEmpty() || personenUngueltig || zuLang) {
            throw new RueckmeldungUngueltigException(offen, personenUngueltig, zuLang);
        }
        return new Inhalt(antworten, personen, bemerkung);
    }

    /** Zeilenenden wie im Browser gezaehlt ({@code maxlength}), ohne NUL (PostgreSQL); leer wird {@code null}. */
    private static String normalisiert(String bemerkung) {
        if (bemerkung == null) {
            return null;
        }
        String text = bemerkung.replace("\r\n", "\n").replace("\0", "").strip();
        return text.isEmpty() ? null : text;
    }

    private static Map<Anlass, Boolean> nur(Collection<Anlass> anlaesse, Map<Anlass, Boolean> antworten) {
        Map<Anlass, Boolean> eigene = new EnumMap<>(Anlass.class);
        anlaesse.forEach(a -> {
            Boolean zusage = antworten.get(a);
            if (zusage != null) {
                eigene.put(a, zusage);
            }
        });
        return eigene;
    }

    private static Optional<Long> kontoId() {
        return SecurityContextHolder.getContext().getAuthentication().getPrincipal() instanceof KontoBenutzer konto
                ? Optional.of(konto.kontoId())
                : Optional.empty();
    }

    /** Gepruefte Antwort, wie sie gespeichert wird. */
    private record Inhalt(Map<Anlass, Boolean> antworten, Integer personen, String bemerkung) {

        boolean entspricht(Rueckmeldung gespeichert) {
            return antworten.equals(gespeichert.getAntworten())
                    && Objects.equals(personen, gespeichert.getPersonen())
                    && Objects.equals(bemerkung, gespeichert.getBemerkung());
        }
    }
}
