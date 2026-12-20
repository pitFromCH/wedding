package ch.janaclaudio.hochzeit.gaeste.web;

/**
 * Bestaetigungspflichtige Aktionen im ⋯-Menue der Gaeste-Liste. {@link #schluessel()} ist zugleich
 * URL-Segment ({@code /admin/gaeste/{id}/<schluessel>}) und Teil der Message-Keys
 * {@code admin.gaeste.<schluessel>.*}.
 */
public enum Aktion {
    SPERREN("sperren", false),
    REAKTIVIEREN("reaktivieren", false),
    LOESCHEN("loeschen", true);

    private final String schluessel;
    private final boolean gefaehrlich;

    Aktion(String schluessel, boolean gefaehrlich) {
        this.schluessel = schluessel;
        this.gefaehrlich = gefaehrlich;
    }

    public String schluessel() {
        return schluessel;
    }

    /** Destruktiv und nicht umkehrbar: Aktionsknopf rot. */
    public boolean gefaehrlich() {
        return gefaehrlich;
    }
}
