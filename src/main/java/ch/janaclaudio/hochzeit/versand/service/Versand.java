package ch.janaclaudio.hochzeit.versand.service;

import ch.janaclaudio.hochzeit.common.AppAdresse;
import ch.janaclaudio.hochzeit.common.Sprache;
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
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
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
 * Mails gehen nacheinander hinaus ({@link #reihe}). MASSE-Auftraege gibt die {@link LaufSteuerung} einzeln
 * frei. Kein automatischer Retry, erneut gesendet wird nur auf Knopfdruck ({@link #gibErneutFrei}). Logs enthalten
 * nie Token oder Adresse, nur Auftrags-IDs und den Fehlertyp.
 */
@Service
public class Versand {

    private static final Logger LOG = LoggerFactory.getLogger(Versand.class);

    /** Grund fuer Auftraege, die beim Start noch {@code IN_VERSAND} waren. */
    static final String GRUND_NEUSTART = Fehlergrund.NEUSTART.text();

    private static final Duration ABFRAGE_PAUSE = Duration.ofMillis(200);

    private final MailAuftragRepository auftraege;
    private final LinkErzeuger links;
    private final MailVorlagen vorlagen;
    private final JavaMailSender smtp;
    private final TransactionTemplate neueTransaktion;
    private final Clock uhr;
    private final VersandEigenschaften eigenschaften;
    private final LaufSteuerung laeufe;
    /**
     * Eine Mail nach der andern (eine App-Instanz), fair: Zwei Auftraege fuer denselben Gast (z. B. „Erneut
     * senden“ und ein neuer Lauf) saehen sonst beide noch keine Einladung und gingen beide hinaus.
     */
    private final ReentrantLock reihe = new ReentrantLock(true);
    private final String linkBasis;
    private final String startseite;

    Versand(MailAuftragRepository auftraege, LinkErzeuger links, MailVorlagen vorlagen, JavaMailSender smtp,
            PlatformTransactionManager transaktionen, Clock uhr, VersandEigenschaften eigenschaften,
            LaufSteuerung laeufe, @Value("${server.servlet.context-path:/}") String kontextpfad) {
        this.auftraege = auftraege;
        this.links = links;
        this.vorlagen = vorlagen;
        this.smtp = smtp;
        this.neueTransaktion = new TransactionTemplate(transaktionen);
        this.neueTransaktion.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.uhr = uhr;
        this.eigenschaften = eigenschaften;
        this.laeufe = laeufe;
        this.linkBasis = linkBasis(eigenschaften.basisUrl(), kontextpfad);
        this.startseite = AppAdresse.startseite(eigenschaften.basisUrl(), kontextpfad);
    }

    /** {@code {basis-url}{kontextpfad}/link/}, ohne doppelte Schraegstriche. */
    static String linkBasis(String basisUrl, String kontextpfad) {
        return AppAdresse.startseite(basisUrl, kontextpfad) + "link/";
    }

    // ------------------------------------------------------------ Auftraege

    /**
     * Legt einen EINZEL-Auftrag fuer einen neuen Link an und versendet ihn sofort. Die erste Mail an ein Konto ist
     * die Einladung, jede weitere hat den Text „Neuer Link“.
     *
     * @param vorname fuer die Anrede, wird nach dem Versand geleert
     * @return Ausgang, {@link Ausgang#OFFEN}, wenn er nach der Wartezeit noch nicht feststeht
     */
    public Ausgang sendeLinkSofort(long kontoId, String vorname) {
        return sendeSofort(neuerLinkAuftrag(kontoId, vorname));
    }

    /**
     * Wie {@link #sendeLinkSofort}, aber mit der Mail „Passwort vergessen“, fuer Konten mit Passwort. Der
     * Administrator loest sie aus, darum gilt das Zeitfenster aus {@link #passwortVergessenAuftrag} hier nicht;
     * dort zaehlt diese Mail aber mit.
     */
    public Ausgang sendePasswortLinkSofort(long kontoId) {
        MailAuftrag auftrag = neueTransaktion.execute(status ->
                auftraege.save(MailAuftrag.passwortVergessen(kontoId, uhr.instant())));
        LOG.info("Auftrag {} angelegt (Passwort-Link durch Admin, Konto {})", auftrag.getId(), kontoId);
        return sendeSofort(auftrag.getId());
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
     * Sendet eine Mail mit diesem Text zur Ansicht sofort an die Adresse, ohne Link (der Knopf fuehrt auf die
     * Homepage). Adresse und Anrede werden nach dem Versand geleert.
     */
    Ausgang sendeTestmailSofort(LinkText text, String adresse, Sprache sprache, String vorname) {
        MailTyp typ = switch (text) {
            case EINLADUNG -> MailTyp.TESTMAIL;
            case NEUER_LINK -> MailTyp.TESTMAIL_NEUER_LINK;
        };
        MailAuftrag auftrag = neueTransaktion.execute(status -> auftraege.save(
                MailAuftrag.testmail(typ, adresse, sprache, vorname, uhr.instant())));
        LOG.info("Auftrag {} angelegt (Testmail)", auftrag.getId());
        return sendeSofort(auftrag.getId());
    }

    /**
     * Gibt einen fehlgeschlagenen Auftrag eines Laufs als EINZEL wieder frei (eigene Transaktion). Er bleibt im
     * Lauf; Etappe, Pause und Reihenfolge des Laufs aendern sich nicht.
     *
     * @param version Stand des Auftrags beim Lesen; hat ihn inzwischen ein anderer Aufruf freigegeben, passiert nichts
     */
    void gibErneutFrei(long auftragId, long version, String vorname) {
        Integer frei = neueTransaktion.execute(status -> auftraege.gibErneutFrei(auftragId, version, vorname));
        if (frei != null && frei == 1) {
            LOG.info("Auftrag {} wird erneut gesendet", auftragId);
        }
    }

    /**
     * Versendet den Auftrag sofort. Ist gerade eine andere Mail an der Reihe oder hat ihn schon ein anderer
     * Aufruf, wartet dieser insgesamt hoechstens {@code app.versand.warten}. Danach ist der Ausgang
     * {@link Ausgang#OFFEN}: Den Rest macht der Scheduler.
     */
    public Ausgang sendeSofort(long auftragId) {
        // Echte Zeit statt der Uhr der Fachlogik: hier geht es um einen wartenden Browser.
        long ende = System.nanoTime() + eigenschaften.versand().warten().toNanos();
        boolean selbst = false;
        try {
            if (reihe.tryLock(ende - System.nanoTime(), TimeUnit.NANOSECONDS)) {
                try {
                    selbst = versendeInDerReihe(auftragId);
                } finally {
                    reihe.unlock();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return selbst ? ausgang(auftragId) : warteAufAusgang(auftragId, ende);
    }

    /**
     * Versendet, was jetzt hinausdarf: alle offenen EINZEL-Auftraege und die des Massenlaufs, bis dessen
     * Etappe voll oder das Tageskontingent erreicht ist. Jeder Auftrag wird einzeln neu ausgewaehlt, damit
     * ein neuer EINZEL-Auftrag vor den restlichen MASSE-Auftraegen drankommt.
     *
     * @return Anzahl bearbeiteter Auftraege (gesendet oder fehlgeschlagen)
     */
    public int sendeOffene() {
        int bearbeitet = 0;
        for (Optional<Long> id = naechsterAuftrag(); id.isPresent(); id = naechsterAuftrag()) {
            if (versende(id.get())) {
                bearbeitet++;
            }
        }
        return bearbeitet;
    }

    private Optional<Long> naechsterAuftrag() {
        return auftraege.offeneEinzelIds(Limit.of(1)).stream().findFirst().or(laeufe::naechsterAuftrag);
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
     * Fuer den Scheduler: wartet ohne Grenze, bis er an der Reihe ist.
     *
     * @return {@code false}, wenn ein anderer den Auftrag schon beansprucht hat
     */
    private boolean versende(long auftragId) {
        reihe.lock();
        try {
            return versendeInDerReihe(auftragId);
        } finally {
            reihe.unlock();
        }
    }

    private boolean versendeInDerReihe(long auftragId) {
        Integer beansprucht = neueTransaktion.execute(status -> auftraege.beanspruche(auftragId));
        if (beansprucht == null || beansprucht == 0) {
            return false;
        }
        try {
            neueTransaktion.executeWithoutResult(status -> sende(auftragId));
            LOG.info("Auftrag {} gesendet", auftragId);
        } catch (RuntimeException e) {
            String grund = Fehlergrund.text(e);
            neueTransaktion.executeWithoutResult(status ->
                    auftraege.findById(auftragId).ifPresent(a -> a.fehlgeschlagen(grund)));
            LOG.warn("Auftrag {} fehlgeschlagen: {}", auftragId, grund);
        }
        return true;
    }

    /**
     * Schritt 2: Token erzeugen (ausser bei Testmails), Auftrag als gesendet speichern, SMTP; ein Fehler
     * rollt alles zurueck.
     */
    private void sende(long auftragId) {
        MailAuftrag auftrag = auftraege.findById(auftragId)
                .orElseThrow(() -> new IllegalStateException("Auftrag verschwunden"));
        MimeMessage nachricht = nachricht(auftrag);
        auftrag.gesendet(uhr.instant());
        // Datenbankfehler vor dem Versand erkennen; danach kann nur noch SMTP scheitern.
        auftraege.flush();
        smtp.send(nachricht);
    }

    /** Ohne {@code default}: ein neuer {@link MailTyp} muss hier eine eigene Mail bekommen. */
    private MimeMessage nachricht(MailAuftrag auftrag) {
        return switch (auftrag.getTyp()) {
            case MAGIC_LINK -> {
                // In einem Lauf ist MAGIC_LINK die Einladung, auch erneut gesendet (EINZEL): nie eine zweite.
                NeuerLink link = links.erzeuge(auftrag.getKontoId(),
                        auftrag.getLaufId() == null ? LinkRegel.EINZELN : LinkRegel.ERSTER_LINK);
                yield linkMail(link.erster() ? LinkText.EINLADUNG : LinkText.NEUER_LINK, auftrag, link);
            }
            // Auch erneut gesendet gilt der Stand beim Start des Laufs: pro Lauf nie zwei Mails.
            case NEUER_LINK -> linkMail(LinkText.NEUER_LINK, auftrag, links.erzeuge(auftrag.getKontoId(),
                    LinkRegel.keinNeuererAls(laeufe.letzterLinkBeimStart(auftrag.getLaufId()))));
            case PASSWORT_VERGESSEN -> {
                NeuerLink link = links.erzeuge(auftrag.getKontoId(), LinkRegel.PASSWORT_VERGESSEN);
                yield nachricht(vorlagen.passwortVergessen(linkBasis + link.token(), link.sprache()),
                        link.email(), link.sprache());
            }
            case TESTMAIL -> testmail(LinkText.EINLADUNG, auftrag);
            case TESTMAIL_NEUER_LINK -> testmail(LinkText.NEUER_LINK, auftrag);
        };
    }

    private MimeMessage linkMail(LinkText text, MailAuftrag auftrag, NeuerLink link) {
        return nachricht(vorlagen.magicLink(text, auftrag.getAnrede(), linkBasis + link.token(), link.sprache()),
                link.email(), link.sprache());
    }

    private MimeMessage testmail(LinkText text, MailAuftrag auftrag) {
        return nachricht(vorlagen.magicLink(text, auftrag.getAnrede(), startseite, auftrag.getSprache()),
                auftrag.getEmpfaenger(), auftrag.getSprache());
    }

    private MimeMessage nachricht(MailVorlagen.Mail mail, String adresse, Sprache sprache) {
        MimeMessage nachricht = smtp.createMimeMessage();
        try {
            MimeMessageHelper helfer = new MimeMessageHelper(nachricht, true, StandardCharsets.UTF_8.name());
            helfer.setFrom(new InternetAddress(eigenschaften.mail().absender(), vorlagen.absenderName(sprache),
                    StandardCharsets.UTF_8.name()));
            helfer.setTo(adresse);
            helfer.setSubject(mail.betreff());
            helfer.setText(mail.text(), mail.html());
            // Kopfbild eingebettet (kein externes Bild); addInline erst nach setText.
            helfer.addInline(MailVorlagen.KOPFBILD_CID, MailVorlagen.KOPFBILD, "image/jpeg");
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new IllegalStateException("Mail konnte nicht aufgebaut werden", e);
        }
        return nachricht;
    }

    private Ausgang warteAufAusgang(long auftragId, long ende) {
        while (true) {
            Ausgang ausgang = ausgang(auftragId);
            if (ausgang != Ausgang.OFFEN) {
                return ausgang;
            }
            if (System.nanoTime() - ende >= 0) {
                LOG.warn("Auftrag {}: Ausgang nach {} noch offen", auftragId, eigenschaften.versand().warten());
                return Ausgang.OFFEN;
            }
            try {
                Thread.sleep(ABFRAGE_PAUSE);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return Ausgang.OFFEN;
            }
        }
    }

    private Ausgang ausgang(long auftragId) {
        return status(auftragId).map(status -> switch (status) {
            case GESENDET -> Ausgang.GESENDET;
            case FEHLGESCHLAGEN, ABGEBROCHEN -> Ausgang.FEHLGESCHLAGEN;
            case OFFEN, IN_VERSAND -> Ausgang.OFFEN;
        }).orElse(Ausgang.FEHLGESCHLAGEN);
    }

    private Optional<AuftragStatus> status(long auftragId) {
        return Optional.ofNullable(neueTransaktion.execute(s ->
                auftraege.findById(auftragId).map(MailAuftrag::getStatus).orElse(null)));
    }
}
