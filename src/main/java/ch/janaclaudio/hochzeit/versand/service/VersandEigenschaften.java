package ch.janaclaudio.hochzeit.versand.service;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Werte unter {@code app.*} fuer den Versand. Basis-URL und Absender kommen nur aus Env oder
 * Secret ({@code APP_BASIS_URL}, {@code MAIL_ABSENDER}).
 *
 * @param basisUrl Schema, Host und Port fuer Links in Mails (ohne Kontextpfad), nie aus dem Request
 * @param mail Absenderadresse
 * @param versand Scheduler-Intervall und Wartezeit beim Sofortversand
 */
@ConfigurationProperties("app")
public record VersandEigenschaften(String basisUrl, @DefaultValue Mail mail, @DefaultValue Takt versand) {

    /** @param absender Adresse im Feld From, Anzeigename ist immer „Jana &amp; Claudio“ */
    public record Mail(String absender) {
    }

    /**
     * @param intervall Pause zwischen zwei Laeufen des Schedulers
     * @param warten wie lange der Sofortversand auf einen Auftrag wartet, den der Scheduler schon hat
     */
    public record Takt(@DefaultValue("PT10S") Duration intervall, @DefaultValue("PT30S") Duration warten) {
    }
}
