package ch.janaclaudio.hochzeit.versand.service;

import ch.janaclaudio.hochzeit.versand.repository.AuftragStatus;
import ch.janaclaudio.hochzeit.versand.repository.MailAuftrag;
import ch.janaclaudio.hochzeit.versand.repository.MailAuftragRepository;
import ch.janaclaudio.hochzeit.versand.repository.MailTyp;
import ch.janaclaudio.hochzeit.versand.repository.Prioritaet;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

/**
 * Einziger Weg fuer Mails: Auftraege in der Outbox anlegen und versenden, sofort oder ueber den
 * {@link VersandScheduler}. Beide nutzen denselben Ablauf in eigenen Transaktionen:
 * <ol>
 *   <li>Auftrag beanspruchen ({@code OFFEN -> IN_VERSAND} per bedingtem UPDATE, nie doppelt),</li>
 *   <li>Token erzeugen ({@link LinkErzeuger}), per SMTP senden und {@code GESENDET} setzen (Anrede und
 *       Inhalt geleert),</li>
 *   <li>bei einem Fehler rollt Schritt 2 zurueck (kein neues Token, aeltere Links bleiben gueltig), und
 *       eine dritte Transaktion setzt {@code FEHLGESCHLAGEN}.</li>
 * </ol>
 * Kein automatischer Retry. Logs enthalten nie Token oder Adresse, nur Auftrags-IDs und den
 * Fehlertyp.
 */
@Service
public class Versand {

    private static final Logger LOG = LoggerFactory.getLogger(Versand.class);

    /** Hoechstens so viele Auftraege pro Scheduler-Lauf. */
    static final int LAUF_GROESSE = 100;

    /** Grund fuer Auftraege, die beim Start noch {@code IN_VERSAND} waren. */
    static final String GRUND_NEUSTART = "Abgebrochen durch Neustart";

    private static final Duration ABFRAGE_PAUSE = Duration.ofMillis(200);

    private final MailAuftragRepository auftraege;
    private final LinkErzeuger links;
    private final MailVorlagen vorlagen;
    private final JavaMailSender smtp;
    private final TransactionTemplate neueTransaktion;
    private final Clock uhr;
    private final VersandEigenschaften eigenschaften;
    private final String linkBasis;

    Versand(MailAuftragRepository auftraege, LinkErzeuger links, MailVorlagen vorlagen, JavaMailSender smtp,
            PlatformTransactionManager transaktionen, Clock uhr, VersandEigenschaften eigenschaften,
            @Value("${server.servlet.context-path:/}") String kontextpfad) {
        this.auftraege = auftraege;
        this.links = links;
        this.vorlagen = vorlagen;
        this.smtp = smtp;
        this.neueTransaktion = new TransactionTemplate(transaktionen);
        this.neueTransaktion.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.uhr = uhr;
        this.eigenschaften = eigenschaften;
        this.linkBasis = linkBasis(eigenschaften.basisUrl(), kontextpfad);
    }

    /** {@code {basis-url}{kontextpfad}/link/}, ohne doppelte Schraegstriche. */
    static String linkBasis(String basisUrl, String kontextpfad) {
        if (!StringUtils.hasText(basisUrl)) {
            throw new IllegalStateException("app.basis-url (APP_BASIS_URL) fehlt");
        }
        String basis = basisUrl.strip().replaceAll("/+$", "");
        String pfad = kontextpfad == null ? "" : kontextpfad.strip().replaceAll("/+$", "");
        if (!pfad.isEmpty() && !pfad.startsWith("/")) {
            pfad = "/" + pfad;
        }
        return basis + pfad + "/link/";
    }

    // ------------------------------------------------------------ Auftraege

    /**
     * Legt einen EINZEL-Auftrag fuer einen neuen Link an und versendet ihn sofort.
     *
     * @param vorname fuer die Anrede, wird nach dem Versand geleert
     * @return ob die Mail gesendet wurde
     */
    public Ausgang sendeLinkSofort(long kontoId, String vorname) {
        return sendeSofort(neuerLinkAuftrag(kontoId, vorname));
    }

