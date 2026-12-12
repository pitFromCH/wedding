package ch.janaclaudio.hochzeit.zugang.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Konten; nur von zugang genutzt. Suche immer mit normalisierter E-Mail. */
public interface KontoRepository extends JpaRepository<Konto, Long> {

    Optional<Konto> findByEmail(String email);
}
