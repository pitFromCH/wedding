package ch.janaclaudio.hochzeit.gaeste.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Haushalte; nur von gaeste genutzt. */
public interface HaushaltRepository extends JpaRepository<Haushalt, Long> {

    List<Haushalt> findByKontoIdIn(Collection<Long> kontoIds);
}
