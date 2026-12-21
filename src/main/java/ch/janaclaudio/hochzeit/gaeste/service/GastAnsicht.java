package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.repository.Einladungsstatus;
import java.util.List;

/**
 * Ein Gast fuer Liste und Formular.
 *
 * @param rollen in Anzeigereihenfolge (Anlaesse, Wunschliste, zuletzt ADMINISTRATOR)
 * @param einladung Name des berechneten Einladungsstatus, z. B. {@code NICHT_EINGELADEN} oder {@code LINK_OFFEN}
 * @param resttage bei {@code LINK_OFFEN} die Resttage fuer „n T.“ ({@link Resttage}), sonst 0
 * @param haushaltVersion Version des Haushalts fuer optimistisches Sperren
 * @param kontoVersion Version des Kontos fuer optimistisches Sperren
 * @param gesperrt ob das Konto gesperrt ist (die Liste zeigt dann „Gesperrt“ statt der Einladung)
 */
public record GastAnsicht(long id, String name, String vorname, String email, List<Rolle> rollen,
        Sprache sprache, String einladung, int resttage, long haushaltVersion, long kontoVersion,
        boolean gesperrt) {

    /** Ob „Neuen Link senden“ erlaubt ist: nicht gesperrt und noch kein Passwort. */
    public boolean linkSendbar() {
        return !gesperrt && !Einladungsstatus.PASSWORT_GESETZT.name().equals(einladung);
    }

    @Override
    public String toString() {
        return "GastAnsicht[id=" + id + ", rollen=" + rollen + ", sprache=" + sprache + ", einladung=" + einladung
                + ", resttage=" + resttage + ", gesperrt=" + gesperrt + "]";
    }
}
