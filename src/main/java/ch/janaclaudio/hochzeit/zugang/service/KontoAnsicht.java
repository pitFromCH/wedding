package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import java.util.Set;

/** Lesesicht auf ein Konto fuer andere Bereiche; {@code version} fuer optimistisches Sperren. */
public record KontoAnsicht(long id, String email, Set<Rolle> rollen, Sprache sprache, long version) {

    @Override
    public String toString() {
        return "KontoAnsicht[id=" + id + ", email=***, rollen=" + rollen + ", sprache=" + sprache
                + ", version=" + version + "]";
    }
}