    /** Legt einen offenen EINZEL-Auftrag fuer einen neuen Link an (eigene Transaktion). */
    public long neuerLinkAuftrag(long kontoId, String vorname) {
        Objects.requireNonNull(vorname, "vorname");
        MailAuftrag auftrag = neueTransaktion.execute(status -> auftraege.save(
                MailAuftrag.magicLink(kontoId, vorname, Prioritaet.EINZEL, null, uhr.instant())));
        LOG.info("Auftrag {} angelegt (Link, Konto {})", auftrag.getId(), kontoId);
        return auftrag.getId();
    }

    /**
     * Legt einen offenen EINZEL-Auftrag „Passwort vergessen“ an (eigene Transaktion), ausser es gibt fuer das
     * Konto schon einen offenen, einen in Versand oder einen, dessen Mail im Zeitfenster
     * {@code app.versand.passwort-vergessen-fenster} hinausging. Den Versand macht der Scheduler. Gleichzeitige
     * Aufrufe fuer dasselbe Konto muss der Aufrufer nacheinander ausfuehren.
     *
     * @return ID des neuen Auftrags, leer im Zeitfenster
     */
    public Optional<Long> passwortVergessenAuftrag(long kontoId) {
        Instant jetzt = uhr.instant();
        Instant seit = jetzt.minus(eigenschaften.versand().passwortVergessenFenster());
        Long id = neueTransaktion.execute(status ->
                auftraege.offenOderGesendetSeit(kontoId, MailTyp.PASSWORT_VERGESSEN, seit)
                        ? null
                        : auftraege.save(MailAuftrag.passwortVergessen(kontoId, jetzt)).getId());
        if (id == null) {
            LOG.info("Kein Auftrag (Passwort vergessen, Konto {}): schon einer im Zeitfenster", kontoId);
        } else {
            LOG.info("Auftrag {} angelegt (Passwort vergessen, Konto {})", id, kontoId);
        }
        return Optional.ofNullable(id);
    }

    /**
     * Versendet den Auftrag sofort. Hat ihn schon der Scheduler, wartet der Aufruf hoechstens
     * {@code app.versand.warten} auf dessen Ausgang.
     */
    public Ausgang sendeSofort(long auftragId) {
        if (!versende(auftragId)) {
            return warteAufAusgang(auftragId);
        }
        return status(auftragId).filter(s -> s == AuftragStatus.GESENDET).isPresent()
                ? Ausgang.GESENDET : Ausgang.FEHLGESCHLAGEN;
    }

    /**
     * Versendet offene Auftraege, EINZEL vor MASSE und dann nach Erstellungszeit; pro Lauf hoechstens
     * {@value #LAUF_GROESSE}. Jeder Auftrag wird einzeln neu ausgewaehlt, damit ein neuer
     * EINZEL-Auftrag vor den restlichen MASSE-Auftraegen drankommt.
     *
     * @return Anzahl bearbeiteter Auftraege (gesendet oder fehlgeschlagen)
     */
    public int sendeOffene() {
        int bearbeitet = 0;
        while (bearbeitet < LAUF_GROESSE) {
            List<Long> naechster = auftraege.offeneIds(Limit.of(1));
            if (naechster.isEmpty()) {
                break;
            }
            if (versende(naechster.getFirst())) {
                bearbeitet++;
            }
        }
        return bearbeitet;
    }

    /**
     * Setzt alle Auftraege, die noch {@code IN_VERSAND} sind, auf {@code FEHLGESCHLAGEN} (kein
     * Doppelversand nach einem Neustart). Laeuft beim Start vor dem ersten Scheduler-Lauf.
     *
     * @return Anzahl betroffener Auftraege
     */
    public int raeumeNachNeustartAuf() {
        Integer anzahl = neueTransaktion.execute(status -> auftraege.setzeAlle(
                AuftragStatus.IN_VERSAND, AuftragStatus.FEHLGESCHLAGEN, GRUND_NEUSTART));
        int betroffen = anzahl == null ? 0 : anzahl;
        if (betroffen > 0) {
            LOG.warn("{} Auftraege waren beim Start noch in Versand und sind jetzt fehlgeschlagen", betroffen);
        }
        return betroffen;
    }

    // -------------------------------------------------------------- Ablauf

