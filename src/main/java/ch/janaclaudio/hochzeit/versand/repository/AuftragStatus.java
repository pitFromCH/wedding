package ch.janaclaudio.hochzeit.versand.repository;

/**
 * Zustand eines Mail-Auftrags: {@code OFFEN -> IN_VERSAND -> GESENDET | FEHLGESCHLAGEN}. Kein
 * automatischer Retry; {@code IN_VERSAND} beim Start wird {@code FEHLGESCHLAGEN}.
 */
public enum AuftragStatus {
    OFFEN,
    IN_VERSAND,
    GESENDET,
    FEHLGESCHLAGEN
}
