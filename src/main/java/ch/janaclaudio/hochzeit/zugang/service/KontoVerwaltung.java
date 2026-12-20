package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import java.time.Clock;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

/**
 * Konten anlegen, aendern und lesen fuer andere Bereiche (nur IDs und DTOs, nie die Entity).
 * Neue Konten haben kein Passwort. Eine Aenderung von Rollen oder E-Mail beendet nach dem Commit
 * alle Sessions des Kontos (Principal-Name = bisherige E-Mail). Logs enthalten nie eine E-Mail.
 */
@Service
@PreAuthorize("hasRole('ADMINISTRATOR')")
public class KontoVerwaltung {

    private static final Logger LOG = LoggerFactory.getLogger(KontoVerwaltung.class);

    private final KontoRepository konten;
    private final SessionRegistry sessions;
    private final Clock uhr;

    KontoVerwaltung(KontoRepository konten, SessionRegistry sessions, Clock uhr) {
        this.konten = konten;
        this.sessions = sessions;
        this.uhr = uhr;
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
     * Aendert E-Mail, Rollen und Sprache, wenn die Version noch stimmt.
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
        if (rollenGeaendert || !bisherigeEmail.equals(konto.getEmail())) {
            nachCommit(() -> sitzungenBeenden(bisherigeEmail));
            LOG.info("Rollen oder E-Mail von Konto {} geaendert, Sessions werden beendet", id);
        }
        return ansicht(konto);
    }

    /** Konten zu den IDs; unbekannte IDs fehlen im Ergebnis. */
    @Transactional(readOnly = true)
    public List<KontoAnsicht> fuer(Collection<Long> ids) {
        return konten.findAllById(ids).stream().map(KontoVerwaltung::ansicht).toList();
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

    private static void pruefe(KontoDaten daten) {
        Objects.requireNonNull(daten, "daten");
        if (!StringUtils.hasText(daten.email()) || daten.rollen() == null || daten.rollen().isEmpty()
                || daten.sprache() == null) {
            throw new IllegalArgumentException("E-Mail, mindestens eine Rolle und Sprache sind Pflicht");
        }
    }

    private void sitzungenBeenden(String email) {
        for (Object principal : sessions.getAllPrincipals()) {
            if (email.equals(name(principal))) {
                for (SessionInformation sitzung : sessions.getAllSessions(principal, false)) {
                    sitzung.expireNow();
                }
            }
        }
    }

    private static String name(Object principal) {
        return principal instanceof UserDetails benutzer ? benutzer.getUsername() : String.valueOf(principal);
    }

    /** Fuehrt die Aktion nach erfolgreichem Commit aus, ohne Transaktion sofort. */
    private static void nachCommit(Runnable aktion) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            aktion.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                aktion.run();
            }
        });
    }

    private static KontoAnsicht ansicht(Konto konto) {
        Set<Rolle> rollen = EnumSet.noneOf(Rolle.class);
        rollen.addAll(konto.getRollen());
        return new KontoAnsicht(konto.getId(), konto.getEmail(), Collections.unmodifiableSet(rollen),
                konto.getSprache(), konto.getVersion());
    }
}
