package ch.janaclaudio.hochzeit.versand.repository;

import java.time.Instant;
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

    /** Setzt alle Auftraege im Status {@code alt} auf {@code neu} mit Grund. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MailAuftrag a SET a.status = :neu, a.fehler = :grund, a.version = a.version + 1"
            + " WHERE a.status = :alt")
    int setzeAlle(@Param("alt") AuftragStatus alt, @Param("neu") AuftragStatus neu, @Param("grund") String grund);

    /** IDs offener Auftraege: EINZEL vor MASSE, dann nach Erstellungszeit und ID. */
    @Query("SELECT a.id FROM MailAuftrag a"
            + " WHERE a.status = ch.janaclaudio.hochzeit.versand.repository.AuftragStatus.OFFEN"
            + " ORDER BY CASE WHEN a.prioritaet = ch.janaclaudio.hochzeit.versand.repository.Prioritaet.EINZEL"
            + " THEN 0 ELSE 1 END, a.erstelltAm, a.id")
    List<Long> offeneIds(Limit limit);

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
