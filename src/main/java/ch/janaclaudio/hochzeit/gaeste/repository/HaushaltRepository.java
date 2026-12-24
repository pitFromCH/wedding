package ch.janaclaudio.hochzeit.gaeste.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Haushalte; nur von gaeste genutzt. */
public interface HaushaltRepository extends JpaRepository<Haushalt, Long> {

    Optional<Haushalt> findByKontoId(long kontoId);

    List<Haushalt> findByKontoIdIn(Collection<Long> kontoIds);
}
