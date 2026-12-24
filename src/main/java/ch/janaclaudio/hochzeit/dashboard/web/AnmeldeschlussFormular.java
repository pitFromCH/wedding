package ch.janaclaudio.hochzeit.dashboard.web;

/**
 * Formular der Karte „Anmeldeschluss“. {@code datum} bleibt Text (ISO, wie von {@code input type="date"}), damit eine
 * ungueltige Eingabe erhalten bleibt.
 */
public class AnmeldeschlussFormular {

    private String datum;
    private Long version;
    private boolean bestaetigt;

    public String getDatum() {
        return datum;
    }

    public void setDatum(String datum) {
        this.datum = datum;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public boolean isBestaetigt() {
        return bestaetigt;
    }

    public void setBestaetigt(boolean bestaetigt) {
        this.bestaetigt = bestaetigt;
    }
}
