package ch.janaclaudio.hochzeit.common;

/**
 * Anlaesse der Hochzeit. Jeder Anlass hat genau eine Rolle, die zur Teilnahme berechtigt.
 */
public enum Anlass {
    APERO(Rolle.APERO),
    HOCHZEIT(Rolle.HOCHZEIT),
    FERIEN(Rolle.FERIEN);

    private final Rolle rolle;

    Anlass(Rolle rolle) {
        this.rolle = rolle;
    }

    /**
     * @return die Rolle, die zu diesem Anlass berechtigt
     */
    public Rolle rolle() {
        return rolle;
    }
}
