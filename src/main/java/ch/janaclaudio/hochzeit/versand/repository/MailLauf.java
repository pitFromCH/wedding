package ch.janaclaudio.hochzeit.versand.repository;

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
 * Ein Massenlauf (Bereich versand): Etappengroesse beim Start, freigegebene Etappe und Pause. Wie viele
 * Mails gesendet sind, steht nur in den Auftraegen ({@code lauf_id}). {@code aktiv} ist TRUE oder NULL;
 * der eindeutige Schluessel darauf erlaubt hoechstens einen laufenden Lauf.
 */
@Entity
@Table(name = "mail_lauf")
public class MailLauf {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "mail_lauf_seq")
    @SequenceGenerator(name = "mail_lauf_seq", sequenceName = "mail_lauf_seq", allocationSize = 1)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "typ", nullable = false, length = 30, updatable = false)
    private LaufTyp typ;

    @Column(name = "gestartet_am", nullable = false, updatable = false)
    private Instant gestartetAm;

    @Column(name = "anzahl", nullable = false, updatable = false)
    private int anzahl;

    @Column(name = "etappengroesse", nullable = false, updatable = false)
    private int etappengroesse;

    @Column(name = "etappe", nullable = false)
    private int etappe;

    @Column(name = "naechste_etappe_ab")
    private Instant naechsteEtappeAb;

    @Column(name = "beendet_am")
    private Instant beendetAm;

    @Column(name = "letzter_link", updatable = false)
    private Long letzterLink;

    @Column(name = "aktiv", unique = true)
    private Boolean aktiv;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected MailLauf() {
        // fuer JPA
    }

    /**
     * Neuer laufender Lauf, die erste Etappe ist freigegeben.
     *
     * @param letzterLink Nummer des neuesten Links beim Start, 0 ohne Links
     */
    public MailLauf(LaufTyp typ, int anzahl, int etappengroesse, Instant gestartetAm, long letzterLink) {
        if (anzahl < 1 || etappengroesse < 1) {
            throw new IllegalArgumentException("Ein Lauf braucht mindestens einen Empfaenger und Etappen ab 1");
        }
        this.typ = Objects.requireNonNull(typ, "typ");
        this.gestartetAm = Objects.requireNonNull(gestartetAm, "gestartetAm");
        this.anzahl = anzahl;
        this.etappengroesse = etappengroesse;
        this.etappe = 1;
        this.letzterLink = letzterLink;
        this.aktiv = Boolean.TRUE;
    }

    /** Die freigegebene Etappe ist fertig; die naechste startet fruehestens zum Zeitpunkt. */
    public void pausiereBis(Instant zeitpunkt) {
        this.naechsteEtappeAb = Objects.requireNonNull(zeitpunkt, "zeitpunkt");
    }

    /** Gibt die Etappe frei und beendet die Pause. */
    public void starteEtappe(int nummer) {
        this.etappe = nummer;
        this.naechsteEtappeAb = null;
    }

    /** Alle Auftraege sind verarbeitet oder abgebrochen; ein neuer Lauf darf starten. */
    public void beenden(Instant zeitpunkt) {
        this.beendetAm = Objects.requireNonNull(zeitpunkt, "zeitpunkt");
        this.naechsteEtappeAb = null;
        this.aktiv = null;
    }

    public Long getId() {
        return id;
    }

    public LaufTyp getTyp() {
        return typ;
    }

    public Instant getGestartetAm() {
        return gestartetAm;
    }

    public int getAnzahl() {
        return anzahl;
    }

    public int getEtappengroesse() {
        return etappengroesse;
    }

    /** Zuletzt freigegebene Etappe, ab 1. */
    public int getEtappe() {
        return etappe;
    }

    /** Fruehester Start der naechsten Etappe, {@code null} ohne Pause. */
    public Instant getNaechsteEtappeAb() {
        return naechsteEtappeAb;
    }

    public Instant getBeendetAm() {
        return beendetAm;
    }

    /** Nummer des neuesten Links beim Start; {@code null} nur bei Einladungslaeufen von vor Story 3.8. */
    public Long getLetzterLink() {
        return letzterLink;
    }

    public boolean laeuft() {
        return aktiv != null;
    }
}
