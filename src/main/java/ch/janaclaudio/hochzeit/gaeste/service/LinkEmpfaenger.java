package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.repository.Haushalt;
import ch.janaclaudio.hochzeit.gaeste.repository.HaushaltRepository;
import ch.janaclaudio.hochzeit.versand.service.EinladungsEmpfaenger;
import ch.janaclaudio.hochzeit.versand.service.Fehlergrund;
import ch.janaclaudio.hochzeit.versand.service.LaufGast;
import ch.janaclaudio.hochzeit.versand.service.NeueLinksEmpfaenger;
import ch.janaclaudio.hochzeit.versand.service.NichtErreicht;
import ch.janaclaudio.hochzeit.zugang.service.KontoAnsicht;
import ch.janaclaudio.hochzeit.zugang.service.KontoVerwaltung;
import ch.janaclaudio.hochzeit.zugang.service.LinkStand;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Die eine Quelle dafuer, wer gesammelt eine Einladung (Status „Nicht eingeladen“) oder einen neuen Link (Link offen
 * oder abgelaufen) bekommt; Gesperrte nie. Fuer Vorschau und Start ({@link Sammelversand}) und als
 * {@link EinladungsEmpfaenger} und {@link NeueLinksEmpfaenger} fuer Fehlerliste, erneutes Senden und „offene
 * Empfaenger“ in versand.
 */
@Service
@PreAuthorize("hasRole('ADMINISTRATOR')")
class LinkEmpfaenger implements EinladungsEmpfaenger, NeueLinksEmpfaenger {

    /** So lange gilt ein Link fuer den Hinweis in der Vorschau als frisch. */
    static final Duration FRISCH = Duration.ofDays(3);

    private final HaushaltRepository haushalte;
    private final KontoVerwaltung konten;
    private final Clock uhr;

    LinkEmpfaenger(HaushaltRepository haushalte, KontoVerwaltung konten, Clock uhr) {
        this.haushalte = haushalte;
        this.konten = konten;
        this.uhr = uhr;
    }

    /**
     * @param gesperrt wie viele die Mail nur wegen der Sperre nicht bekommen
     * @param frische wie viele Empfaenger ihren neuesten Link in der Zeit {@link #FRISCH} bekamen
     */
    record Auswahl(List<Empfaenger> empfaenger, int gesperrt, int frische) {
    }

    /** @param linkId Nummer des neuesten Links wie in {@link LinkStand} */
    record Empfaenger(long kontoId, String vorname, Sprache sprache, long linkId) {

        @Override
        public String toString() {
            return "Empfaenger[kontoId=" + kontoId + "]";
        }
    }

    /** Ein Gast mit Konto und Linkstand aus zugang. */
    private record Stand(Haushalt haushalt, KontoAnsicht konto, LinkStand link) {

        /** Warum der Gast, von einer Sperre abgesehen, keine Einladung bekommt, sonst {@code null}. */
        Fehlergrund gegenEinladung() {
            return switch (GaesteVerwaltung.einladungsstatus(link)) {
                case NICHT_EINGELADEN -> null;
                case PASSWORT_GESETZT -> Fehlergrund.PASSWORT_GESETZT;
                case LINK_OFFEN, LINK_ABGELAUFEN -> Fehlergrund.SCHON_EINGELADEN;
            };
        }

        /** Warum der Gast, von einer Sperre abgesehen, keinen neuen Link bekommt, sonst {@code null}. */
        Fehlergrund gegenNeuenLink(long letzterLink) {
            return switch (GaesteVerwaltung.einladungsstatus(link)) {
                // Kommt in einem Lauf nicht vor: Links verschwinden nur mit dem Konto.
                case NICHT_EINGELADEN -> Fehlergrund.SONST;
                case PASSWORT_GESETZT -> Fehlergrund.PASSWORT_GESETZT;
                case LINK_OFFEN, LINK_ABGELAUFEN ->
                        link.linkId() > letzterLink ? Fehlergrund.NEUERER_LINK : null;
            };
        }

