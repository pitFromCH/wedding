package ch.janaclaudio.hochzeit.gaeste.repository;

/**
 * Einladungsstatus eines Haushalts. Ab Story 3.1 wird er aus zugang berechnet (Passwort und
 * neuester Magic Link); die Spalte {@code haushalt.einladungsstatus} bleibt bestehen, wird aber nicht
 * mehr gepflegt (neue Haushalte: {@link #NICHT_EINGELADEN}).
 */
public enum Einladungsstatus {
    NICHT_EINGELADEN,
    LINK_OFFEN,
    LINK_ABGELAUFEN,
    PASSWORT_GESETZT
}
