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
 * @param versand Scheduler-Intervall, Wartezeit beim Sofortversand und Zeitfenster fuer „Passwort vergessen“
 */
@ConfigurationProperties("app")
public record VersandEigenschaften(String basisUrl, @DefaultValue Mail mail, @DefaultValue Takt versand) {

    /** @param absender Adresse im Feld From, Anzeigename ist immer „Jana &amp; Claudio“ */
    public record Mail(String absender) {
    }

    /**
     * @param intervall Pause zwischen zwei Laeufen des Schedulers
     * @param warten wie lange der Sofortversand auf einen Auftrag wartet, den der Scheduler schon hat
     * @param passwortVergessenFenster hoechstens eine selbst angeforderte Link-Mail pro Konto in dieser Zeit,
     *        mindestens 1 Minute (sonst bricht der Start ab)
     */
    public record Takt(@DefaultValue("PT10S") Duration intervall, @DefaultValue("PT30S") Duration warten,
            @DefaultValue("PT15M") Duration passwortVergessenFenster) {

        private static final Duration MIN_FENSTER = Duration.ofMinutes(1);

        public Takt {
            if (passwortVergessenFenster == null || passwortVergessenFenster.compareTo(MIN_FENSTER) < 0) {
                throw new IllegalStateException("app.versand.passwort-vergessen-fenster"
                        + " (APP_VERSAND_PASSWORT_VERGESSEN_FENSTER) muss mindestens 1 Minute sein, z. B. PT15M; ist "
                        + passwortVergessenFenster);
            }
        }
    }
}
