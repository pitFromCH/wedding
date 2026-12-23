package ch.janaclaudio.hochzeit.common;

import java.util.Arrays;
import java.util.List;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * Zentrale Pruefung, welche {@link Bereich}e das angemeldete Konto sehen darf. Einzige Stelle, die
 * Rollen auf Bereiche abbildet; Controller, Template-Modell und
 * {@code @PreAuthorize("@berechtigung.darf(#bereich)")} in den Services nutzen sie. ADMINISTRATOR
 * kommt ueber die {@link RoleHierarchy} hinein, nicht ueber eine Sonderregel.
 */
@Service("berechtigung")
public class Berechtigung {

    private static final String ROLLEN_PRAEFIX = "ROLE_";

    private final RoleHierarchy rollenHierarchie;

    Berechtigung(RoleHierarchy rollenHierarchie) {
        this.rollenHierarchie = rollenHierarchie;
    }

    /** {@code true}, wenn das angemeldete Konto den Bereich sehen darf; ohne Anmeldung nie. */
    public boolean darf(Bereich bereich) {
        Authentication anmeldung = SecurityContextHolder.getContext().getAuthentication();
        if (bereich == null || anmeldung == null || !anmeldung.isAuthenticated()) {
            return false;
        }
        String noetig = ROLLEN_PRAEFIX + bereich.rolle().name();
        return rollenHierarchie.getReachableGrantedAuthorities(anmeldung.getAuthorities()).stream()
                .anyMatch(a -> noetig.equals(a.getAuthority()));
    }

    /** Bereiche, die das angemeldete Konto sehen darf, in der Reihenfolge von {@link Bereich}. */
    public List<Bereich> sichtbareBereiche() {
        return Arrays.stream(Bereich.values()).filter(this::darf).toList();
    }
}
