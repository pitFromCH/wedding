package ch.janaclaudio.hochzeit.common;

import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * Vorschau-Gate unter {@code vorschau.*} (aus {@code VORSCHAU_AKTIV}, {@code VORSCHAU_PASSWORT},
 * {@code VORSCHAU_HMAC_SCHLUESSEL}, auch als Docker-Secret). {@link #toString()} und
 * Fehlermeldungen enthalten nie Passwort oder Schluessel.
 *
 * @param aktiv Gate an (Profil {@code nas}: Vorgabe an, sonst aus)
 * @param passwort gemeinsames Vorschau-Passwort
 * @param hmacSchluessel Schluessel fuer die Cookie-Signatur, mindestens {@value #MIN_SCHLUESSEL_BYTES} Bytes
 */
@ConfigurationProperties("vorschau")
public record VorschauEigenschaften(boolean aktiv, String passwort, String hmacSchluessel) {

    /** HMAC-SHA256: Schluessel mindestens so lang wie der Hash. */
    static final int MIN_SCHLUESSEL_BYTES = 32;

    /**
     * Bricht den Start ab, wenn das Gate aktiv ist und Passwort oder Schluessel fehlen bzw. zu
     * kurz sind. Die Meldung nennt nur die Variable, nie den Wert.
     */
    void pruefe() {
        if (!aktiv) {
            return;
        }
        if (!StringUtils.hasText(passwort)) {
            throw new IllegalStateException("Vorschau-Gate ist aktiv, aber VORSCHAU_PASSWORT ist leer");
        }
        if (!StringUtils.hasText(hmacSchluessel) || schluesselBytes().length < MIN_SCHLUESSEL_BYTES) {
            throw new IllegalStateException("Vorschau-Gate ist aktiv, aber VORSCHAU_HMAC_SCHLUESSEL ist kuerzer als "
                    + MIN_SCHLUESSEL_BYTES + " Bytes");
        }
    }

    byte[] schluesselBytes() {
        return hmacSchluessel.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public String toString() {
        return "VorschauEigenschaften[aktiv=" + aktiv + ", passwort=***, hmacSchluessel=***]";
    }
}
