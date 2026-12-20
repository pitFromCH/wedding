package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import java.util.Set;

/**
 * Eingabe zum Anlegen oder Aendern eines Kontos. Die E-Mail wird beim Speichern normalisiert;
 * mindestens eine Rolle.
 */
public record KontoDaten(String email, Set<Rolle> rollen, Sprache sprache) {

    @Override
    public String toString() {
        return "KontoDaten[email=***, rollen=" + rollen + ", sprache=" + sprache + "]";
    }
}
