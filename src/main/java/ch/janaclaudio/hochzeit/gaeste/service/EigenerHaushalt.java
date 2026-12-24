package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.KontoBenutzer;
import ch.janaclaudio.hochzeit.gaeste.repository.Haushalt;
import ch.janaclaudio.hochzeit.gaeste.repository.HaushaltRepository;
import java.util.Optional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Haushalt des angemeldeten Kontos. Die Konto-ID kommt immer aus dem {@code SecurityContext}, nie vom Aufrufer:
 * Ein Konto liest so nur den eigenen Haushalt.
 */
@Service
public class EigenerHaushalt {

    private final HaushaltRepository haushalte;

    EigenerHaushalt(HaushaltRepository haushalte) {
        this.haushalte = haushalte;
    }

    /** Erfasster Vorname, bei jedem Aufruf frisch gelesen; leer ohne Haushalt (Admin). */
    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public Optional<String> vorname() {
        return SecurityContextHolder.getContext().getAuthentication().getPrincipal() instanceof KontoBenutzer konto
                ? haushalte.findByKontoId(konto.kontoId()).map(Haushalt::getVorname)
                : Optional.empty();
    }
}
