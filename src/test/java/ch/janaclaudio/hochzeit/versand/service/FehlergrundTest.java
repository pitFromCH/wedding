package ch.janaclaudio.hochzeit.versand.service;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.InternetAddress;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;

/** Einordnung der Fehler, wie Spring und Angus Mail sie werfen (Story 3.7). */
class FehlergrundTest {

    @Test
    void abgelehnteAdresse() throws Exception {
        Address[] keine = {};
        Address[] anna = {new InternetAddress("anna@x.ch")};
        assertThat(grund(beimSenden(new SendFailedException("Invalid Addresses", null, keine, keine, anna))))
                .isEqualTo(Fehlergrund.ADRESSE_ABGELEHNT);
        assertThat(grund(beimSenden(new SendFailedException("Greylisting", null, keine, anna, keine))))
                .as("voruebergehend").isEqualTo(Fehlergrund.SONST);
        assertThat(grund(beimSenden(new SendFailedException("ohne Angaben")))).isEqualTo(Fehlergrund.SONST);
    }

    @Test
    void serverNichtErreichbar() {
        assertThat(grund(new MailSendException("Mail server connection failed",
                new MessagingException("Could not connect", new ConnectException("refused")))))
                .isEqualTo(Fehlergrund.SERVER_NICHT_ERREICHBAR);
        assertThat(grund(new MailSendException("Mail server connection failed",
                new MessagingException("Got bad greeting")))).isEqualTo(Fehlergrund.SERVER_NICHT_ERREICHBAR);
        assertThat(grund(new MailSendException("Mail server connection failed",
                new MessagingException("Exception reading response", new SocketTimeoutException("timeout")))))
                .isEqualTo(Fehlergrund.SERVER_NICHT_ERREICHBAR);
    }

    /** Die Mail kann schon beim Server sein: nach DATA oder erst beim Schliessen der Verbindung. */
    @Test
    void verbindungBeimSendenAbgebrochen() {
        assertThat(grund(beimSenden(new MessagingException("Exception reading response",
                new SocketTimeoutException("timeout"))))).isEqualTo(Fehlergrund.VERBINDUNG_ABGEBROCHEN);
        assertThat(grund(beimSenden(new SendFailedException("[EOF]")))).isEqualTo(Fehlergrund.VERBINDUNG_ABGEBROCHEN);
        assertThat(grund(new MailSendException("Failed to close server connection after message sending",
                new MessagingException("Server Close Failed", new SocketTimeoutException("timeout")))))
                .isEqualTo(Fehlergrund.VERBINDUNG_ABGEBROCHEN);
    }

    @Test
    void uebrigeFehler() {
        assertThat(grund(new MailAuthenticationException("falsch"))).isEqualTo(Fehlergrund.ANMELDUNG);
        assertThat(grund(new LinkNichtMoeglichException(LinkNichtMoeglichException.GESPERRT)))
                .isEqualTo(Fehlergrund.GESPERRT);
        assertThat(grund(new MailSendException("anna@x.ch"))).isEqualTo(Fehlergrund.SONST);
        assertThat(grund(new IllegalStateException("anna@x.ch"))).isEqualTo(Fehlergrund.SONST);
        assertThat(Fehlergrund.von(null)).isEqualTo(Fehlergrund.SONST);
        assertThat(Fehlergrund.von("Restore")).isEqualTo(Fehlergrund.SONST);
    }

    @ParameterizedTest
    @EnumSource(Fehlergrund.class)
    void gespeicherterTextFuehrtZumGrund(Fehlergrund grund) {
        assertThat(Fehlergrund.von(grund.text())).isEqualTo(grund);
    }

    private static MailSendException beimSenden(Exception fehler) {
        return new MailSendException(Map.of("mail", fehler));
    }

    private static Fehlergrund grund(RuntimeException fehler) {
        String text = Fehlergrund.text(fehler);
        assertThat(text).doesNotContain("@");
        return Fehlergrund.von(text);
    }
}
