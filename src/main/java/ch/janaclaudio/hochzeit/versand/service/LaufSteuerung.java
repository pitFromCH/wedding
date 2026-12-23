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
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Massenlauf starten und takten: entscheidet vor jeder MASSE-Mail neu, ob sie jetzt hinausdarf (Etappe,
 * Pause, Tageskontingent), beendet den Lauf nach dem letzten Auftrag und bricht ihn ab. Takten und Abbrechen
 * sperren den Lauf in der Datenbank und laufen darum nacheinander. Aller Zustand steht in der
 * Datenbank und uebersteht einen Neustart. Laeuft ohne Anmeldung (Scheduler); die Pruefung auf
 * ADMINISTRATOR macht {@link Massenversand}.
 */
@Component
class LaufSteuerung {

    private static final Logger LOG = LoggerFactory.getLogger(LaufSteuerung.class);

    private final MailLaufRepository laeufe;
    private final MailAuftragRepository auftraege;
    private final LinkErzeuger links;
    private final TransactionTemplate neueTransaktion;
    private final Clock uhr;
    private final VersandEigenschaften.Takt takt;

    LaufSteuerung(MailLaufRepository laeufe, MailAuftragRepository auftraege, LinkErzeuger links,
            PlatformTransactionManager transaktionen, Clock uhr, VersandEigenschaften eigenschaften) {
        this.laeufe = laeufe;
        this.auftraege = auftraege;
        this.links = links;
        this.neueTransaktion = new TransactionTemplate(transaktionen);
        this.neueTransaktion.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.uhr = uhr;
        this.takt = eigenschaften.versand();
    }

    /**
     * Legt den Lauf und einen offenen MASSE-Auftrag pro Empfaenger in einer Transaktion an.
     *
     * @param letzterLink {@link #letzterLink()} von vor der Auswahl der Empfaenger
     * @return ID des Laufs
     * @throws LaufAktivException wenn schon ein Lauf laeuft, auch bei gleichzeitigen Aufrufen
     */
    long starte(LaufTyp typ, List<Empfaenger> empfaenger, long letzterLink) {
        Instant jetzt = uhr.instant();
        Long id = neueTransaktion.execute(status -> {
            if (laeufe.existsByAktivTrue()) {
                throw new LaufAktivException();
            }
            long laufId = neuerLauf(new MailLauf(typ, empfaenger.size(), takt.etappe(), jetzt,
                    letzterLink));
            auftraege.saveAll(empfaenger.stream()
                    .map(e -> auftrag(typ, e, laufId, jetzt))
                    .toList());
            return laufId;
        });
        LOG.info("Lauf {} gestartet ({}, {} Auftraege, Etappen zu {})", id, typ, empfaenger.size(), takt.etappe());
        return id;
    }

    /** Ohne {@code default}: ein neuer {@link LaufTyp} muss hier seine Mail nennen. */
    private static MailAuftrag auftrag(LaufTyp typ, Empfaenger e, long laufId, Instant jetzt) {
        return switch (typ) {
            case EINLADUNG -> MailAuftrag.magicLink(e.kontoId(), e.vorname(), Prioritaet.MASSE, laufId, jetzt);
            case NEUE_LINKS -> MailAuftrag.neuerLink(e.kontoId(), e.vorname(), laufId, jetzt);
        };
    }

    /** Stand der Links jetzt, siehe {@link LinkErzeuger#letzterLink()}. */
    long letzterLink() {
        return links.letzterLink();
    }

    /** Stand der Links beim Start eines Laufs „Neue Links“; laeuft in der Transaktion des Versands. */
    long letzterLinkBeimStart(long laufId) {
        return laeufe.findById(laufId).map(MailLauf::getLetzterLink)
                .orElseThrow(() -> new IllegalStateException("Lauf ohne Stand der Links"));
    }