        LaufGast laufGast(Fehlergrund hindernis) {
            return new LaufGast(haushalt.getId(), haushalt.getVorname(), haushalt.getName(), konto.email(),
                    konto.gesperrt() ? Fehlergrund.GESPERRT : hindernis);
        }
    }

    /** Alle nicht eingeladenen Gaeste. */
    @Transactional(readOnly = true)
    public Auswahl einladungen() {
        return auswahl(haushalte.findAll(), Stand::gegenEinladung);
    }

    /** Alle Gaeste mit offenem oder abgelaufenem Link. */
    @Transactional(readOnly = true)
    public Auswahl neueLinks() {
        return auswahl(haushalte.findAll(), s -> s.gegenNeuenLink(Long.MAX_VALUE));
    }

    /** Nur nicht erreichte Empfaenger eines Laufs, die seither keinen neueren Link bekamen. */
    @Transactional(readOnly = true)
    public Auswahl neueLinks(NichtErreicht lauf) {
        return auswahl(haushalte.findByKontoIdIn(lauf.kontoIds()), s -> s.gegenNeuenLink(lauf.letzterLink()));
    }

    private Auswahl auswahl(List<Haushalt> gaeste, Function<Stand, Fehlergrund> hindernis) {
        Instant frischAb = uhr.instant().minus(FRISCH);
        List<Empfaenger> empfaenger = new ArrayList<>();
        int gesperrt = 0;
        int frische = 0;
        for (Stand stand : staende(gaeste)) {
            if (hindernis.apply(stand) != null) {
                continue;
            }
            if (stand.konto().gesperrt()) {
                gesperrt++;
                continue;
            }
            empfaenger.add(new Empfaenger(stand.konto().id(), stand.haushalt().getVorname(),
                    stand.konto().sprache(), stand.link().linkId()));
            Instant erstelltAm = stand.link().erstelltAm();
            if (erstelltAm != null && !erstelltAm.isBefore(frischAb)) {
                frische++;
            }
        }
        return new Auswahl(empfaenger, gesperrt, frische);
    }

    @Override
    @Transactional(readOnly = true)
    public int offene() {
        return einladungen().empfaenger().size();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, LaufGast> fuer(Collection<Long> kontoIds) {
        return gaeste(kontoIds, Stand::gegenEinladung);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, LaufGast> fuer(Collection<Long> kontoIds, long letzterLink) {
        return gaeste(kontoIds, s -> s.gegenNeuenLink(letzterLink));
    }

    private Map<Long, LaufGast> gaeste(Collection<Long> kontoIds, Function<Stand, Fehlergrund> hindernis) {
        Map<Long, LaufGast> gaeste = new HashMap<>();
        for (Stand stand : staende(haushalte.findByKontoIdIn(kontoIds))) {
            gaeste.put(stand.konto().id(), stand.laufGast(hindernis.apply(stand)));
        }
        return gaeste;
    }

    /** Nach ID sortiert; wer zwischen den Abfragen geloescht wurde, fehlt. */
    private List<Stand> staende(List<Haushalt> auswahl) {
        List<Haushalt> sortiert = auswahl.stream().sorted(Comparator.comparing(Haushalt::getId)).toList();
        Map<Long, KontoAnsicht> kontoNachId = konten.fuer(sortiert.stream().map(Haushalt::getKontoId).toList())
                .stream().collect(Collectors.toMap(KontoAnsicht::id, Function.identity()));
        Map<Long, LinkStand> links = konten.linkStaende(kontoNachId.keySet());
        List<Stand> staende = new ArrayList<>();
        for (Haushalt haushalt : sortiert) {
            KontoAnsicht konto = kontoNachId.get(haushalt.getKontoId());
            LinkStand link = links.get(haushalt.getKontoId());
            if (konto != null && link != null) {
                staende.add(new Stand(haushalt, konto, link));
            }
        }
        return staende;
    }
}
