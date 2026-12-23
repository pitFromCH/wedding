package ch.janaclaudio.hochzeit.common;

import java.util.Collection;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

/**
 * Angemeldetes Konto (Name = E-Mail) mit seiner Profilsprache, damit die Anmeldung die Oberflaeche in
 * dieser Sprache zeigen kann. Gleichheit wie bei {@link User} nur ueber den Namen.
 */
public class KontoBenutzer extends User {

    private static final long serialVersionUID = 1L;

    private final Sprache sprache;

    public KontoBenutzer(String email, String passwortHash, Collection<? extends GrantedAuthority> rollen,
            Sprache sprache) {
        super(email, passwortHash, rollen);
        this.sprache = sprache;
    }

    public Sprache sprache() {
        return sprache;
    }
}
