package ch.janaclaudio.hochzeit.zugang.service;

/** Verstoss gegen die Passwortregeln beim Setzen ueber den Link. */
public enum PasswortFehler {
    /** Weniger als {@value LinkEinloesung#MIN_ZEICHEN} Zeichen. */
    ZU_KURZ,
    /** Mehr als {@value LinkEinloesung#MAX_BYTES} Bytes UTF-8 (Grenze von bcrypt). */
    ZU_LANG,
    /** Wiederholung stimmt nicht mit dem Passwort ueberein. */
    UNGLEICH
}
