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
 * @param versand Scheduler-Intervall, Wartezeit beim Sofortversand, Zeitfenster fuer „Passwort vergessen“ und
 *        Drosselung der Massenlaeufe
 */
@ConfigurationProperties("app")
public record VersandEigenschaften(String basisUrl, @DefaultValue Mail mail, @DefaultValue Takt versand) {

    /** @param absender Adresse im Feld From, Anzeigename ist immer „Jana &amp; Claudio“ */
    public record Mail(String absender) {
    }

    /**
     * @param intervall Pause zwischen zwei Laeufen des Schedulers
     * @param warten wie lange der Sofortversand insgesamt wartet, bis er an der Reihe ist und der Ausgang feststeht
     * @param passwortVergessenFenster hoechstens eine selbst angeforderte Link-Mail pro Konto in dieser Zeit,
     *        mindestens 1 Minute (sonst bricht der Start ab)
     * @param etappe Mails pro Etappe eines Massenlaufs, mindestens 1; ein Lauf behaelt den Wert vom Start
     * @param pause Pause zwischen zwei Etappen, mindestens 1 Sekunde
     * @param tageskontingent ab so vielen gesendeten Mails pro Kalendertag (Europe/Zurich) wartet der
     *        Massenlauf bis Mitternacht, mindestens 1
     */
    public record Takt(@DefaultValue("PT10S") Duration intervall, @DefaultValue("PT30S") Duration warten,
            @DefaultValue("PT15M") Duration passwortVergessenFenster, @DefaultValue("50") Integer etappe,
            @DefaultValue("PT1M") Duration pause, @DefaultValue("500") Integer tageskontingent) {

        private static final Duration MIN_FENSTER = Duration.ofMinutes(1);
        private static final Duration MIN_PAUSE = Duration.ofSeconds(1);

        public Takt {
            if (passwortVergessenFenster == null || passwortVergessenFenster.compareTo(MIN_FENSTER) < 0) {
                throw new IllegalStateException("app.versand.passwort-vergessen-fenster"
                        + " (APP_VERSAND_PASSWORT_VERGESSEN_FENSTER) muss mindestens 1 Minute sein, z. B. PT15M; ist "
                        + passwortVergessenFenster);
            }
            pruefeMindestens1(etappe, "app.versand.etappe (APP_VERSAND_ETAPPE)");
            pruefeMindestens1(tageskontingent, "app.versand.tageskontingent (APP_VERSAND_TAGESKONTINGENT)");
            if (pause == null || pause.compareTo(MIN_PAUSE) < 0) {
                throw new IllegalStateException("app.versand.pause (APP_VERSAND_PAUSE) muss mindestens"
                        + " 1 Sekunde sein, z. B. PT1M; ist " + pause);
            }
        }

        private static void pruefeMindestens1(Integer wert, String name) {
            if (wert == null || wert < 1) {
                throw new IllegalStateException(name + " muss mindestens 1 sein; ist " + wert);
            }
        }
    }
}
