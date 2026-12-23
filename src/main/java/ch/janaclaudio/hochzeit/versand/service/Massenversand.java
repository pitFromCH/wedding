package ch.janaclaudio.hochzeit.versand.service;

import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.versand.repository.AuftragStatus;
import ch.janaclaudio.hochzeit.versand.repository.LaufTyp;
import ch.janaclaudio.hochzeit.versand.repository.MailAuftragRepository;
import ch.janaclaudio.hochzeit.versand.repository.MailLauf;
import ch.janaclaudio.hochzeit.versand.repository.MailLaufRepository;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.EtappenZustand;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.Zustand;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Massenversand fuer den Administrator: planen, starten, Testmail und Fortschritt. Den Versand selbst
 * macht der {@link VersandScheduler} ueber {@link Versand} und {@link LaufSteuerung}.
 */
@Service
@PreAuthorize("hasRole('ADMINISTRATOR')")
public class Massenversand {

    private final MailLaufRepository laeufe;
    private final MailAuftragRepository auftraege;
    private final LaufSteuerung steuerung;
    private final Versand versand;
    private final MailVorlagen vorlagen;
    private final Clock uhr;
    private final VersandEigenschaften eigenschaften;

    Massenversand(MailLaufRepository laeufe, MailAuftragRepository auftraege, LaufSteuerung steuerung,
            Versand versand, MailVorlagen vorlagen, Clock uhr, VersandEigenschaften eigenschaften) {
        this.laeufe = laeufe;
        this.auftraege = auftraege;
        this.steuerung = steuerung;
        this.versand = versand;
        this.vorlagen = vorlagen;
        this.uhr = uhr;
        this.eigenschaften = eigenschaften;
    }

    /** Etappen, Dauer und Kontingent fuer einen Lauf, der jetzt starten wuerde. */
    @Transactional(readOnly = true)
    public VersandPlan plan(int empfaenger) {
        return VersandPlan.fuer(empfaenger, eigenschaften.versand(), steuerung.heuteGesendet());
    }

    /** Ob gerade ein Massenlauf laeuft (auch in der Pause und bei erreichtem Kontingent). */
    @Transactional(readOnly = true)
    public boolean laeuft() {
        return laeufe.existsByAktivTrue();
    }

    /**
     * Startet den Einladungslauf mit einem Auftrag pro Empfaenger, ganz oder gar nicht.
     *
     * @throws LaufAktivException wenn schon ein Lauf laeuft
     * @throws IllegalArgumentException ohne Empfaenger
     */
    public long starteEinladungen(List<Empfaenger> empfaenger) {
        return steuerung.starte(LaufTyp.EINLADUNG, empfaenger);
    }

    /** Texte der Einladung in der Sprache, mit dem Vornamen in der Anrede. */
    public MailVorschau einladungVorschau(String vorname, Sprache sprache) {
        return vorlagen.magicLinkVorschau(vorname, sprache, eigenschaften.mail().absender());
    }

    /**
     * Sendet die Einladung sofort als Testmail; der Knopf fuehrt auf die Homepage, ein Link entsteht nie.
     *
     * @param adresse Adresse des eingeloggten Administrators
     */
    public Ausgang sendeTestmail(String adresse, Sprache sprache, String vorname) {
        return versand.sendeTestmailSofort(adresse, sprache, vorname);
    }

    /** Stand des laufenden, sonst des letzten Laufs; leer, wenn es noch keinen gab. */
    @Transactional(readOnly = true)
    public Optional<Fortschritt> fortschritt() {
        return laeufe.findFirstByOrderByIdDesc().map(this::fortschritt);
    }

    private Fortschritt fortschritt(MailLauf lauf) {
        int gesendet = zahl(lauf, AuftragStatus.GESENDET);
        int fehlgeschlagen = zahl(lauf, AuftragStatus.FEHLGESCHLAGEN);
        Instant pauseBis = lauf.getNaechsteEtappeAb();
        Zustand zustand = zustand(lauf, pauseBis);
        Duration rest = zustand == Zustand.PAUSE ? Duration.between(uhr.instant(), pauseBis) : Duration.ZERO;
        return new Fortschritt(lauf.getId(), lauf.getTyp().name(), zustand, lauf.getAnzahl(), gesendet,
                fehlgeschlagen, lauf.getEtappe(), etappen(lauf, gesendet + fehlgeschlagen),
                rest.isNegative() ? Duration.ZERO : rest, eigenschaften.versand().tageskontingent());
    }

    private Zustand zustand(MailLauf lauf, Instant pauseBis) {
        if (!lauf.laeuft()) {
            return Zustand.FERTIG;
        }
        if (steuerung.kontingentErreicht()) {
            return Zustand.KONTINGENT;
        }
        return pauseBis == null ? Zustand.LAEUFT : Zustand.PAUSE;
    }

    private static List<EtappenZustand> etappen(MailLauf lauf, int verarbeitet) {
        int groesse = lauf.getEtappengroesse();
        return IntStream.rangeClosed(1, VersandPlan.etappen(lauf.getAnzahl(), groesse))
                .mapToObj(nummer -> {
                    if (verarbeitet >= Math.min((long) nummer * groesse, lauf.getAnzahl())) {
                        return EtappenZustand.ERLEDIGT;
                    }
                    return nummer <= lauf.getEtappe() ? EtappenZustand.LAUFEND : EtappenZustand.AUSSTEHEND;
                })
                .toList();
    }

    private int zahl(MailLauf lauf, AuftragStatus status) {
        return Math.toIntExact(auftraege.countByLaufIdAndStatusIn(lauf.getId(), List.of(status)));
    }
}
