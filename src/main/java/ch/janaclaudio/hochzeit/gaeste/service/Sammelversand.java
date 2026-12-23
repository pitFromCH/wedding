package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.common.VorschauEigenschaften;
import ch.janaclaudio.hochzeit.gaeste.service.SammelVorschau.SprachAnzahl;
import ch.janaclaudio.hochzeit.versand.service.Ausgang;
import ch.janaclaudio.hochzeit.versand.service.Empfaenger;
import ch.janaclaudio.hochzeit.versand.service.LaufAktivException;
import ch.janaclaudio.hochzeit.versand.service.LinkText;
import ch.janaclaudio.hochzeit.versand.service.Massenversand;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

/**
 * Gesammelte Mails aus der Gaeste-Liste ({@link SammelArt}): Vorschau, Testmail und Start des Massenlaufs in
 * {@link Massenversand}, fuer alle Arten derselbe Ablauf. Wer die Mail bekommt, sagt {@link LinkEmpfaenger}. Logs
 * enthalten nie Namen oder E-Mail.
 */
@Service
@PreAuthorize("hasRole('ADMINISTRATOR')")
public class Sammelversand {

    private static final Logger LOG = LoggerFactory.getLogger(Sammelversand.class);

    private final LinkEmpfaenger gaeste;
    private final Massenversand massenversand;
    private final VorschauEigenschaften gate;
    /** Empfaenger lesen und Lauf anlegen nacheinander (eine App-Instanz), sonst sieht ein zweiter Klick sie noch. */
    private final ReentrantLock start = new ReentrantLock();

    Sammelversand(LinkEmpfaenger gaeste, Massenversand massenversand, VorschauEigenschaften gate) {
        this.gaeste = gaeste;
        this.massenversand = massenversand;
        this.gate = gate;
    }

    /**
     * @param gewaehlt Sprache der Mailvorschau, leer fuer die erste mit Empfaengern
     * @throws NachsendenVeraltetException wenn die Auswahl einen Lauf nennt, der nicht mehr der neueste ist
     */
    public SammelVorschau vorschau(SammelAuswahl auswahl, Optional<Sprache> gewaehlt) {
        LinkEmpfaenger.Auswahl gewaehlte = auswahl(auswahl);
        List<LinkEmpfaenger.Empfaenger> empfaenger = gewaehlte.empfaenger();
        List<SprachAnzahl> sprachen = Arrays.stream(Sprache.values())
                .map(s -> new SprachAnzahl(s, (int) empfaenger.stream().filter(g -> g.sprache() == s).count()))
                .toList();
        Sprache sprache = sprache(gewaehlt, empfaenger);
        return new SammelVorschau(massenversand.plan(empfaenger.size()), gewaehlte.gesperrt(), gewaehlte.frische(),
                sprachen,
                beispiel(empfaenger, sprache)
                        .map(g -> massenversand.mailVorschau(text(auswahl.art()), g.vorname(), sprache)).orElse(null),
                stand(auswahl.art(), empfaenger), massenversand.laeuft(), gate.aktiv());
    }

    /**
     * Startet den Massenlauf, wenn die Empfaenger noch dieselben sind wie in der Vorschau.
     *
     * @param stand {@link SammelVorschau#stand()} der bestaetigten Vorschau
     * @throws LaufAktivException wenn schon ein Massenlauf laeuft, egal welcher Art
     * @throws NachsendenVeraltetException wenn die Auswahl einen Lauf nennt, der nicht mehr der neueste ist
     * @throws EmpfaengerGeaendertException wenn jemand dazukam oder wegfiel, bei neuen Links auch wenn jemand anders
     *         schon einen bekam, oder wenn niemand mehr uebrig ist
     */
    public void starten(SammelAuswahl auswahl, String stand) {
        start.lock();
        try {
            if (massenversand.laeuft()) {
                throw new LaufAktivException();
            }
            // Vor der Auswahl: ein Link, der dazwischen entsteht, faellt dann im Stand auf, ein spaeterer im Lauf.
            long letzterLink = massenversand.letzterLink();
            List<LinkEmpfaenger.Empfaenger> gewaehlte = auswahl(auswahl).empfaenger();
            if (gewaehlte.isEmpty() || !stand(auswahl.art(), gewaehlte).equals(stand)) {
                throw new EmpfaengerGeaendertException();
            }
            List<Empfaenger> empfaenger = gewaehlte.stream()
                    .map(g -> new Empfaenger(g.kontoId(), g.vorname())).toList();
            long lauf = switch (auswahl.art()) {
                case EINLADUNG -> massenversand.starteEinladungen(empfaenger);
                case NEUE_LINKS -> massenversand.starteNeueLinks(empfaenger, letzterLink);
            };
            LOG.info("{} an {} Gaeste beauftragt (Lauf {})", auswahl.art(), empfaenger.size(), lauf);
        } finally {
            start.unlock();
        }
    }

