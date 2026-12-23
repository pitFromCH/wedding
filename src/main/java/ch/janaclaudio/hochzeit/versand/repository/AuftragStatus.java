package ch.janaclaudio.hochzeit.versand.repository;

/**
 * Zustand eines Mail-Auftrags: {@code OFFEN -> IN_VERSAND -> GESENDET | FEHLGESCHLAGEN}, dazu
 * {@code OFFEN -> ABGEBROCHEN} („Versand abbrechen“) und {@code FEHLGESCHLAGEN -> OFFEN} (nur durch „Erneut
 * senden“). Kein automatischer Retry; {@code IN_VERSAND} beim Start wird {@code FEHLGESCHLAGEN}.
 */
public enum AuftragStatus {
    OFFEN,
    IN_VERSAND,
    GESENDET,
    FEHLGESCHLAGEN,
    /** Der Lauf wurde abgebrochen, bevor diese Mail an der Reihe war; endgueltig. */
    ABGEBROCHEN
}
