package ch.janaclaudio.hochzeit.gaeste.repository;

/**
 * Einladungsstatus eines Haushalts, persistiert als Name. Story 2.1 kennt nur
 * {@link #NICHT_EINGELADEN}; Epic 3 ergaenzt die uebrigen Werte (Link offen, abgelaufen, ...).
 */
public enum Einladungsstatus {
    NICHT_EINGELADEN
}
