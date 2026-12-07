package ch.janaclaudio.hochzeit.common;

/**
 * Rollen eines Kontos. Kumulierbar; persistiert als Name ({@code @Enumerated(STRING)}).
 * ADMINISTRATOR steht per {@code RoleHierarchy} ueber allen anderen Rollen.
 */
public enum Rolle {
    ADMINISTRATOR,
    APERO,
    HOCHZEIT,
    FERIEN,
    WUNSCHLISTE
}
