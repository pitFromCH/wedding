package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import java.util.Set;

/**
 * Lesesicht auf ein Konto fuer andere Bereiche; {@code version} fuer optimistisches Sperren.
 *
 * @param gesperrt ob sich das Konto nicht einloggen kann
 * @param fehlversuche fehlgeschlagene Login-Versuche in Folge; erfolgreicher Login, neues Passwort
 *        und Reaktivieren setzen auf null
 */
public record KontoAnsicht(long id, String email, Set<Rolle> rollen, Sprache sprache, long version,
        boolean gesperrt, int fehlversuche) {

    @Override
    public String toString() {
        return "KontoAnsicht[id=" + id + ", email=***, rollen=" + rollen + ", sprache=" + sprache
                + ", version=" + version + ", gesperrt=" + gesperrt + ", fehlversuche=" + fehlversuche + "]";
    }
}
