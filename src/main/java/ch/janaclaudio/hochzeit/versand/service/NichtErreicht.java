package ch.janaclaudio.hochzeit.versand.service;

import java.util.Set;

/**
 * Konten, deren Mail in einem Lauf „Neue Links“ nicht hinausging (abgebrochen oder fehlgeschlagen). Wer davon
 * weiterhin einen Link braucht, entscheidet gaeste.
 *
 * @param letzterLink Stand der Links beim Start des Laufs, siehe {@link LinkErzeuger#letzterLink()}
 */
public record NichtErreicht(Set<Long> kontoIds, long letzterLink) {

    public NichtErreicht {
        kontoIds = Set.copyOf(kontoIds);
    }
}
