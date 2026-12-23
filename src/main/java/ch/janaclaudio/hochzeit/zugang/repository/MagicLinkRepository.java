package ch.janaclaudio.hochzeit.zugang.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Magic Links; nur von zugang genutzt. */
public interface MagicLinkRepository extends JpaRepository<MagicLink, Long> {

    Optional<MagicLink> findByTokenHash(String tokenHash);

    /** Ob das Konto schon einmal einen Link bekommen hat, auch einen abgelaufenen oder ersetzten. */
    boolean existsByKontoId(long kontoId);

    /** Ob das Konto einen Link mit hoeherer ID hat, also einen spaeter erzeugten. */
    boolean existsByKontoIdAndIdGreaterThan(long kontoId, long id);

    /** ID des neuesten Links aller Konten, leer ohne Links. */
    @Query("SELECT MAX(m.id) FROM MagicLink m")
    Optional<Long> letzteId();

    /** Alle Links der Konten, neueste zuerst. */
    @Query("SELECT m FROM MagicLink m WHERE m.kontoId IN :kontoIds ORDER BY m.erstelltAm DESC, m.id DESC")
    List<MagicLink> neuesteZuerst(@Param("kontoIds") Collection<Long> kontoIds);

    /**
     * Macht alle noch gueltigen Links des Kontos ungueltig. Ohne {@code clearAutomatically}: die
     * Transaktion des Versands haelt ihren Auftrag weiter verwaltet.
     */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE MagicLink m SET m.ungueltig = true, m.version = m.version + 1"
            + " WHERE m.kontoId = :kontoId AND m.ungueltig = false")
    int machUngueltig(@Param("kontoId") long kontoId);

    /**
     * Loest den Link nur ein, wenn er noch verwendbar ist (nicht eingeloest, nicht ungueltig, nicht
     * abgelaufen). Zwei gleichzeitige Einloesungen: die zweite wartet auf die Zeilensperre und
     * aendert danach nichts mehr.
     *
     * @return 1 wenn eingeloest, sonst 0 (gilt als ungueltig)
     */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE MagicLink m SET m.eingeloestAm = :jetzt, m.version = m.version + 1"
            + " WHERE m.id = :id AND m.eingeloestAm IS NULL AND m.ungueltig = false AND m.gueltigBis > :jetzt")
    int loeseEin(@Param("id") long id, @Param("jetzt") Instant jetzt);

    /** Macht alle noch gueltigen Links des Kontos ausser {@code ausserId} ungueltig. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE MagicLink m SET m.ungueltig = true, m.version = m.version + 1"
            + " WHERE m.kontoId = :kontoId AND m.id <> :ausserId AND m.ungueltig = false")
    int machUngueltigAusser(@Param("kontoId") long kontoId, @Param("ausserId") long ausserId);

    /** Loescht alle Links des Kontos (vor dem Loeschen des Kontos). */
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM MagicLink m WHERE m.kontoId = :kontoId")
    int loescheFuer(@Param("kontoId") long kontoId);
}
