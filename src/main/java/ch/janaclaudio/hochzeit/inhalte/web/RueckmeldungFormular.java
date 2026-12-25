package ch.janaclaudio.hochzeit.inhalte.web;

import ch.janaclaudio.hochzeit.common.Anlass;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungEingabe;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungStand;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Formular der Sektion „Rueckmeldung“. Die Felder bleiben Text, damit ungueltige Eingaben erhalten bleiben;
 * {@code antworten} hat den Namen des Anlasses als Schluessel und {@link #JA} oder {@link #NEIN} als Wert.
 */
public class RueckmeldungFormular {

    /** Name im Modell. */
    static final String NAME = "rueckmeldung";
    static final String JA = "ja";
    static final String NEIN = "nein";

    private Map<String, String> antworten = new HashMap<>();
    private String personen = "";
    private String bemerkung = "";
    private Long version;

    static RueckmeldungFormular aus(RueckmeldungStand stand) {
        RueckmeldungFormular formular = new RueckmeldungFormular();
        stand.antworten().forEach((anlass, zusage) -> formular.antworten.put(anlass.name(), zusage ? JA : NEIN));
        formular.personen = stand.personen() == null ? "" : stand.personen().toString();
        formular.bemerkung = stand.bemerkung() == null ? "" : stand.bemerkung();
        formular.version = stand.version();
        return formular;
    }

    /** Unbekannte Werte gelten als nicht ausgefuellt. */
    RueckmeldungEingabe eingabe() {
        Map<Anlass, Boolean> zusagen = new EnumMap<>(Anlass.class);
        for (Anlass anlass : Anlass.values()) {
            String wahl = antworten.get(anlass.name());
            if (JA.equals(wahl) || NEIN.equals(wahl)) {
                zusagen.put(anlass, JA.equals(wahl));
            }
        }
        return new RueckmeldungEingabe(zusagen, zahl(personen), bemerkung, version);
    }

    private static Integer zahl(String text) {
        try {
            return text == null ? null : Integer.valueOf(text.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public Map<String, String> getAntworten() {
        return antworten;
    }

    public void setAntworten(Map<String, String> antworten) {
        this.antworten = antworten == null ? new HashMap<>() : antworten;
    }

    public String getPersonen() {
        return personen;
    }

    public void setPersonen(String personen) {
        this.personen = personen;
    }

    public String getBemerkung() {
        return bemerkung;
    }

    public void setBemerkung(String bemerkung) {
        this.bemerkung = bemerkung;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
