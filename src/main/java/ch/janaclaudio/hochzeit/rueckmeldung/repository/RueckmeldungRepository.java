package ch.janaclaudio.hochzeit.rueckmeldung.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Rueckmeldungen; nur von rueckmeldung genutzt. */
public interface RueckmeldungRepository extends JpaRepository<Rueckmeldung, Long> {

    Optional<Rueckmeldung> findByKontoId(long kontoId);
}
