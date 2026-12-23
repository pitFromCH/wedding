package ch.janaclaudio.hochzeit.versand.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Massenlaeufe; nur von versand genutzt. */
public interface MailLaufRepository extends JpaRepository<MailLauf, Long> {

    /** Der laufende Massenlauf (hoechstens einer). */
    Optional<MailLauf> findByAktivTrue();

    boolean existsByAktivTrue();

    /** Der neueste Lauf: der laufende, sonst der letzte. */
    Optional<MailLauf> findFirstByOrderByIdDesc();
}
