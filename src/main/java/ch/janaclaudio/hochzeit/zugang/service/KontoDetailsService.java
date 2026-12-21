package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Login-Daten fuer Spring Security: E-Mail normalisiert, Rollen als {@code ROLE_<NAME>}. Ein
 * Konto ohne Passwort-Hash und ein gesperrtes Konto verhalten sich wie ein unbekanntes (dieselbe
 * Meldung wie bei falschem Passwort, ohne E-Mail; die Sperre wird nicht verraten).
 */
@Service
public class KontoDetailsService implements UserDetailsService {

    static final String ROLLEN_PRAEFIX = "ROLE_";

    private final KontoRepository konten;

    KontoDetailsService(KontoRepository konten) {
        this.konten = konten;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        String normalisiert = Konto.normalisiereEmail(email);
        Konto konto = StringUtils.hasText(normalisiert)
                ? konten.findByEmail(normalisiert).orElse(null)
                : null;
        if (konto == null || !StringUtils.hasText(konto.getPasswortHash()) || konto.isGesperrt()) {
            throw new UsernameNotFoundException("Kein Konto mit Passwort");
        }
        return benutzer(konto);
    }

    /**
     * Principal eines Kontos (Name = E-Mail, Rollen als {@code ROLE_<NAME>}); auch fuer die
     * programmatische Anmeldung, damit die {@code SessionRegistry} dieselben Principals sieht.
     */
    static UserDetails benutzer(Konto konto) {
        return User.withUsername(konto.getEmail())
                .password(konto.getPasswortHash())
                .authorities(konto.getRollen().stream()
                        .map(rolle -> new SimpleGrantedAuthority(ROLLEN_PRAEFIX + rolle.name()))
                        .toList())
                .build();
    }
}
