package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.common.VorschauEigenschaften;
import ch.janaclaudio.hochzeit.gaeste.repository.Einladungsstatus;
import ch.janaclaudio.hochzeit.gaeste.repository.Haushalt;
import ch.janaclaudio.hochzeit.gaeste.repository.HaushaltRepository;
import ch.janaclaudio.hochzeit.gaeste.service.EinladungsVorschau.SprachAnzahl;
import ch.janaclaudio.hochzeit.versand.service.Ausgang;
import ch.janaclaudio.hochzeit.versand.service.Empfaenger;
import ch.janaclaudio.hochzeit.versand.service.LaufAktivException;
import ch.janaclaudio.hochzeit.versand.service.Massenversand;
import ch.janaclaudio.hochzeit.zugang.service.KontoAnsicht;
import ch.janaclaudio.hochzeit.zugang.service.KontoVerwaltung;
import ch.janaclaudio.hochzeit.zugang.service.LinkStand;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

/**
 * Einladungen an alle nicht gesperrten Gaeste mit Status „Nicht eingeladen“: Vorschau, Testmail und Start
 * des Massenlaufs in {@link Massenversand}. Logs enthalten nie Namen oder E-Mail.
 */
@Service
@PreAuthorize("hasRole('ADMINISTRATOR')")
public class Einladungen {

    private static final Logger LOG = LoggerFactory.getLogger(Einladungen.class);

    private final HaushaltRepository haushalte;
    private final KontoVerwaltung konten;
    private final Massenversand massenversand;
    private final VorschauEigenschaften gate;
    /** Empfaenger lesen und Lauf anlegen nacheinander (eine App-Instanz), sonst sieht ein zweiter Klick sie noch. */
    private final ReentrantLock start = new ReentrantLock();

    Einladungen(HaushaltRepository haushalte, KontoVerwaltung konten, Massenversand massenversand,
            VorschauEigenschaften gate) {
        this.haushalte = haushalte;
        this.konten = konten;
        this.massenversand = massenversand;
        this.gate = gate;
    }

    /** Nicht eingeladene Gaeste, getrennt nach „bekommt eine Einladung“ und gesperrt. */
    private record Auswahl(List<Gast> empfaenger, int gesperrt) {
    }

    private record Gast(long kontoId, String vorname, Sprache sprache) {
    }

    /** @param gewaehlt Sprache der Mailvorschau, leer fuer die erste mit Empfaengern */
    public EinladungsVorschau vorschau(Optional<Sprache> gewaehlt) {
        Auswahl auswahl = auswahl();
        List<Gast> empfaenger = auswahl.empfaenger();
        List<SprachAnzahl> sprachen = Arrays.stream(Sprache.values())
                .map(s -> new SprachAnzahl(s, (int) empfaenger.stream().filter(g -> g.sprache() == s).count()))
                .toList();
        Sprache sprache = sprache(gewaehlt, empfaenger);
        return new EinladungsVorschau(massenversand.plan(empfaenger.size()), auswahl.gesperrt(), sprachen,
                beispiel(empfaenger, sprache)
                        .map(g -> massenversand.einladungVorschau(g.vorname(), sprache)).orElse(null),
                stand(empfaenger), massenversand.laeuft(), gate.aktiv());
    }

    /**
     * Startet den Massenlauf, wenn die Empfaenger noch dieselben sind wie in der Vorschau.
     *
     * @param stand {@link EinladungsVorschau#stand()} der bestaetigten Vorschau
     * @throws LaufAktivException wenn schon ein Massenlauf laeuft
     * @throws EmpfaengerGeaendertException wenn jemand dazukam oder wegfiel oder niemand mehr uebrig ist
     */
    public void starten(String stand) {
        start.lock();
        try {
            if (massenversand.laeuft()) {
                throw new LaufAktivException();
            }
            List<Gast> empfaenger = auswahl().empfaenger();
            if (empfaenger.isEmpty() || !stand(empfaenger).equals(stand)) {
                throw new EmpfaengerGeaendertException();
            }
            long lauf = massenversand.starteEinladungen(empfaenger.stream()
                    .map(g -> new Empfaenger(g.kontoId(), g.vorname())).toList());
            LOG.info("Einladungen an {} Gaeste beauftragt (Lauf {})", empfaenger.size(), lauf);
        } finally {
            start.unlock();
        }
    }

    /**
     * Sendet die Einladung in der Sprache an die Adresse, mit dem Vornamen des Beispielempfaengers.
     *
     * @return Ausgang, leer ohne Empfaenger (dann gibt es kein Beispiel)
     */
    public Optional<Ausgang> testmail(Optional<Sprache> gewaehlt, String adresse) {
        List<Gast> empfaenger = auswahl().empfaenger();
        Sprache sprache = sprache(gewaehlt, empfaenger);
        return beispiel(empfaenger, sprache).map(g -> massenversand.sendeTestmail(adresse, sprache, g.vorname()));
    }

    private Auswahl auswahl() {
        List<Haushalt> alle = haushalte.findAll().stream()
                .sorted(Comparator.comparing(Haushalt::getId)).toList();
        Map<Long, KontoAnsicht> kontoNachId = konten.fuer(alle.stream().map(Haushalt::getKontoId).toList())
                .stream().collect(Collectors.toMap(KontoAnsicht::id, Function.identity()));
        Map<Long, LinkStand> staende = konten.linkStaende(kontoNachId.keySet());
        List<Gast> empfaenger = new ArrayList<>();
        int gesperrt = 0;
        for (Haushalt haushalt : alle) {
            KontoAnsicht konto = kontoNachId.get(haushalt.getKontoId());
            LinkStand stand = staende.get(haushalt.getKontoId());
            // Zwischen den Abfragen geloescht: kein Empfaenger.
            if (konto == null || stand == null
                    || GaesteVerwaltung.einladungsstatus(stand) != Einladungsstatus.NICHT_EINGELADEN) {
                continue;
            }
            if (konto.gesperrt()) {
                gesperrt++;
            } else {
                empfaenger.add(new Gast(konto.id(), haushalt.getVorname(), konto.sprache()));
            }
        }
        return new Auswahl(empfaenger, gesperrt);
    }

    private static Sprache sprache(Optional<Sprache> gewaehlt, List<Gast> empfaenger) {
        return gewaehlt.orElseGet(() -> empfaenger.stream().map(Gast::sprache)
                .min(Comparator.naturalOrder()).orElse(Sprache.STANDARD));
    }

    /** Erster Empfaenger mit der Sprache, sonst irgendeiner. */
    private static Optional<Gast> beispiel(List<Gast> empfaenger, Sprache sprache) {
        return empfaenger.stream().filter(g -> g.sprache() == sprache).findFirst()
                .or(() -> empfaenger.stream().findFirst());
    }

    /** SHA-256 ueber die Konto-IDs: aendert sich auch, wenn einer dazukommt und ein anderer wegfaellt. */
    private static String stand(List<Gast> empfaenger) {
        String ids = empfaenger.stream().map(Gast::kontoId).sorted().map(String::valueOf)
                .collect(Collectors.joining(","));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(ids.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 fehlt", e);
        }
    }
}
