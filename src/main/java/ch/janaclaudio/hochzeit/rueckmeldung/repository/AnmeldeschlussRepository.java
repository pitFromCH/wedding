package ch.janaclaudio.hochzeit.rueckmeldung.repository;

import org.springframework.data.jpa.repository.JpaRepository;

/** Anmeldeschluss; nur von rueckmeldung genutzt. */
public interface AnmeldeschlussRepository extends JpaRepository<Anmeldeschluss, Long> {
}
