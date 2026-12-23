package ch.janaclaudio.hochzeit.versand.repository;

import ch.janaclaudio.hochzeit.common.Sprache;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Ein Auftrag der Versand-Outbox (Bereich versand). Ein Magic-Link-Auftrag traegt nur Typ,
 * {@code kontoId} und die Anrede (Vorname), nie Token, Link oder Adresse; „Passwort vergessen“ hat keine
 * Anrede. Nur eine Testmail (ohne Konto) traegt Adresse und Sprache. Nach dem Versand werden Adresse, Anrede
 * und Inhalt geleert. Den Wechsel {@code OFFEN -> IN_VERSAND} macht nur
 * {@link MailAuftragRepository#beanspruche(long)} (bedingtes UPDATE, nie doppelt), {@code FEHLGESCHLAGEN
 * -> OFFEN} ebenso {@link MailAuftragRepository#gibErneutFrei}. Ein erneut gesendeter Auftrag bleibt in seinem
 * Lauf, wird aber {@code EINZEL} und zaehlt damit nicht mehr zur Reihe des Laufs.
 */
@Entity
@Table(name = "mail_auftrag")
public class MailAuftrag {

    /** Laenge der Spalte {@code fehler}. */
    public static final int FEHLER_LAENGE = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "mail_auftrag_seq")
    @SequenceGenerator(name = "mail_auftrag_seq", sequenceName = "mail_auftrag_seq", allocationSize = 1)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "typ", nullable = false, length = 30)
    private MailTyp typ;

    @Column(name = "lauf_id")
    private Long laufId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "prioritaet", nullable = false, length = 10)
    private Prioritaet prioritaet;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 20)
    private AuftragStatus status;

    @Column(name = "konto_id")
    private Long kontoId;

    @Column(name = "empfaenger", length = 254)
    private String empfaenger;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "sprache", length = 2)
    private Sprache sprache;

    @Column(name = "anrede", length = 100)
    private String anrede;

    @Column(name = "inhalt", length = 4000)
    private String inhalt;

    @Column(name = "fehler", length = FEHLER_LAENGE)
    private String fehler;

    @Column(name = "erstellt_am", nullable = false, updatable = false)
    private Instant erstelltAm;

    @Column(name = "gesendet_am")
    private Instant gesendetAm;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected MailAuftrag() {
        // fuer JPA
    }

    private MailAuftrag(MailTyp typ, Prioritaet prioritaet, Long laufId, Instant erstelltAm) {
        this.typ = Objects.requireNonNull(typ, "typ");
        this.prioritaet = Objects.requireNonNull(prioritaet, "prioritaet");
        this.laufId = laufId;
        this.status = AuftragStatus.OFFEN;
        this.erstelltAm = Objects.requireNonNull(erstelltAm, "erstelltAm");
    }

    /** Offener Magic-Link-Auftrag fuer das Konto, Anrede mit dem Vornamen. */
    public static MailAuftrag magicLink(long kontoId, String vorname, Prioritaet prioritaet, Long laufId,
            Instant erstelltAm) {
        MailAuftrag auftrag = new MailAuftrag(MailTyp.MAGIC_LINK, prioritaet, laufId, erstelltAm);
        auftrag.kontoId = kontoId;
        auftrag.anrede = Objects.requireNonNull(vorname, "vorname");
        return auftrag;
    }

    /** Offener MASSE-Auftrag „Neuer Link“ eines Laufs, Anrede mit dem Vornamen. */
    public static MailAuftrag neuerLink(long kontoId, String vorname, long laufId, Instant erstelltAm) {
        MailAuftrag auftrag = new MailAuftrag(MailTyp.NEUER_LINK, Prioritaet.MASSE, laufId, erstelltAm);
        auftrag.kontoId = kontoId;
        auftrag.anrede = Objects.requireNonNull(vorname, "vorname");
        return auftrag;
    }

    /** Offener EINZEL-Auftrag „Passwort vergessen“ fuer das Konto, ohne Anrede. */
    public static MailAuftrag passwortVergessen(long kontoId, Instant erstelltAm) {
        MailAuftrag auftrag = new MailAuftrag(MailTyp.PASSWORT_VERGESSEN, Prioritaet.EINZEL, null, erstelltAm);
        auftrag.kontoId = kontoId;
        return auftrag;
    }

    /** Offener EINZEL-Auftrag fuer eine Testmail ({@link MailTyp#testmail()}) an die Adresse, ohne Konto. */
    public static MailAuftrag testmail(MailTyp typ, String empfaenger, Sprache sprache, String vorname,
            Instant erstelltAm) {
        if (!typ.testmail()) {
            throw new IllegalArgumentException("Keine Testmail: " + typ);
        }
        MailAuftrag auftrag = new MailAuftrag(typ, Prioritaet.EINZEL, null, erstelltAm);
        auftrag.empfaenger = Objects.requireNonNull(empfaenger, "empfaenger");
        auftrag.sprache = Objects.requireNonNull(sprache, "sprache");
        auftrag.anrede = Objects.requireNonNull(vorname, "vorname");
        return auftrag;
    }

    /** Versendet: Status GESENDET, Adresse, Anrede und Inhalt geleert. */
    public void gesendet(Instant zeitpunkt) {
        this.status = AuftragStatus.GESENDET;
        this.gesendetAm = Objects.requireNonNull(zeitpunkt, "zeitpunkt");
        this.empfaenger = null;
        this.anrede = null;
        this.inhalt = null;
        this.fehler = null;
    }

    /** Geht nicht mehr hinaus: Status ABGEBROCHEN, Anrede geleert. Nur fuer gesperrte offene Auftraege. */
    public void abbrechen() {
        if (status != AuftragStatus.OFFEN) {
            throw new IllegalStateException("Nur offene Auftraege lassen sich abbrechen, ist " + status);
        }
        this.status = AuftragStatus.ABGEBROCHEN;
        this.anrede = null;
    }

    /**
     * Fehlgeschlagen mit kurzem Grund (ohne Adresse oder Token), auf die Spaltenlaenge gekuerzt. Eine Testmail
     * wird nie erneut gesendet: Adresse und Anrede werden geleert.
     */
    public void fehlgeschlagen(String grund) {
        this.status = AuftragStatus.FEHLGESCHLAGEN;
        this.fehler = grund == null || grund.length() <= FEHLER_LAENGE ? grund : grund.substring(0, FEHLER_LAENGE);
        if (typ.testmail()) {
            this.empfaenger = null;
            this.anrede = null;
        }
    }

    public Long getId() {
        return id;
    }

    public MailTyp getTyp() {
        return typ;
    }

    public Long getLaufId() {
        return laufId;
    }

    public Prioritaet getPrioritaet() {
        return prioritaet;
    }

    public AuftragStatus getStatus() {
        return status;
    }

    public Long getKontoId() {
        return kontoId;
    }

    public String getEmpfaenger() {
        return empfaenger;
    }

    public Sprache getSprache() {
        return sprache;
    }

    public String getAnrede() {
        return anrede;
    }

    public String getInhalt() {
        return inhalt;
    }

    public String getFehler() {
        return fehler;
    }

    public Instant getErstelltAm() {
        return erstelltAm;
    }

    public Instant getGesendetAm() {
        return gesendetAm;
    }

    public long getVersion() {
        return version;
    }
}