    private long neuerLauf(MailLauf lauf) {
        try {
            return laeufe.saveAndFlush(lauf).getId();
        } catch (DataIntegrityViolationException | PessimisticLockingFailureException e) {
            // Erwartet: uk_mail_lauf_aktiv, ein gleichzeitiger Start war schneller. MariaDB meldet das bei mehreren
            // Wartenden manchmal als Deadlock. Nur der Typ, keine Werte.
            LOG.warn("Lauf nicht angelegt: {}", e.getMostSpecificCause().getClass().getName());
            throw new LaufAktivException();
        }
    }

    /**
     * Naechster MASSE-Auftrag, der jetzt hinausdarf; leer ohne Lauf, in der Pause und bei erreichtem
     * Tageskontingent. Beginnt nach einer vollen Etappe die Pause und beendet einen fertigen Lauf.
     */
    Optional<Long> naechsterAuftrag() {
        // Zwei Transaktionen: die Sperre muss die erste Abfrage sein (siehe MailLaufRepository.findeMitSperre).
        Optional<Long> aktiv = aktiverLauf();
        if (aktiv.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(neueTransaktion.execute(status ->
                laeufe.findeMitSperre(aktiv.get()).filter(MailLauf::laeuft).map(this::naechsterAuftrag).orElse(null)));
    }

    private Optional<Long> aktiverLauf() {
        return Optional.ofNullable(neueTransaktion.execute(status -> laeufe.aktiveId().orElse(null)));
    }

    private Long naechsterAuftrag(MailLauf lauf) {
        Instant jetzt = uhr.instant();
        List<Long> offen = auftraege.offeneIdsImLauf(lauf.getId(), Limit.of(1));
        if (offen.isEmpty()) {
            beendeWennNichtsMehrAussteht(lauf, jetzt);
            return null;
        }
        int etappe = (int) (auftraege.verarbeitetImLauf(lauf.getId()) / lauf.getEtappengroesse()) + 1;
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

    /** Nur Mails aus der Reihe des Laufs zaehlen; ein erneutes Senden haelt das Ende nicht auf. */
    private void beendeWennNichtsMehrAussteht(MailLauf lauf, Instant jetzt) {
        if (!auftraege.existsByLaufIdAndPrioritaetAndStatusIn(lauf.getId(), Prioritaet.MASSE,
                List.of(AuftragStatus.OFFEN, AuftragStatus.IN_VERSAND))) {
            lauf.beenden(jetzt);
            LOG.info("Lauf {} beendet", lauf.getId());
        }
    }

    /**
     * Bricht den Lauf sofort ab: Offene MASSE-Auftraege gehen nicht mehr hinaus. Eine schon begonnene Mail wird
     * fertig gesendet; erst danach endet der Lauf (im naechsten Takt), damit seine Zahlen stimmen.
     */
    AbbruchErgebnis brichAb(long laufId) {
        AbbruchErgebnis ergebnis = neueTransaktion.execute(status -> {
            Optional<MailLauf> lauf = laeufe.findeMitSperre(laufId);
            if (lauf.isEmpty() || !lauf.get().laeuft()) {
                return nichtsAbgebrochen(laufId);
            }
            List<MailAuftrag> offen = auftraege.sperreOffene(laufId);
            if (offen.isEmpty()) {
                return nichtsAbgebrochen(laufId);
            }
            offen.forEach(MailAuftrag::abbrechen);
            LOG.info("Lauf {} abgebrochen, {} Auftraege nicht gesendet", laufId, offen.size());
            beendeWennNichtsMehrAussteht(lauf.get(), uhr.instant());
            return AbbruchErgebnis.ABGEBROCHEN;
        });
        return ergebnis;
    }

    /** Warum der Lauf keine offenen Auftraege hat: neuerer Lauf, schon abgebrochen oder fertig. */
    AbbruchErgebnis nichtsAbgebrochen(long laufId) {
        if (laeufe.aktiveId().filter(id -> id != laufId).isPresent()) {
            return AbbruchErgebnis.ANDERER_LAUF;
        }
        return auftraege.existsByLaufIdAndStatus(laufId, AuftragStatus.ABGEBROCHEN)
                ? AbbruchErgebnis.SCHON_ABGEBROCHEN : AbbruchErgebnis.SCHON_FERTIG;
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
