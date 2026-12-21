package ch.janaclaudio.hochzeit.zugang.repository;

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

    /** Loescht alle Links des Kontos (vor dem Loeschen des Kontos). */
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM MagicLink m WHERE m.kontoId = :kontoId")
    int loescheFuer(@Param("kontoId") long kontoId);
}
