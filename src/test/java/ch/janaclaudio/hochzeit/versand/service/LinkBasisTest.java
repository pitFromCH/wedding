package ch.janaclaudio.hochzeit.versand.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.janaclaudio.hochzeit.common.AppAdresse;
import ch.janaclaudio.hochzeit.common.Sprache;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;

/** Link-Adresse aus Basis-URL und Kontextpfad, Fehlergrund ohne Adresse (Story 3.1). */
class LinkBasisTest {

    @Test
    void basisUrlUndKontextpfad() {
        assertThat(Versand.linkBasis("https://h.example:8086", "/produktion"))
                .isEqualTo("https://h.example:8086/produktion/link/");
        assertThat(Versand.linkBasis("https://h.example/", "/")).isEqualTo("https://h.example/link/");
        assertThat(Versand.linkBasis(" https://h.example// ", "produktion/"))
                .isEqualTo("https://h.example/produktion/link/");
        assertThat(Versand.linkBasis("https://h.example", null)).isEqualTo("https://h.example/link/");
        assertThat(AppAdresse.startseite("https://h.example:8086", "/produktion"))
                .isEqualTo("https://h.example:8086/produktion/");
    }

    @Test
    void ohneBasisUrlKeinStart() {
        assertThatThrownBy(() -> Versand.linkBasis(" ", "/")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void grundOhneAdresse() {
        assertThat(Fehlergrund.text(new MailSendException("anna@x.ch abgelehnt"))).isEqualTo("MailSendException");
        assertThat(Fehlergrund.text(new LinkNichtMoeglichException("Konto gesperrt"))).isEqualTo("Konto gesperrt");
    }

    @Test
    void neuerLinkVerbirgtTokenUndAdresse() {
        NeuerLink link = new NeuerLink("geheim", Instant.EPOCH, "anna@x.ch", Sprache.DE, true);
        assertThat(link.toString()).doesNotContain("geheim", "anna@x.ch");
    }
}
