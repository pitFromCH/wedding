package ch.janaclaudio.hochzeit.versand.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Massenlaeufe; nur von versand genutzt. */
public interface MailLaufRepository extends JpaRepository<MailLauf, Long> {

    /** ID des laufenden Massenlaufs (hoechstens einer). */
    @Query("SELECT l.id FROM MailLauf l WHERE l.aktiv = TRUE")
    Optional<Long> aktiveId();

    /**
     * Sperrt den Lauf bis zum Ende der Transaktion ({@code FOR UPDATE}): Scheduler und Abbrechen aendern ihn nie
     * gleichzeitig. Muss die erste Abfrage der Transaktion sein, sonst sieht MariaDB (REPEATABLE READ) danach
     * noch den alten Stand der Auftraege.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM MailLauf l WHERE l.id = :id")
    Optional<MailLauf> findeMitSperre(@Param("id") long id);

    boolean existsByAktivTrue();

    /** Der neueste Lauf: der laufende, sonst der letzte. */
    Optional<MailLauf> findFirstByOrderByIdDesc();
}
