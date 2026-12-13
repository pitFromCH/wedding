package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * Signatur und Pruefung des Vorschau-Cookies (Story 1.5): gueltig, abgelaufen, manipuliert,
 * anderes Passwort, anderer Schluessel.
 */
class VorschauCookieTest {

    private static final byte[] SCHLUESSEL = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);
    private static final Instant JETZT = Instant.parse("2026-12-13T10:00:00Z");
    private static final Instant ABLAUF = JETZT.plus(Duration.ofDays(30));

    private final VorschauCookie cookie = new VorschauCookie(SCHLUESSEL, "Vorschau-Passwort");

    @Test
    void gueltigBisZumAblauf() {
        String wert = cookie.signiere(ABLAUF);

        assertThat(wert).matches("\\d+\\.[A-Za-z0-9_-]+");
        assertThat(cookie.gueltig(wert, JETZT)).isTrue();
        assertThat(cookie.gueltig(wert, ABLAUF.minusSeconds(1))).isTrue();
    }

    @Test
    void abgelaufen() {
        String wert = cookie.signiere(ABLAUF);

        assertThat(cookie.gueltig(wert, ABLAUF)).isFalse();
        assertThat(cookie.gueltig(wert, ABLAUF.plusSeconds(3600))).isFalse();
    }

    @Test
    void manipuliert() {
        String wert = cookie.signiere(ABLAUF);
        String signatur = wert.substring(wert.indexOf('.') + 1);
        long spaeter = ABLAUF.plus(Duration.ofDays(365)).getEpochSecond();

        // Ablauf verlaengert, Signatur behalten
        assertThat(cookie.gueltig(spaeter + "." + signatur, JETZT)).isFalse();
        // Signatur veraendert
        char erstes = signatur.charAt(0);
        String andere = (erstes == 'A' ? 'B' : 'A') + signatur.substring(1);
        assertThat(cookie.gueltig(ABLAUF.getEpochSecond() + "." + andere, JETZT)).isFalse();
        // Kaputte Formate
        for (String kaputt : new String[] {null, "", ".", "abc", "123.", ".abc", "x." + signatur,
                ABLAUF.getEpochSecond() + ".%%%", ABLAUF.getEpochSecond() + "." + signatur + "x"}) {
            assertThat(cookie.gueltig(kaputt, JETZT)).as(String.valueOf(kaputt)).isFalse();
        }
    }

    @Test
    void anderesPasswortMachtAlteCookiesUngueltig() {
        String wert = cookie.signiere(ABLAUF);
        VorschauCookie neu = new VorschauCookie(SCHLUESSEL, "Neues-Passwort");

        assertThat(neu.gueltig(wert, JETZT)).isFalse();
    }

    @Test
    void andererSchluessel() {
        String wert = cookie.signiere(ABLAUF);
        VorschauCookie fremd = new VorschauCookie(
                "fedcba9876543210fedcba9876543210".getBytes(StandardCharsets.UTF_8), "Vorschau-Passwort");

        assertThat(fremd.gueltig(wert, JETZT)).isFalse();
    }

    @Test
    void passwortVergleich() {
        assertThat(cookie.passwortStimmt("Vorschau-Passwort")).isTrue();
        assertThat(cookie.passwortStimmt("vorschau-passwort")).isFalse();
        assertThat(cookie.passwortStimmt("")).isFalse();
        assertThat(cookie.passwortStimmt(null)).isFalse();
    }
}