    /**
     * @return {@code false}, wenn ein anderer den Auftrag schon beansprucht hat
     */
    private boolean versende(long auftragId) {
        Integer beansprucht = neueTransaktion.execute(status -> auftraege.beanspruche(auftragId));
        if (beansprucht == null || beansprucht == 0) {
            return false;
        }
        try {
            neueTransaktion.executeWithoutResult(status -> sende(auftragId));
            LOG.info("Auftrag {} gesendet", auftragId);
        } catch (RuntimeException e) {
            String grund = grund(e);
            neueTransaktion.executeWithoutResult(status ->
                    auftraege.findById(auftragId).ifPresent(a -> a.fehlgeschlagen(grund)));
            LOG.warn("Auftrag {} fehlgeschlagen: {}", auftragId, grund);
        }
        return true;
    }

    /** Schritt 2: Token erzeugen, Auftrag als gesendet speichern, SMTP; ein Fehler rollt alles zurueck. */
    private void sende(long auftragId) {
        MailAuftrag auftrag = auftraege.findById(auftragId)
                .orElseThrow(() -> new IllegalStateException("Auftrag verschwunden"));
        NeuerLink link = links.erzeuge(auftrag.getKontoId(), auftrag.getTyp() == MailTyp.PASSWORT_VERGESSEN);
        String url = linkBasis + link.token();
        MailVorlagen.Mail mail = switch (auftrag.getTyp()) {
            case MAGIC_LINK -> vorlagen.magicLink(auftrag.getAnrede(), url, link.sprache());
            case PASSWORT_VERGESSEN -> vorlagen.passwortVergessen(url, link.sprache());
        };
        MimeMessage nachricht = nachricht(mail, link);
        auftrag.gesendet(uhr.instant());
        // Datenbankfehler vor dem Versand erkennen; danach kann nur noch SMTP scheitern.
        auftraege.flush();
        smtp.send(nachricht);
    }

    private MimeMessage nachricht(MailVorlagen.Mail mail, NeuerLink link) {
        MimeMessage nachricht = smtp.createMimeMessage();
        try {
            MimeMessageHelper helfer = new MimeMessageHelper(nachricht, true, StandardCharsets.UTF_8.name());
            helfer.setFrom(new InternetAddress(eigenschaften.mail().absender(), vorlagen.absenderName(link.sprache()),
                    StandardCharsets.UTF_8.name()));
            helfer.setTo(link.email());
            helfer.setSubject(mail.betreff());
            helfer.setText(mail.text(), mail.html());
            // Kopfbild eingebettet (kein externes Bild); addInline erst nach setText.
            helfer.addInline(MailVorlagen.KOPFBILD_CID, MailVorlagen.KOPFBILD, "image/jpeg");
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new IllegalStateException("Mail konnte nicht aufgebaut werden", e);
        }
        return nachricht;
    }

    private Ausgang warteAufAusgang(long auftragId) {
        Instant ende = uhr.instant().plus(eigenschaften.versand().warten());
        while (true) {
            Optional<AuftragStatus> status = status(auftragId);
            if (status.isEmpty() || status.get() == AuftragStatus.FEHLGESCHLAGEN) {
                return Ausgang.FEHLGESCHLAGEN;
            }
            if (status.get() == AuftragStatus.GESENDET) {
                return Ausgang.GESENDET;
            }
            if (!uhr.instant().isBefore(ende)) {
                LOG.warn("Auftrag {}: Ausgang nach {} noch offen", auftragId, eigenschaften.versand().warten());
                return Ausgang.FEHLGESCHLAGEN;
            }
            try {
                Thread.sleep(ABFRAGE_PAUSE);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return Ausgang.FEHLGESCHLAGEN;
            }
        }
    }

    private Optional<AuftragStatus> status(long auftragId) {
        return Optional.ofNullable(neueTransaktion.execute(s ->
                auftraege.findById(auftragId).map(MailAuftrag::getStatus).orElse(null)));
    }

    /**
     * Kurzer Grund ohne Adresse oder Token: nur der Fehlertyp (SMTP-Meldungen koennen die Adresse
     * enthalten), bei {@link LinkNichtMoeglichException} deren feste Meldung.
     */
    static String grund(RuntimeException e) {
        if (e instanceof LinkNichtMoeglichException) {
            return e.getMessage();
        }
        return e.getClass().getSimpleName();
    }
}
