package ch.janaclaudio.hochzeit.versand.service;

import ch.janaclaudio.hochzeit.common.HochzeitsZiel;
import ch.janaclaudio.hochzeit.versand.repository.AuftragStatus;
import ch.janaclaudio.hochzeit.versand.repository.LaufTyp;
import ch.janaclaudio.hochzeit.versand.repository.MailAuftrag;
import ch.janaclaudio.hochzeit.versand.repository.MailAuftragRepository;
import ch.janaclaudio.hochzeit.versand.repository.MailLauf;
import ch.janaclaudio.hochzeit.versand.repository.MailLaufRepository;
import ch.janaclaudio.hochzeit.versand.repository.Prioritaet;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Massenlauf starten und takten: entscheidet vor jeder MASSE-Mail neu, ob sie jetzt hinausdarf (Etappe,
 * Pause, Tageskontingent), und beendet den Lauf nach dem letzten Auftrag. Aller Zustand steht in der
 * Datenbank und uebersteht einen Neustart. Laeuft ohne Anmeldung (Scheduler); die Pruefung auf
 * ADMINISTRATOR macht {@link Massenversand}.
 */
@Component
class LaufSteuerung {

    private static final Logger LOG = LoggerFactory.getLogger(LaufSteuerung.class);

    static final List<AuftragStatus> VERARBEITET = List.of(AuftragStatus.GESENDET, AuftragStatus.FEHLGESCHLAGEN);

    private final MailLaufRepository laeufe;
    private final MailAuftragRepository auftraege;
    private final TransactionTemplate neueTransaktion;
    private final Clock uhr;
    private final VersandEigenschaften.Takt takt;

    LaufSteuerung(MailLaufRepository laeufe, MailAuftragRepository auftraege,
            PlatformTransactionManager transaktionen, Clock uhr, VersandEigenschaften eigenschaften) {
        this.laeufe = laeufe;
        this.auftraege = auftraege;
        this.neueTransaktion = new TransactionTemplate(transaktionen);
        this.neueTransaktion.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.uhr = uhr;
        this.takt = eigenschaften.versand();
    }

    /**
     * Legt den Lauf und einen offenen MASSE-Auftrag pro Empfaenger in einer Transaktion an.
     *
     * @return ID des Laufs
     * @throws LaufAktivException wenn schon ein Lauf laeuft, auch bei gleichzeitigen Aufrufen
     */
    long starte(LaufTyp typ, List<Empfaenger> empfaenger) {
        Instant jetzt = uhr.instant();
        Long id = neueTransaktion.execute(status -> {
            if (laeufe.existsByAktivTrue()) {
                throw new LaufAktivException();
            }
            long laufId = neuerLauf(new MailLauf(typ, empfaenger.size(), takt.etappe(), jetzt));
            auftraege.saveAll(empfaenger.stream()
                    .map(e -> MailAuftrag.magicLink(e.kontoId(), e.vorname(), Prioritaet.MASSE, laufId, jetzt))
                    .toList());
            return laufId;
        });
        LOG.info("Lauf {} gestartet ({}, {} Auftraege, Etappen zu {})", id, typ, empfaenger.size(), takt.etappe());
        return id;
    }

    private long neuerLauf(MailLauf lauf) {
        try {
            return laeufe.saveAndFlush(lauf).getId();
        } catch (DataIntegrityViolationException e) {
            // Erwartet: uk_mail_lauf_aktiv, ein gleichzeitiger Start war schneller. Nur der Typ, keine Werte.
            LOG.warn("Lauf nicht angelegt: {}", e.getMostSpecificCause().getClass().getName());
            throw new LaufAktivException();
        }
    }

    /**
     * Naechster MASSE-Auftrag, der jetzt hinausdarf; leer ohne Lauf, in der Pause und bei erreichtem
     * Tageskontingent. Beginnt nach einer vollen Etappe die Pause und beendet einen fertigen Lauf.
     */
    Optional<Long> naechsterAuftrag() {
        return Optional.ofNullable(neueTransaktion.execute(status ->
                laeufe.findByAktivTrue().map(this::naechsterAuftrag).orElse(null)));
    }

    private Long naechsterAuftrag(MailLauf lauf) {
        Instant jetzt = uhr.instant();
        List<Long> offen = auftraege.offeneIdsImLauf(lauf.getId(), Limit.of(1));
        if (offen.isEmpty()) {
            if (auftraege.countByLaufIdAndStatusIn(lauf.getId(), List.of(AuftragStatus.IN_VERSAND)) == 0) {
                lauf.beenden(jetzt);
                LOG.info("Lauf {} beendet", lauf.getId());
            }
            return null;
        }
        int etappe = (int) (auftraege.countByLaufIdAndStatusIn(lauf.getId(), VERARBEITET)
                / lauf.getEtappengroesse()) + 1;
        boolean neueEtappe = etappe > lauf.getEtappe();
        if (neueEtappe) {
            if (lauf.getNaechsteEtappeAb() == null) {
                lauf.pausiereBis(jetzt.plus(takt.pause()));
                LOG.info("Lauf {}: Etappe {} fertig, Pause {}", lauf.getId(), lauf.getEtappe(), takt.pause());
            }
            if (jetzt.isBefore(lauf.getNaechsteEtappeAb())) {
                return null;
            }
        }
        if (kontingentErreicht()) {
            return null;
        }
        if (neueEtappe) {
            lauf.starteEtappe(etappe);
        }
        return offen.getFirst();
    }

    /** Ob heute schon so viele Mails (auch einzelne und Testmails) hinausgingen wie erlaubt. */
    boolean kontingentErreicht() {
        return heuteGesendet() >= takt.tageskontingent();
    }

    /** Alle seit 00:00 Europe/Zurich gesendeten Mails. */
    long heuteGesendet() {
        Instant tagesbeginn = LocalDate.ofInstant(uhr.instant(), HochzeitsZiel.ZONE)
                .atStartOfDay(HochzeitsZiel.ZONE).toInstant();
        return auftraege.countByStatusAndGesendetAmGreaterThanEqual(AuftragStatus.GESENDET, tagesbeginn);
    }
}
