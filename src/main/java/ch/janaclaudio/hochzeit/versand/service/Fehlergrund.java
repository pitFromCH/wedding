package ch.janaclaudio.hochzeit.versand.service;

import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;

/**
 * Warum eine Mail nicht hinausging, fuer die Anzeige (Text: {@code admin.versand.grund.*}). Am Auftrag steht ein
 * kurzer fester Text ({@link #text(RuntimeException)}), nie die Meldung des Mailservers: sie kann die Adresse
 * enthalten.
 */
public enum Fehlergrund {
    ADRESSE_ABGELEHNT("Adresse abgelehnt"),
    SERVER_NICHT_ERREICHBAR("Mailserver nicht erreichbar"),
    /** Beim Senden abgebrochen, evtl. erst nach der Uebergabe; ob die Mail ankam, ist offen. */
    VERBINDUNG_ABGEBROCHEN("Verbindung abgebrochen"),
    ANMELDUNG(MailAuthenticationException.class.getSimpleName()),
    GESPERRT(LinkNichtMoeglichException.GESPERRT),
    PASSWORT_GESETZT(LinkNichtMoeglichException.PASSWORT_GESETZT),
    SCHON_EINGELADEN(LinkNichtMoeglichException.SCHON_EINGELADEN),
    /** Der Gast bekam seit dem Start des Laufs schon einen Link, einzeln oder ueber „Passwort vergessen“. */
    NEUERER_LINK(LinkNichtMoeglichException.NEUERER_LINK),
    GELOESCHT(LinkNichtMoeglichException.UNBEKANNT),
    /** War beim Start noch in Versand; ob die Mail ankam, ist offen. */
    NEUSTART("Abgebrochen durch Neustart"),
    /** Alles andere; am Auftrag steht der Fehlertyp. */
    SONST(null);

    /** Anfang der Meldung von {@code JavaMailSenderImpl}, wenn keine Verbindung zustande kommt. */
    private static final String VERBINDUNGSAUFBAU = "Mail server connection failed";
    private static final String OHNE_ANTWORT = "[EOF]";

    private final String text;

    Fehlergrund(String text) {
        this.text = text;
    }

    /** Fester Text am Auftrag, {@code null} bei {@link #SONST}. */
    String text() {
        return text;
    }

    /** Grund zum gespeicherten Text eines Auftrags. */
    static Fehlergrund von(String text) {
        for (Fehlergrund grund : values()) {
            if (grund.text != null && grund.text.equals(text)) {
                return grund;
            }
        }
        return SONST;
    }

    /** Kurzer Text ohne Adresse oder Token fuer Auftrag und Log; ohne passenden Grund der Fehlertyp. */
    static String text(RuntimeException fehler) {
        if (fehler instanceof LinkNichtMoeglichException) {
            return fehler.getMessage();
        }
        if (fehler instanceof MailSendException versand) {
            Fehlergrund grund = von(versand);
            if (grund != SONST) {
                return grund.text;
            }
        }
        return fehler.getClass().getSimpleName();
    }

    private static Fehlergrund von(MailSendException fehler) {
        List<Throwable> kette = kette(fehler);
        // „Invalid“ sind nur endgueltig abgelehnte Empfaenger (5xx), nicht voruebergehende Antworten (4xx).
        if (kette.stream().anyMatch(e -> e instanceof SendFailedException s && s.getInvalidAddresses() != null
                && s.getInvalidAddresses().length > 0)) {
            return ADRESSE_ABGELEHNT;
        }
        // Spring meldet Fehler beim Senden je Nachricht, Fehler beim Verbindungsaufbau und beim Schliessen danach
        // als Ursache; die beiden unterscheidet nur der Text.
        if (fehler.getMessageExceptions().length == 0) {
            if (!(fehler.getCause() instanceof MessagingException)) {
                return SONST;
            }
            return String.valueOf(fehler.getMessage()).startsWith(VERBINDUNGSAUFBAU)
                    ? SERVER_NICHT_ERREICHBAR : VERBINDUNG_ABGEBROCHEN;
        }
        return kette.stream().anyMatch(Fehlergrund::verbindungWeg) ? VERBINDUNG_ABGEBROCHEN : SONST;
    }

    /** Zeitueberschreitung oder Verbindungsende; ohne Antwort setzt Angus Mail den Text {@code [EOF]}. */
    private static boolean verbindungWeg(Throwable e) {
        return e instanceof IOException
                || e instanceof MessagingException && String.valueOf(e.getMessage()).contains(OHNE_ANTWORT);
    }

    /** Der Fehler mit allen Ursachen; {@link MessagingException} liefert verkettete Mailfehler als Ursache. */
    private static List<Throwable> kette(MailSendException fehler) {
        List<Throwable> kette = new ArrayList<>();
        Stream.concat(Stream.of(fehler), Arrays.stream(fehler.getMessageExceptions()))
                .forEach(start -> {
                    for (Throwable e = start; e != null && !kette.contains(e); e = e.getCause()) {
                        kette.add(e);
                    }
                });
        return kette;
    }
}
