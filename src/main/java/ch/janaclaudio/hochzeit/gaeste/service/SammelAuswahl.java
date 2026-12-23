package ch.janaclaudio.hochzeit.gaeste.service;

import java.util.Objects;

/**
 * Welche gesammelte Mail an wen geht.
 *
 * @param nachLauf nur bei {@link SammelArt#NEUE_LINKS}: nur an die nicht erreichten Empfaenger dieses Laufs;
 *        {@code null} fuer alle
 */
public record SammelAuswahl(SammelArt art, Long nachLauf) {

    public static final SammelAuswahl EINLADUNGEN = new SammelAuswahl(SammelArt.EINLADUNG, null);
    public static final SammelAuswahl NEUE_LINKS = new SammelAuswahl(SammelArt.NEUE_LINKS, null);

    public SammelAuswahl {
        Objects.requireNonNull(art, "art");
        if (nachLauf != null && art != SammelArt.NEUE_LINKS) {
            throw new IllegalArgumentException("Nachsenden gibt es nur bei neuen Links");
        }
    }

    /** „An die offenen n Empfaenger senden“ nach einem Lauf „Neue Links“. */
    public static SammelAuswahl nachsenden(long lauf) {
        return new SammelAuswahl(SammelArt.NEUE_LINKS, lauf);
    }
}
