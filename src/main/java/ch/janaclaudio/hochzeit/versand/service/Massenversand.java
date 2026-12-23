package ch.janaclaudio.hochzeit.versand.service;

import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.versand.repository.AuftragStatus;
import ch.janaclaudio.hochzeit.versand.repository.LaufTyp;
import ch.janaclaudio.hochzeit.versand.repository.MailAuftrag;
import ch.janaclaudio.hochzeit.versand.repository.MailAuftragRepository;
import ch.janaclaudio.hochzeit.versand.repository.MailLauf;
import ch.janaclaudio.hochzeit.versand.repository.MailLaufRepository;
import ch.janaclaudio.hochzeit.versand.repository.Prioritaet;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.EtappenZustand;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.Fehler;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.Zustand;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Massenversand fuer den Administrator: planen, starten, abbrechen, Fehlgeschlagenes erneut
 * senden, Testmail und Fortschritt. Den Versand selbst macht der {@link VersandScheduler} ueber
 * {@link Versand} und {@link LaufSteuerung}.
 */
@Service
@PreAuthorize("hasRole('ADMINISTRATOR')")
public class Massenversand {

    private final MailLaufRepository laeufe;
    private final MailAuftragRepository auftraege;
    private final LaufSteuerung steuerung;
    private final Versand versand;
    private final EinladungsEmpfaenger einladungsEmpfaenger;
    private final NeueLinksEmpfaenger neueLinksEmpfaenger;
    private final MailVorlagen vorlagen;
    private final Clock uhr;
    private final VersandEigenschaften eigenschaften;

    Massenversand(MailLaufRepository laeufe, MailAuftragRepository auftraege, LaufSteuerung steuerung,
            Versand versand, EinladungsEmpfaenger einladungsEmpfaenger, NeueLinksEmpfaenger neueLinksEmpfaenger,
            MailVorlagen vorlagen, Clock uhr, VersandEigenschaften eigenschaften) {
        this.laeufe = laeufe;
        this.auftraege = auftraege;
        this.steuerung = steuerung;
        this.versand = versand;
        this.einladungsEmpfaenger = einladungsEmpfaenger;
        this.neueLinksEmpfaenger = neueLinksEmpfaenger;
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
        return steuerung.starte(LaufTyp.EINLADUNG, empfaenger, steuerung.letzterLink());
    }

    /**
     * Startet einen Lauf „Neue Links“, sonst wie {@link #starteEinladungen}. Wer nach {@code letzterLink} schon
     * anders einen Link bekam oder bekommt, bekommt aus dem Lauf keinen mehr.
     *
     * @param letzterLink {@link #letzterLink()}, gelesen vor der Auswahl der Empfaenger
     */
    public long starteNeueLinks(List<Empfaenger> empfaenger, long letzterLink) {
        return steuerung.starte(LaufTyp.NEUE_LINKS, empfaenger, letzterLink);
    }

    /** Nummer des neuesten Links aller Konten, 0 ohne Links. */
    public long letzterLink() {
        return steuerung.letzterLink();
    }

    /** ID des neuesten Laufs jeder Art, 0 ohne Lauf. */
    @Transactional(readOnly = true)
    public long letzterLauf() {
        return laeufe.findFirstByOrderByIdDesc().map(MailLauf::getId).orElse(0L);
    }

    /**
     * Wessen Mail in diesem Lauf „Neue Links“ nicht hinausging; leer, wenn die ID unbekannt ist, der Lauf noch
     * laeuft, eine andere Art hat oder nicht mehr der neueste ist.
     */
    @Transactional(readOnly = true)
    public Optional<NichtErreicht> nichtErreicht(long laufId) {
        return laeufe.findFirstByOrderByIdDesc()
                .filter(l -> l.getId() == laufId && l.getTyp() == LaufTyp.NEUE_LINKS && !l.laeuft())
                .map(this::nichtErreicht);
    }

    private NichtErreicht nichtErreicht(MailLauf lauf) {
        return new NichtErreicht(auftraege.findByLaufIdAndStatusIn(lauf.getId(),
                        List.of(AuftragStatus.ABGEBROCHEN, AuftragStatus.FEHLGESCHLAGEN)).stream()
                .map(MailAuftrag::getKontoId).collect(Collectors.toSet()), lauf.getLetzterLink());
    }

    /** Texte der Mail in der Sprache, mit dem Vornamen in der Anrede. */
    public MailVorschau mailVorschau(LinkText text, String vorname, Sprache sprache) {
        return vorlagen.magicLinkVorschau(text, vorname, sprache, eigenschaften.mail().absender());
    }

