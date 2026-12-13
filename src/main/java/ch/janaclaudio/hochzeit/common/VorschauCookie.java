package ch.janaclaudio.hochzeit.common;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Wert des Cookies {@code vorschau}: {@code <Ablauf in Epoch-Sekunden>.<Signatur>}. Die
 * Signatur ist HMAC-SHA256 mit dem HMAC-Schluessel ueber Ablaufzeit und SHA-256 des
 * Vorschau-Passworts; ein Passwortwechsel macht damit alle alten Cookies ungueltig. Reine
 * Logik ohne Servlet-API.
 */
public class VorschauCookie {

    static final String NAME = "vorschau";
    static final Duration DAUER = Duration.ofDays(30);

    private static final String ALGORITHMUS = "HmacSHA256";
    private static final Base64.Encoder BASE64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder BASE64_LESEN = Base64.getUrlDecoder();

    private final SecretKeySpec schluessel;
    private final String passwortHash;

    VorschauCookie(byte[] schluessel, String passwort) {
        this.schluessel = new SecretKeySpec(schluessel, ALGORITHMUS);
        this.passwortHash = HexFormat.of().formatHex(sha256(passwort));
    }

    /** Signierter Cookie-Wert, gueltig bis {@code ablauf}. */
    String signiere(Instant ablauf) {
        long sekunden = ablauf.getEpochSecond();
        return sekunden + "." + BASE64.encodeToString(hmac(sekunden));
    }

    /** {@code true}, wenn der Wert unveraendert signiert und noch nicht abgelaufen ist. */
    boolean gueltig(String wert, Instant jetzt) {
        if (wert == null) {
            return false;
        }
        int punkt = wert.indexOf('.');
        if (punkt <= 0 || punkt == wert.length() - 1) {
            return false;
        }
        long sekunden;
        byte[] signatur;
        try {
            sekunden = Long.parseLong(wert.substring(0, punkt));
            signatur = BASE64_LESEN.decode(wert.substring(punkt + 1));
        } catch (IllegalArgumentException e) {
            return false;
        }
        // Signatur immer pruefen (konstante Zeit), Ablauf danach.
        boolean echt = MessageDigest.isEqual(hmac(sekunden), signatur);
        return echt && jetzt.getEpochSecond() < sekunden;
    }

    /** Vergleicht eine Eingabe in konstanter Zeit mit dem Vorschau-Passwort. */
    boolean passwortStimmt(String eingabe) {
        byte[] erwartet = HexFormat.of().parseHex(passwortHash);
        return MessageDigest.isEqual(erwartet, sha256(eingabe == null ? "" : eingabe));
    }

    private byte[] hmac(long sekunden) {
        try {
            Mac mac = Mac.getInstance(ALGORITHMUS);
            mac.init(schluessel);
            return mac.doFinal((sekunden + "|" + passwortHash).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(ALGORITHMUS + " nicht verfuegbar", e);
        }
    }

    private static byte[] sha256(String text) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 nicht verfuegbar", e);
        }
    }
}
