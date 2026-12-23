package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.repository.Einladungsstatus;
import ch.janaclaudio.hochzeit.gaeste.repository.Haushalt;
import ch.janaclaudio.hochzeit.gaeste.repository.HaushaltRepository;
import ch.janaclaudio.hochzeit.versand.service.EinladungsEmpfaenger;
import ch.janaclaudio.hochzeit.versand.service.Fehlergrund;
import ch.janaclaudio.hochzeit.zugang.service.KontoAnsicht;
import ch.janaclaudio.hochzeit.zugang.service.KontoVerwaltung;
import ch.janaclaudio.hochzeit.zugang.service.LinkStand;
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
 * Die eine Quelle dafuer, wer eine Einladung bekommt: nicht gesperrt und Status „Nicht eingeladen“. Fuer Vorschau
 * und Start ({@link Einladungen}) und als {@link EinladungsEmpfaenger} fuer Fehlerliste, erneutes Senden und
 * „offene Empfaenger“ in versand.
 */
@Service
@PreAuthorize("hasRole('ADMINISTRATOR')")
class Einladbare implements EinladungsEmpfaenger {

    private final HaushaltRepository haushalte;
    private final KontoVerwaltung konten;

    Einladbare(HaushaltRepository haushalte, KontoVerwaltung konten) {
        this.haushalte = haushalte;
        this.konten = konten;
    }

    /** Nicht eingeladene Gaeste, getrennt nach „bekommt eine Einladung“ und gesperrt. */
    record Auswahl(List<Empfaenger> empfaenger, int gesperrt) {
    }

    record Empfaenger(long kontoId, String vorname, Sprache sprache) {

        @Override
        public String toString() {
            return "Empfaenger[kontoId=" + kontoId + "]";
        }
    }

    /** Ein Gast mit Konto und Einladungsstatus aus zugang. */
    private record Stand(Haushalt haushalt, KontoAnsicht konto, Einladungsstatus status) {

        /** Warum der Gast keine Einladung bekommt, {@code null}, wenn er einladbar ist. */
        Fehlergrund hindernis() {
            if (konto.gesperrt()) {
                return Fehlergrund.GESPERRT;
            }
            return switch (status) {
                case NICHT_EINGELADEN -> null;
                case PASSWORT_GESETZT -> Fehlergrund.PASSWORT_GESETZT;
                case LINK_OFFEN, LINK_ABGELAUFEN -> Fehlergrund.SCHON_EINGELADEN;
            };
        }
    }

    @Transactional(readOnly = true)
    public Auswahl auswahl() {
        List<Empfaenger> empfaenger = new ArrayList<>();
        int gesperrt = 0;
        for (Stand stand : staende(haushalte.findAll())) {
            if (stand.hindernis() == null) {
                empfaenger.add(new Empfaenger(stand.konto().id(), stand.haushalt().getVorname(),
                        stand.konto().sprache()));
            } else if (stand.konto().gesperrt() && stand.status() == Einladungsstatus.NICHT_EINGELADEN) {
                gesperrt++;
            }
        }
        return new Auswahl(empfaenger, gesperrt);
    }

    @Override
    @Transactional(readOnly = true)
    public int offene() {
        return auswahl().empfaenger().size();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Gast> fuer(Collection<Long> kontoIds) {
        Map<Long, Gast> gaeste = new HashMap<>();
        for (Stand stand : staende(haushalte.findByKontoIdIn(kontoIds))) {
            Haushalt haushalt = stand.haushalt();
            gaeste.put(stand.konto().id(), new Gast(haushalt.getId(), haushalt.getVorname(), haushalt.getName(),
                    stand.konto().email(), stand.hindernis()));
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
                staende.add(new Stand(haushalt, konto, GaesteVerwaltung.einladungsstatus(link)));
            }
        }
        return staende;
    }
}
