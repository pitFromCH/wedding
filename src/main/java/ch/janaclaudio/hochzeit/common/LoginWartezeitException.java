package ch.janaclaudio.hochzeit.common;

import org.springframework.security.authentication.AccountStatusException;

/**
 * Login abgelehnt, weil das Konto nach zu vielen Fehlversuchen in der Wartezeit ist. Das gesperrte Konto
 * meldet Spring Securitys {@code LockedException}. Die Meldung nennt nie eine Adresse.
 */
public class LoginWartezeitException extends AccountStatusException {

    private static final long serialVersionUID = 1L;

    public LoginWartezeitException() {
        super("Wartezeit nach Fehlversuchen");
    }
}
