package ch.janaclaudio.hochzeit.versand.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Mail-Auftraege; nur von versand genutzt. */
public interface MailAuftragRepository extends JpaRepository<MailAuftrag, Long> {

    /**
     * Setzt den Auftrag auf {@code IN_VERSAND}, aber nur, wenn er noch {@code OFFEN} ist.
     *
     * @return 1, wenn dieser Aufruf den Auftrag bekommen hat, sonst 0
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MailAuftrag a SET a.status = ch.janaclaudio.hochzeit.versand.repository.AuftragStatus.IN_VERSAND,"
            + " a.version = a.version + 1"
            + " WHERE a.id = :id AND a.status = ch.janaclaudio.hochzeit.versand.repository.AuftragStatus.OFFEN")
    int beanspruche(@Param("id") long id);

    /** Setzt alle Auftraege im Status {@code alt} auf {@code neu} mit Grund; Testmails verlieren Adresse und Anrede. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MailAuftrag a SET a.status = :neu, a.fehler = :grund, a.version = a.version + 1,"
            + " a.empfaenger = CASE WHEN a.typ = ch.janaclaudio.hochzeit.versand.repository.MailTyp.TESTMAIL"
            + " THEN NULL ELSE a.empfaenger END,"
            + " a.anrede = CASE WHEN a.typ = ch.janaclaudio.hochzeit.versand.repository.MailTyp.TESTMAIL"
            + " THEN NULL ELSE a.anrede END"
            + " WHERE a.status = :alt")
    int setzeAlle(@Param("alt") AuftragStatus alt, @Param("neu") AuftragStatus neu, @Param("grund") String grund);

    /** IDs offener EINZEL-Auftraege nach Erstellungszeit und ID. */
    @Query("SELECT a.id FROM MailAuftrag a"
            + " WHERE a.status = ch.janaclaudio.hochzeit.versand.repository.AuftragStatus.OFFEN"
            + " AND a.prioritaet = ch.janaclaudio.hochzeit.versand.repository.Prioritaet.EINZEL"
            + " ORDER BY a.erstelltAm, a.id")
    List<Long> offeneEinzelIds(Limit limit);

    /** IDs offener Auftraege des Laufs in der Reihenfolge, in der sie angelegt wurden. */
    @Query("SELECT a.id FROM MailAuftrag a WHERE a.laufId = :laufId"
            + " AND a.status = ch.janaclaudio.hochzeit.versand.repository.AuftragStatus.OFFEN ORDER BY a.id")
    List<Long> offeneIdsImLauf(@Param("laufId") long laufId, Limit limit);

    long countByLaufIdAndStatusIn(long laufId, Collection<AuftragStatus> status);

    /** Anzahl Mails im Status, die seit dem Zeitpunkt (inklusive) hinausgingen, egal welcher Art. */
    long countByStatusAndGesendetAmGreaterThanEqual(AuftragStatus status, Instant seit);

    /**
     * Ob das Konto schon einen Auftrag dieses Typs hat, der noch offen oder in Versand ist (egal wie alt) oder
     * dessen Mail nach {@code seit} hinausging. Fehlgeschlagene zaehlen nicht.
     */
    @Query("SELECT COUNT(a) > 0 FROM MailAuftrag a WHERE a.kontoId = :kontoId AND a.typ = :typ"
            + " AND (a.status IN (ch.janaclaudio.hochzeit.versand.repository.AuftragStatus.OFFEN,"
            + " ch.janaclaudio.hochzeit.versand.repository.AuftragStatus.IN_VERSAND)"
            + " OR a.status = ch.janaclaudio.hochzeit.versand.repository.AuftragStatus.GESENDET"
            + " AND a.gesendetAm > :seit)")
    boolean offenOderGesendetSeit(@Param("kontoId") long kontoId, @Param("typ") MailTyp typ,
            @Param("seit") Instant seit);
}
