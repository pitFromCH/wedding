package ch.janaclaudio.hochzeit.zugang.repository;

/** Ob ein Konto gerade einen Login zulaesst ({@link Konto#loginStand}). */
public enum LoginStand {
    /** Login-Versuche sind moeglich. */
    OFFEN,
    /** Zu viele Fehlversuche: bis zum Ende der Wartezeit wird jeder Versuch abgelehnt. */
    WARTEZEIT,
    /** Gesperrt, automatisch oder durch den Admin; nur Reaktivieren hilft. */
    GESPERRT
}
