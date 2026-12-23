package ch.janaclaudio.hochzeit.versand.service;

/** Ausgang von {@link Massenversand#abbrechen(long)}. */
public enum AbbruchErgebnis {
    /** Die offenen Mails gehen nicht mehr hinaus. */
    ABGEBROCHEN,
    /** Es gab nichts mehr abzubrechen, der Lauf hat alle Mails verarbeitet. */
    SCHON_FERTIG,
    /** Der Lauf war schon vorher abgebrochen (z. B. Doppelklick). */
    SCHON_ABGEBROCHEN,
    /** Der Lauf ist vorbei (fertig oder abgebrochen), und inzwischen laeuft ein neuer; dieser bleibt unberuehrt. */
    ANDERER_LAUF
}
