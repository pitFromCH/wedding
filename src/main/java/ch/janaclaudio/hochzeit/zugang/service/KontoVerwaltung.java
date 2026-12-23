package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import ch.janaclaudio.hochzeit.zugang.repository.MagicLink;
import ch.janaclaudio.hochzeit.zugang.repository.MagicLinkRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Konten anlegen, aendern, sperren, reaktivieren, loeschen und lesen fuer andere Bereiche (nur
 * IDs und DTOs, nie die Entity). Neue Konten haben kein Passwort. Eine Aenderung von Rollen oder
 * E-Mail, das Sperren und das Loeschen beenden nach dem Commit alle Sessions des Kontos
 * (Principal-Name = bisherige E-Mail). Das Admin-Konto aus der Konfiguration kann weder gesperrt
 * noch geloescht werden. Logs enthalten nie eine E-Mail.
 */
@Service
@PreAuthorize("hasRole('ADMINISTRATOR')")
public class KontoVerwaltung {

    private static final Logger LOG = LoggerFactory.getLogger(KontoVerwaltung.class);

    private final KontoRepository konten;
    private final MagicLinkRepository links;
    private final Sitzungen sitzungen;
    private final Clock uhr;
    private final AdminKontoAnlage.Eigenschaften admin;

    KontoVerwaltung(KontoRepository konten, MagicLinkRepository links, Sitzungen sitzungen, Clock uhr,
            AdminKontoAnlage.Eigenschaften admin) {
        this.konten = konten;
        this.links = links;
        this.sitzungen = sitzungen;
        this.uhr = uhr;
        this.admin = admin;
    }

    /**
     * Legt ein Konto ohne Passwort an.
     *
     * @throws IllegalArgumentException wenn die E-Mail schon vergeben ist oder Pflichtwerte fehlen
     */
    @Transactional
    public long anlegen(KontoDaten daten) {
        pruefe(daten);
        if (emailVergeben(daten.email(), null)) {
            throw new IllegalArgumentException("E-Mail bereits vergeben");
        }
        Konto konto = konten.save(new Konto(daten.email(), null, daten.rollen(), daten.sprache(), uhr.instant()));
        LOG.info("Konto {} angelegt", konto.getId());
        return konto.getId();
    }

    /**
     * Aendert E-Mail, Rollen und Sprache, wenn die Version noch stimmt. Eine neue E-Mail macht alle
     * offenen Links des Kontos ungueltig.
     *
     * @throws OptimisticLockingFailureException bei veralteter Version
     * @throws IllegalArgumentException bei unbekannter ID, vergebener E-Mail oder fehlenden Werten
     */
    @Transactional
    public KontoAnsicht aendern(long id, long erwarteteVersion, KontoDaten daten) {
        pruefe(daten);
        Konto konto = konten.findById(id).orElseThrow(() -> new IllegalArgumentException("Konto unbekannt"));
        if (konto.getVersion() != erwarteteVersion) {
            throw new OptimisticLockingFailureException("Konto " + id + " wurde inzwischen geaendert");
        }
        if (emailVergeben(daten.email(), id)) {
            throw new IllegalArgumentException("E-Mail bereits vergeben");
        }
        String bisherigeEmail = konto.getEmail();
        boolean rollenGeaendert = !konto.getRollen().equals(EnumSet.copyOf(daten.rollen()));
        konto.aendereEmail(daten.email());
        konto.aendereRollen(daten.rollen());
        konto.aendereSprache(daten.sprache());
        konten.flush();
        // Auch bei neuer E-Mail: Sessions tragen die bisherige E-Mail als Principal-Namen und waeren
        // sonst bei einer spaeteren Rollenaenderung nicht mehr auffindbar.
        boolean emailGeaendert = !bisherigeEmail.equals(konto.getEmail());
        if (emailGeaendert) {
            // Offene Links gingen an die bisherige (evtl. falsche) Adresse.
            links.machUngueltig(id);
        }
        if (rollenGeaendert || emailGeaendert) {
            sitzungen.beendenNachCommit(bisherigeEmail);
            LOG.info("Rollen oder E-Mail von Konto {} geaendert, Sessions werden beendet", id);
        }
        return ansicht(konto);
    }

    /**
     * Sperrt das Konto (idempotent, ohne Versionspruefung) und beendet nach dem Commit seine Sessions.
     *
     * @throws IllegalArgumentException bei unbekannter ID oder beim Admin-Konto aus der Konfiguration
     */
    @Transactional
    public KontoAnsicht sperren(long id) {
        // Mit Datenbank-Sperre: gleichzeitig gezaehlte Login-Fehlversuche lassen das Sperren nicht scheitern.
        Konto konto = kontoAusserAdmin(konten.findeMitSperre(id));
        konto.sperren();
        konten.flush();
        String email = konto.getEmail();
        sitzungen.beendenNachCommit(email);
        LOG.info("Konto {} gesperrt, Sessions werden beendet", id);
        return ansicht(konto);
    }