    /**
     * Sendet die Mail mit diesem Text sofort als Testmail; der Knopf fuehrt auf die Homepage, ein Link entsteht nie.
     *
     * @param adresse Adresse des eingeloggten Administrators
     */
    public Ausgang sendeTestmail(LinkText text, String adresse, Sprache sprache, String vorname) {
        return versand.sendeTestmailSofort(text, adresse, sprache, vorname);
    }

    /**
     * Wie viele Empfaenger ein Abbruch jetzt noch traefe (Rueckfrage); 0, wenn der Lauf fertig, abgebrochen oder
     * unbekannt ist.
     */
    @Transactional(readOnly = true)
    public int offeneImLauf(long laufId) {
        return Math.toIntExact(auftraege.countByLaufIdAndPrioritaetAndStatus(laufId, Prioritaet.MASSE,
                AuftragStatus.OFFEN));
    }

    /** Warum es in diesem Lauf nichts abzubrechen gibt; nur sinnvoll, wenn {@link #offeneImLauf} 0 ist. */
    @Transactional(readOnly = true)
    public AbbruchErgebnis nichtsAbzubrechen(long laufId) {
        return steuerung.nichtsAbgebrochen(laufId);
    }

    /**
     * Bricht genau diesen Lauf sofort ab. Nur eine schon begonnene Mail geht noch hinaus; einzelne Mails und andere
     * Laeufe bleiben unberuehrt.
     */
    public AbbruchErgebnis abbrechen(long laufId) {
        return steuerung.brichAb(laufId);
    }

    /**
     * Sendet eine fehlgeschlagene Mail eines Laufs sofort nochmals, an die aktuelle Adresse und mit dem aktuellen
     * Vornamen. Wer inzwischen eingeladen, gesperrt oder geloescht ist, ein Passwort oder (bei neuen Links)
     * schon einen neueren Link hat, bekommt nichts. Zwei gleichzeitige Aufrufe senden eine Mail und melden denselben
     * Ausgang. Bewusst ohne Transaktion: der Versand arbeitet in eigenen.
     */
    public ErneutErgebnis erneutSenden(long auftragId) {
        MailAuftrag auftrag = auftraege.findById(auftragId).filter(a -> a.getLaufId() != null).orElse(null);
        if (auftrag == null) {
            return ErneutErgebnis.nichtGesendet(null, null, Fehlergrund.SONST);
        }
        MailLauf lauf = laeufe.findById(auftrag.getLaufId()).orElseThrow();
        String typ = lauf.getTyp().name();
        LaufGast gast = gaeste(lauf, List.of(auftrag.getKontoId())).get(auftrag.getKontoId());
        if (gast == null) {
            return ErneutErgebnis.nichtGesendet(typ, null, Fehlergrund.GELOESCHT);
        }
        AuftragStatus status = auftrag.getStatus();
        if (status == AuftragStatus.GESENDET || status == AuftragStatus.ABGEBROCHEN) {
            return ErneutErgebnis.nichtGesendet(typ, gast.anzeigename(),
                    gast.hindernis() == null ? Fehlergrund.SONST : gast.hindernis());
        }
        if (status == AuftragStatus.FEHLGESCHLAGEN) {
            // Hat ein gleichzeitiger Klick den Gast eben eingeladen, gilt dessen Ausgang.
            if (gast.hindernis() != null && unveraendert(auftrag)) {
                return ErneutErgebnis.nichtGesendet(typ, gast.anzeigename(), gast.hindernis());
            }
            versand.gibErneutFrei(auftragId, auftrag.getVersion(), gast.vorname());
        } else if (auftrag.getPrioritaet() == Prioritaet.MASSE) {
            // Kommt im Lauf noch dran; sofort gesendet, umginge die Mail Etappe, Pause und Kontingent.
            return new ErneutErgebnis(ErneutErgebnis.Art.IM_LAUF, typ, gast.anzeigename(), null);
        }
        return switch (versand.sendeSofort(auftragId)) {
            case GESENDET -> new ErneutErgebnis(ErneutErgebnis.Art.GESENDET, typ, gast.anzeigename(), null);
            case OFFEN -> new ErneutErgebnis(ErneutErgebnis.Art.NOCH_UNTERWEGS, typ, gast.anzeigename(), null);
            case FEHLGESCHLAGEN -> ErneutErgebnis.nichtGesendet(typ, gast.anzeigename(), auftraege.findById(auftragId)
                    .map(a -> Fehlergrund.von(a.getFehler())).orElse(Fehlergrund.SONST));
        };
    }

    private boolean unveraendert(MailAuftrag auftrag) {
        return auftraege.findById(auftrag.getId()).filter(a -> a.getVersion() == auftrag.getVersion()).isPresent();
    }

