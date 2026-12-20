package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import java.util.List;

/**
 * Ein Gast fuer Liste und Formular.
 *
 * @param rollen in Anzeigereihenfolge (Anlaesse, Wunschliste, zuletzt ADMINISTRATOR)
 * @param einladung Name des Einladungsstatus, z. B. {@code NICHT_EINGELADEN}
 * @param haushaltVersion Version des Haushalts fuer optimistisches Sperren
 * @param kontoVersion Version des Kontos fuer optimistisches Sperren
 */
public record GastAnsicht(long id, String name, String vorname, String email, List<Rolle> rollen,
        Sprache sprache, String einladung, long haushaltVersion, long kontoVersion) {

    @Override
    public String toString() {
        return "GastAnsicht[id=" + id + ", rollen=" + rollen + ", sprache=" + sprache + ", einladung=" + einladung
                + "]";
    }
}
