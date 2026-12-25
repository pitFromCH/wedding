package ch.janaclaudio.hochzeit.rueckmeldung.service;

import ch.janaclaudio.hochzeit.common.Anlass;
import java.util.List;

/** Die Eingabe ist unvollstaendig oder ungueltig. Nichts gespeichert. */
public class RueckmeldungUngueltigException extends RuntimeException {

    private final transient List<Anlass> offeneAnlaesse;
    private final boolean personenUngueltig;
    private final boolean bemerkungZuLang;

    RueckmeldungUngueltigException(List<Anlass> offeneAnlaesse, boolean personenUngueltig, boolean bemerkungZuLang) {
        super("Rueckmeldung unvollstaendig oder ungueltig");
        this.offeneAnlaesse = List.copyOf(offeneAnlaesse);
        this.personenUngueltig = personenUngueltig;
        this.bemerkungZuLang = bemerkungZuLang;
    }

    /** Eigene Anlaesse ohne Zu- oder Absage. */
    public List<Anlass> offeneAnlaesse() {
        return offeneAnlaesse;
    }

    public boolean personenUngueltig() {
        return personenUngueltig;
    }

    public boolean bemerkungZuLang() {
        return bemerkungZuLang;
    }
}