    /** Ohne {@code default}: ein neuer {@link LaufTyp} muss hier sagen, wer seine Mails noch braucht. */
    private Map<Long, LaufGast> gaeste(MailLauf lauf, Collection<Long> kontoIds) {
        return switch (lauf.getTyp()) {
            case EINLADUNG -> einladungsEmpfaenger.fuer(kontoIds);
            case NEUE_LINKS -> neueLinksEmpfaenger.fuer(kontoIds, lauf.getLetzterLink());
        };
    }

    /** An wie viele Gaeste „An die offenen n Empfaenger senden“ nach diesem Lauf ginge. */
    private int offeneEmpfaenger(MailLauf lauf) {
        return switch (lauf.getTyp()) {
            case EINLADUNG -> einladungsEmpfaenger.offene();
            // Nur dieser Lauf: alle uebrigen mit offenem Link haben ihren neuen eben bekommen.
            case NEUE_LINKS -> (int) gaeste(lauf, nichtErreicht(lauf).kontoIds()).values().stream()
                    .filter(g -> g.hindernis() == null).count();
        };
    }

    /** Stand des laufenden, sonst des letzten Laufs; leer, wenn es noch keinen gab. */
    @Transactional(readOnly = true)
    public Optional<Fortschritt> fortschritt() {
        return laeufe.findFirstByOrderByIdDesc().map(this::fortschritt);
    }

    private Fortschritt fortschritt(MailLauf lauf) {
        int gesendet = zahl(lauf, AuftragStatus.GESENDET);
        int verarbeitet = Math.toIntExact(auftraege.verarbeitetImLauf(lauf.getId()));
        boolean abgebrochen = auftraege.existsByLaufIdAndStatus(lauf.getId(), AuftragStatus.ABGEBROCHEN);
        List<Fehler> fehler = fehler(lauf);
        // Nach einem Lauf ohne Fehler gibt es nichts nachzuholen.
        boolean unvollstaendig = !lauf.laeuft() && (abgebrochen || !fehler.isEmpty());
        Instant pauseBis = lauf.getNaechsteEtappeAb();
        Zustand zustand = zustand(lauf, abgebrochen, pauseBis);
        Duration rest = zustand == Zustand.PAUSE ? Duration.between(uhr.instant(), pauseBis) : Duration.ZERO;
        return new Fortschritt(lauf.getId(), lauf.getTyp().name(), zustand, lauf.getAnzahl(), gesendet,
                verarbeitet, lauf.getEtappe(), etappen(lauf, verarbeitet, abgebrochen),
                rest.isNegative() ? Duration.ZERO : rest, eigenschaften.versand().tageskontingent(), fehler,
                offeneImLauf(lauf.getId()), unvollstaendig ? offeneEmpfaenger(lauf) : 0);
    }

    private List<Fehler> fehler(MailLauf lauf) {
        List<MailAuftrag> fehlgeschlagen =
                auftraege.findByLaufIdAndStatusOrderById(lauf.getId(), AuftragStatus.FEHLGESCHLAGEN);
        if (fehlgeschlagen.isEmpty()) {
            return List.of();
        }
        Map<Long, LaufGast> gaeste =
                gaeste(lauf, fehlgeschlagen.stream().map(MailAuftrag::getKontoId).toList());
        return fehlgeschlagen.stream()
                .map(a -> new Fehler(a.getId(), gaeste.get(a.getKontoId()), Fehlergrund.von(a.getFehler())))
                .toList();
    }

    private Zustand zustand(MailLauf lauf, boolean abgebrochen, Instant pauseBis) {
        if (!lauf.laeuft()) {
            return abgebrochen ? Zustand.ABGEBROCHEN : Zustand.FERTIG;
        }
        if (abgebrochen) {
            return Zustand.WIRD_ABGEBROCHEN;
        }
        if (steuerung.kontingentErreicht()) {
            return Zustand.KONTINGENT;
        }
        return pauseBis == null ? Zustand.LAEUFT : Zustand.PAUSE;
    }

    private static List<EtappenZustand> etappen(MailLauf lauf, int verarbeitet, boolean abgebrochen) {
        int groesse = lauf.getEtappengroesse();
        return IntStream.rangeClosed(1, VersandPlan.etappen(lauf.getAnzahl(), groesse))
                .mapToObj(nummer -> {
                    if (verarbeitet >= Math.min((long) nummer * groesse, lauf.getAnzahl())) {
                        return EtappenZustand.ERLEDIGT;
                    }
                    if (abgebrochen) {
                        return EtappenZustand.ABGEBROCHEN;
                    }
                    return nummer <= lauf.getEtappe() ? EtappenZustand.LAUFEND : EtappenZustand.AUSSTEHEND;
                })
                .toList();
    }

    private int zahl(MailLauf lauf, AuftragStatus status) {
        return Math.toIntExact(auftraege.countByLaufIdAndStatus(lauf.getId(), status));
    }
}