    /**
     * Hebt die Sperre auf und setzt Fehlversuchszaehler und Wartezeit auf null (idempotent).
     *
     * @throws IllegalArgumentException bei unbekannter ID
     */
    @Transactional
    public KontoAnsicht reaktivieren(long id) {
        Konto konto = konten.findeMitSperre(id).orElseThrow(() -> new IllegalArgumentException("Konto unbekannt"));
        konto.reaktivieren();
        konten.flush();
        LOG.info("Konto {} reaktiviert", id);
        return ansicht(konto);
    }

    /**
     * Loescht das Konto samt Rollen und Links und beendet nach dem Commit seine Sessions. Verweise anderer
     * Bereiche (z. B. der Haushalt) muessen vorher entfernt sein.
     *
     * @throws IllegalArgumentException bei unbekannter ID oder beim Admin-Konto aus der Konfiguration
     */
    @Transactional
    public void loeschen(long id) {
        Konto konto = kontoAusserAdmin(konten.findeMitSperre(id));
        String email = konto.getEmail();
        links.loescheFuer(id);
        konten.delete(konto);
        konten.flush();
        sitzungen.beendenNachCommit(email);
        LOG.info("Konto {} geloescht, Sessions werden beendet", id);
    }

    /** Konten zu den IDs; unbekannte IDs fehlen im Ergebnis. */
    @Transactional(readOnly = true)
    public List<KontoAnsicht> fuer(Collection<Long> ids) {
        return konten.findAllById(ids).stream().map(KontoVerwaltung::ansicht).toList();
    }

    /**
     * Einladungsstand je Konto: Passwort gesetzt, sonst Zustand des neuesten Links (offen solange
     * verwendbar, sonst abgelaufen), sonst kein Link. Unbekannte IDs fehlen im Ergebnis.
     */
    @Transactional(readOnly = true)
    public Map<Long, LinkStand> linkStaende(Collection<Long> ids) {
        Instant jetzt = uhr.instant();
        Map<Long, MagicLink> neuester = new HashMap<>();
        if (!ids.isEmpty()) {
            for (MagicLink link : links.neuesteZuerst(ids)) {
                neuester.putIfAbsent(link.getKontoId(), link);
            }
        }
        Map<Long, LinkStand> staende = new HashMap<>();
        for (Konto konto : konten.findAllById(ids)) {
            MagicLink link = neuester.get(konto.getId());
            LinkStand stand;
            if (konto.getPasswortHash() != null) {
                stand = new LinkStand(LinkStand.Zustand.PASSWORT_GESETZT, null);
            } else if (link == null) {
                stand = LinkStand.KEIN_LINK;
            } else if (link.verwendbar(jetzt)) {
                stand = new LinkStand(LinkStand.Zustand.OFFEN, link.getGueltigBis());
            } else {
                stand = new LinkStand(LinkStand.Zustand.ABGELAUFEN, link.getGueltigBis());
            }
            staende.put(konto.getId(), stand);
        }
        return staende;
    }

    /**
     * @param ausserId dieses Konto zaehlt nicht (beim Aendern), {@code null} fuer keins
     * @return ob ein anderes Konto die E-Mail (ohne Gross-/Kleinschreibung) schon hat
     */
    @Transactional(readOnly = true)
    public boolean emailVergeben(String email, Long ausserId) {
        String normalisiert = Konto.normalisiereEmail(email);
        if (!StringUtils.hasText(normalisiert)) {
            return false;
        }
        return konten.findByEmail(normalisiert)
                .filter(konto -> !Objects.equals(konto.getId(), ausserId))
                .isPresent();
    }

    private Konto kontoAusserAdmin(Optional<Konto> gefunden) {
        Konto konto = gefunden.orElseThrow(() -> new IllegalArgumentException("Konto unbekannt"));
        if (admin.istAdminKonto(konto.getEmail())) {
            throw new IllegalArgumentException("Das Admin-Konto aus der Konfiguration ist geschuetzt");
        }
        return konto;
    }

    private static void pruefe(KontoDaten daten) {
        Objects.requireNonNull(daten, "daten");
        if (!StringUtils.hasText(daten.email()) || daten.rollen() == null || daten.rollen().isEmpty()
                || daten.sprache() == null) {
            throw new IllegalArgumentException("E-Mail, mindestens eine Rolle und Sprache sind Pflicht");
        }
    }

    private static KontoAnsicht ansicht(Konto konto) {
        Set<Rolle> rollen = EnumSet.noneOf(Rolle.class);
        rollen.addAll(konto.getRollen());
        return new KontoAnsicht(konto.getId(), konto.getEmail(), Collections.unmodifiableSet(rollen),
                konto.getSprache(), konto.getVersion(), konto.isGesperrt(), konto.getFehlversuche());
    }
}