    /**
     * Sendet die Mail in der Sprache an die Adresse, mit dem Vornamen des Beispielempfaengers.
     *
     * @return Ausgang, leer ohne Empfaenger (dann gibt es kein Beispiel)
     * @throws NachsendenVeraltetException wenn die Auswahl einen Lauf nennt, der nicht mehr der neueste ist
     */
    public Optional<Ausgang> testmail(SammelAuswahl auswahl, Optional<Sprache> gewaehlt, String adresse) {
        List<LinkEmpfaenger.Empfaenger> empfaenger = auswahl(auswahl).empfaenger();
        Sprache sprache = sprache(gewaehlt, empfaenger);
        return beispiel(empfaenger, sprache)
                .map(g -> massenversand.sendeTestmail(text(auswahl.art()), adresse, sprache, g.vorname()));
    }

    private LinkEmpfaenger.Auswahl auswahl(SammelAuswahl auswahl) {
        if (auswahl.nachLauf() != null) {
            return gaeste.neueLinks(massenversand.nichtErreicht(auswahl.nachLauf())
                    .orElseThrow(NachsendenVeraltetException::new));
        }
        return switch (auswahl.art()) {
            case EINLADUNG -> gaeste.einladungen();
            case NEUE_LINKS -> gaeste.neueLinks();
        };
    }

    private static LinkText text(SammelArt art) {
        return switch (art) {
            case EINLADUNG -> LinkText.EINLADUNG;
            case NEUE_LINKS -> LinkText.NEUER_LINK;
        };
    }

    private static Sprache sprache(Optional<Sprache> gewaehlt, List<LinkEmpfaenger.Empfaenger> empfaenger) {
        return gewaehlt.orElseGet(() -> empfaenger.stream().map(LinkEmpfaenger.Empfaenger::sprache)
                .min(Comparator.naturalOrder()).orElse(Sprache.STANDARD));
    }

    /** Erster Empfaenger mit der Sprache, sonst irgendeiner. */
    private static Optional<LinkEmpfaenger.Empfaenger> beispiel(List<LinkEmpfaenger.Empfaenger> empfaenger,
            Sprache sprache) {
        return empfaenger.stream().filter(g -> g.sprache() == sprache).findFirst()
                .or(() -> empfaenger.stream().findFirst());
    }

    /**
     * SHA-256 ueber die Konto-IDs: aendert sich auch, wenn einer dazukommt und ein anderer wegfaellt. Bei neuen Links
     * dazu der neueste Link jedes Kontos, damit der Lauf keinen ersetzt, den die Vorschau nicht kannte, und der
     * neueste Lauf: Danach sind dieselben Gaeste wieder Empfaenger, und eine nochmals abgeschickte Bestaetigung
     * (Doppelklick, „Zurueck“ im Browser) startete sonst einen zweiten Lauf an alle, auch wenn keine Mail hinausging.
     */
    private String stand(SammelArt art, List<LinkEmpfaenger.Empfaenger> empfaenger) {
        String inhalt = switch (art) {
            case EINLADUNG -> liste(empfaenger, g -> String.valueOf(g.kontoId()));
            case NEUE_LINKS -> "neue-links:" + massenversand.letzterLauf() + ":"
                    + liste(empfaenger, g -> g.kontoId() + "/" + g.linkId());
        };
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(inhalt.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 fehlt", e);
        }
    }

    private static String liste(List<LinkEmpfaenger.Empfaenger> empfaenger,
            Function<LinkEmpfaenger.Empfaenger, String> eintrag) {
        return empfaenger.stream().sorted(Comparator.comparing(LinkEmpfaenger.Empfaenger::kontoId)).map(eintrag)
                .collect(Collectors.joining(","));
    }
}
