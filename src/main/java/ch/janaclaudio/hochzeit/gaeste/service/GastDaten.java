package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import java.util.Set;

/** Eingabe zum Erfassen oder Aendern eines Gasts (Haushalt und Konto). */
public record GastDaten(String name, String vorname, String email, Set<Rolle> rollen, Sprache sprache) {

    @Override
    public String toString() {
        return "GastDaten[name=***, vorname=***, email=***, rollen=" + rollen + ", sprache=" + sprache + "]";
    }
}
