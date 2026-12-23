package ch.janaclaudio.hochzeit.zugang.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Konten; nur von zugang genutzt. Suche immer mit normalisierter E-Mail. */
public interface KontoRepository extends JpaRepository<Konto, Long> {

    Optional<Konto> findByEmail(String email);

    /**
     * Wie {@link #findByEmail}, sperrt die Zeile aber bis zum Ende der Transaktion ({@code FOR UPDATE}). Das
     * Konto darf in dieser Transaktion noch nicht geladen sein, sonst liefert Hibernate den alten Stand.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select k from Konto k where k.email = :email")
    Optional<Konto> findeMitSperre(@Param("email") String email);

    /** Wie {@link #findeMitSperre(String)}, ueber die ID. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select k from Konto k where k.id = :id")
    Optional<Konto> findeMitSperre(@Param("id") long id);
}
