package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.gaeste.repository.Einladungsstatus;
import ch.janaclaudio.hochzeit.gaeste.repository.Haushalt;
import ch.janaclaudio.hochzeit.gaeste.repository.HaushaltRepository;
import ch.janaclaudio.hochzeit.versand.service.Ausgang;
import ch.janaclaudio.hochzeit.versand.service.Versand;
import ch.janaclaudio.hochzeit.zugang.service.KontoAnsicht;
import ch.janaclaudio.hochzeit.zugang.service.KontoDaten;
import ch.janaclaudio.hochzeit.zugang.service.KontoVerwaltung;
import ch.janaclaudio.hochzeit.zugang.service.KontoWirdGeloescht;
import ch.janaclaudio.hochzeit.zugang.service.LinkStand;
import java.text.Collator;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gaeste (Haushalt mit genau einem Konto) erfassen, aendern, sperren, reaktivieren, loeschen und
 * auflisten. Haushalt und Konto werden in einer Transaktion gespeichert; das Konto nur ueber
 * {@link KontoVerwaltung}. Beim Loeschen geht {@link KontoWirdGeloescht} voraus. Der Einladungsstatus
 * wird aus zugang berechnet ({@link KontoVerwaltung#linkStaende}); neue Links gehen ueber
 * {@link Versand}.
 * Filtern, Suchen und Sortieren geschehen im Speicher (bis rund 200 Haushalte). Logs enthalten
 * nie Namen oder E-Mail.
 */
@Service
@PreAuthorize("hasRole('ADMINISTRATOR')")
public class GaesteVerwaltung {

    private static final Logger LOG = LoggerFactory.getLogger(GaesteVerwaltung.class);

    /** Anzeigereihenfolge der Rollen-Kuerzel: A, H, F, W, AD (ADMINISTRATOR immer zuletzt). */
    public static final List<Rolle> ROLLEN_REIHENFOLGE = Stream.concat(
            Arrays.stream(Rolle.values()).filter(r -> r != Rolle.ADMINISTRATOR), Stream.of(Rolle.ADMINISTRATOR))
            .toList();

    /** Sortierschluessel fuer gesperrte Gaeste in der Spalte Einladung. */
    private static final String GESPERRT = "GESPERRT";

    private final HaushaltRepository haushalte;
    private final KontoVerwaltung konten;
    private final Clock uhr;
    private final ApplicationEventPublisher ereignisse;
    private final Versand versand;

    GaesteVerwaltung(HaushaltRepository haushalte, KontoVerwaltung konten, Clock uhr,
            ApplicationEventPublisher ereignisse, Versand versand) {
        this.haushalte = haushalte;
        this.konten = konten;
        this.uhr = uhr;
        this.ereignisse = ereignisse;
        this.versand = versand;
    }

    /**
     * Legt Haushalt und Konto (ohne Passwort, Status nicht eingeladen) an.
     *
     * @throws EmailVergebenException wenn ein Konto die E-Mail schon hat
     */
    @Transactional
    public GastAnsicht erfassen(GastDaten daten) {
        if (konten.emailVergeben(daten.email(), null)) {
            throw new EmailVergebenException();
        }
        long kontoId = konten.anlegen(kontoDaten(daten));
        Haushalt haushalt = haushalte.saveAndFlush(
                new Haushalt(daten.name().strip(), daten.vorname().strip(), kontoId, uhr.instant()));
        LOG.info("Haushalt {} erfasst", haushalt.getId());
        return ansicht(haushalt, konten.fuer(List.of(kontoId)).getFirst());
    }

    /**
     * Aendert Haushalt und Konto, wenn beide Versionen noch stimmen; sonst wird nichts gespeichert.
     *
     * @throws GastNichtGefundenException bei unbekannter ID
     * @throws GastKonfliktException wenn Haushalt oder Konto inzwischen geaendert wurden
     * @throws EmailVergebenException wenn ein anderes Konto die E-Mail schon hat
     */
    @Transactional
    public GastAnsicht aendern(long id, long haushaltVersion, long kontoVersion, GastDaten daten) {
        Haushalt haushalt = haushalte.findById(id).orElseThrow(() -> new GastNichtGefundenException(id));
        if (haushalt.getVersion() != haushaltVersion) {
            throw new GastKonfliktException(null);
        }
        if (konten.emailVergeben(daten.email(), haushalt.getKontoId())) {
            throw new EmailVergebenException();
        }
        try {
            KontoAnsicht konto = konten.aendern(haushalt.getKontoId(), kontoVersion, kontoDaten(daten));
            haushalt.aendereNamen(daten.name().strip(), daten.vorname().strip());
            haushalte.flush();
            LOG.info("Haushalt {} geaendert", id);
            return ansicht(haushalt, konto);
        } catch (OptimisticLockingFailureException e) {
            throw new GastKonfliktException(e);
        }
    }

    /**
     * Sperrt das Konto des Gasts (idempotent, ohne Versionspruefung); seine Sessions enden nach dem
     * Commit.
     *
     * @throws GastNichtGefundenException bei unbekannter ID
     */
    @Transactional
    public GastAnsicht sperren(long id) {
        Haushalt haushalt = haushalt(id);
        KontoAnsicht konto = konten.sperren(haushalt.getKontoId());
        LOG.info("Haushalt {} gesperrt", id);
        return ansicht(haushalt, konto);
    }

    /**
     * Hebt die Sperre auf und setzt die Fehlversuche auf null (idempotent).
     *
     * @throws GastNichtGefundenException bei unbekannter ID
     */
    @Transactional
    public GastAnsicht reaktivieren(long id) {
        Haushalt haushalt = haushalt(id);
        KontoAnsicht konto = konten.reaktivieren(haushalt.getKontoId());
        LOG.info("Haushalt {} reaktiviert", id);
        return ansicht(haushalt, konto);
    }

    /**
     * Loescht Haushalt und Konto samt Rollen in einer Transaktion. Zuerst wird
     * {@link KontoWirdGeloescht} synchron veroeffentlicht; wirft ein Listener, wird nichts geloescht.
     *
     * @throws GastNichtGefundenException bei unbekannter ID
     */
    @Transactional
    public void loeschen(long id) {
        Haushalt haushalt = haushalt(id);
        long kontoId = haushalt.getKontoId();
        ereignisse.publishEvent(new KontoWirdGeloescht(kontoId));
        haushalte.delete(haushalt);
        haushalte.flush();
        konten.loeschen(kontoId);
        LOG.info("Haushalt {} und Konto {} geloescht", id, kontoId);
    }

    /**
     * Sendet dem Gast sofort einen neuen persoenlichen Link (EINZEL-Auftrag im versand, aeltere Links
     * werden erst mit dem erfolgreichen Versand ungueltig). Gesperrte Gaeste bekommen nichts. Wer schon
     * ein Passwort hat, erhaelt die Mail zum Zuruecksetzen; das bisherige gilt, bis ein neues gesetzt ist.
     * Wer noch keines hat, aber schon einmal einen Link bekam, erhaelt den Text „Neuer Link“ statt der
     * Einladung. Bewusst ohne Transaktion: der Versand arbeitet in eigenen Transaktionen.
     *
     * @throws GastNichtGefundenException bei unbekannter ID
     */
    public LinkVersand neuenLinkSenden(long id) {
        Haushalt haushalt = haushalt(id);
        String anzeigename = haushalt.getVorname() + " " + haushalt.getName();
        KontoAnsicht konto = konten.fuer(List.of(haushalt.getKontoId())).stream().findFirst()
                .orElseThrow(() -> new GastNichtGefundenException(id));
        if (konto.gesperrt()) {
            LOG.info("Haushalt {}: kein Link, Konto gesperrt", id);
            return new LinkVersand(LinkErgebnis.GESPERRT, anzeigename);
        }
        Ausgang ausgang = stand(konto).zustand() == LinkStand.Zustand.PASSWORT_GESETZT
                ? versand.sendePasswortLinkSofort(konto.id())
                : versand.sendeLinkSofort(konto.id(), haushalt.getVorname());
        LOG.info("Haushalt {}: neuer Link {}", id, ausgang);
        return new LinkVersand(switch (ausgang) {
            case GESENDET -> LinkErgebnis.GESENDET;
            case FEHLGESCHLAGEN -> LinkErgebnis.FEHLGESCHLAGEN;
            case OFFEN -> LinkErgebnis.NOCH_UNTERWEGS;
        }, anzeigename);
    }

    @Transactional(readOnly = true)
    public Optional<GastAnsicht> finde(long id) {
        return haushalte.findById(id)
                .flatMap(h -> konten.fuer(List.of(h.getKontoId())).stream().findFirst().map(k -> ansicht(h, k)));
    }

    /** Anzahl Haushalte (Sidebar). */
    @Transactional(readOnly = true)
    public long anzahl() {
        return haushalte.count();
    }

    /**
     * Gaeste im Filter, deren Name, Vorname oder E-Mail die Suche enthaelt (ohne Gross-/Klein-
     * schreibung), sortiert. Die Trefferzahlen je Filter beruecksichtigen die Suche nicht.
     */
    @Transactional(readOnly = true)
    public GaesteListe liste(GaesteFilter filter, String suche, Sortierung sortierung, Richtung richtung) {
        List<Haushalt> alle = haushalte.findAll();
        Map<Long, KontoAnsicht> kontoNachId = konten.fuer(alle.stream().map(Haushalt::getKontoId).toList())
                .stream()
                .collect(Collectors.toMap(KontoAnsicht::id, Function.identity()));
        Map<Long, LinkStand> staende = konten.linkStaende(kontoNachId.keySet());
        Instant jetzt = uhr.instant();
        List<GastAnsicht> gaeste = new ArrayList<>();
        for (Haushalt haushalt : alle) {
            KontoAnsicht konto = kontoNachId.get(haushalt.getKontoId());
            if (konto != null) {
                gaeste.add(ansicht(haushalt, konto, staende.getOrDefault(konto.id(), LinkStand.KEIN_LINK), jetzt));
            }
        }
        long nichtEingeladen = gaeste.stream().filter(g -> passt(g, GaesteFilter.NICHT_EINGELADEN)).count();
        long linkOffen = gaeste.stream().filter(g -> passt(g, GaesteFilter.LINK_OFFEN)).count();
        long gesperrt = gaeste.stream().filter(g -> passt(g, GaesteFilter.GESPERRT)).count();

        String begriff = suche == null ? "" : suche.strip().toLowerCase(Locale.ROOT);
        Comparator<GastAnsicht> reihenfolge = vergleich(sortierung);
        List<GastAnsicht> treffer = gaeste.stream()
                .filter(g -> passt(g, filter))
                .filter(g -> begriff.isEmpty() || enthaelt(g, begriff))
                .sorted(richtung == Richtung.AB ? reihenfolge.reversed() : reihenfolge)
                .toList();
        return new GaesteListe(treffer, gaeste.size(), nichtEingeladen, linkOffen, gesperrt);
    }

    private static boolean passt(GastAnsicht gast, GaesteFilter filter) {
        return switch (filter) {
            case ALLE -> true;
            case NICHT_EINGELADEN -> Einladungsstatus.NICHT_EINGELADEN.name().equals(gast.einladung());
            case LINK_OFFEN -> Einladungsstatus.LINK_OFFEN.name().equals(gast.einladung())
                    || Einladungsstatus.LINK_ABGELAUFEN.name().equals(gast.einladung());
            case GESPERRT -> gast.gesperrt();
        };
    }

    private static boolean enthaelt(GastAnsicht gast, String begriff) {
        return klein(gast.name()).contains(begriff)
                || klein(gast.vorname()).contains(begriff)
                || klein(gast.email()).contains(begriff)
                || klein(gast.name() + " " + gast.vorname()).contains(begriff)
                || klein(gast.vorname() + " " + gast.name()).contains(begriff);
    }

    private static String klein(String text) {
        return text.toLowerCase(Locale.ROOT);
    }

    private static Comparator<GastAnsicht> vergleich(Sortierung sortierung) {
        Collator collator = Collator.getInstance(Locale.GERMAN);
        collator.setStrength(Collator.SECONDARY);
        Comparator<GastAnsicht> haushalt = Comparator.comparing(GastAnsicht::name, collator)
                .thenComparing(GastAnsicht::vorname, collator)
                .thenComparingLong(GastAnsicht::id);
        return switch (sortierung) {
            case HAUSHALT -> haushalt;
            case EMAIL -> Comparator.comparing(GastAnsicht::email).thenComparing(haushalt);
            case SPRACHE -> Comparator.comparing((GastAnsicht g) -> g.sprache().name()).thenComparing(haushalt);
            case EINLADUNG -> Comparator.comparing(GaesteVerwaltung::angezeigterStatus).thenComparing(haushalt);
        };
    }

    /** Status wie in der Liste: „Gesperrt“ ersetzt den Einladungsstatus. */
    private static String angezeigterStatus(GastAnsicht gast) {
        return gast.gesperrt() ? GESPERRT : gast.einladung();
    }

    private Haushalt haushalt(long id) {
        return haushalte.findById(id).orElseThrow(() -> new GastNichtGefundenException(id));
    }

    private static KontoDaten kontoDaten(GastDaten daten) {
        Objects.requireNonNull(daten, "daten");
        return new KontoDaten(daten.email(), daten.rollen(), daten.sprache());
    }

    private LinkStand stand(KontoAnsicht konto) {
        return konten.linkStaende(List.of(konto.id())).getOrDefault(konto.id(), LinkStand.KEIN_LINK);
    }

    private GastAnsicht ansicht(Haushalt haushalt, KontoAnsicht konto) {
        return ansicht(haushalt, konto, stand(konto), uhr.instant());
    }

    private static GastAnsicht ansicht(Haushalt haushalt, KontoAnsicht konto, LinkStand stand, Instant jetzt) {
        List<Rolle> rollen = ROLLEN_REIHENFOLGE.stream().filter(konto.rollen()::contains).toList();
        Einladungsstatus status = einladungsstatus(stand);
        int resttage = status == Einladungsstatus.LINK_OFFEN ? Resttage.bis(stand.gueltigBis(), jetzt) : 0;
        return new GastAnsicht(haushalt.getId(), haushalt.getName(), haushalt.getVorname(), konto.email(), rollen,
                konto.sprache(), status.name(), resttage, haushalt.getVersion(), konto.version(), konto.gesperrt());
    }

    /** Berechneter Status; die Spalte {@code haushalt.einladungsstatus} wird nicht mehr gelesen. */
    static Einladungsstatus einladungsstatus(LinkStand stand) {
        return switch (stand.zustand()) {
            case KEIN_LINK -> Einladungsstatus.NICHT_EINGELADEN;
            case OFFEN -> Einladungsstatus.LINK_OFFEN;
            case ABGELAUFEN -> Einladungsstatus.LINK_ABGELAUFEN;
            case PASSWORT_GESETZT -> Einladungsstatus.PASSWORT_GESETZT;
        };
    }
}
