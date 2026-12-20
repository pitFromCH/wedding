package ch.janaclaudio.hochzeit.gaeste.repository;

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
 * Haushalt (Bereich gaeste): ein Gast mit Name, Vorname und Einladungsstatus. Gehoert zu genau
 * einem Konto aus zugang, referenziert nur dessen ID ({@code konto_id}).
 */
@Entity
@Table(name = "haushalt")
public class Haushalt {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "haushalt_seq")
    @SequenceGenerator(name = "haushalt_seq", sequenceName = "haushalt_seq", allocationSize = 1)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "vorname", nullable = false, length = 100)
    private String vorname;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "einladungsstatus", nullable = false, length = 30)
    private Einladungsstatus einladungsstatus;

    @Column(name = "konto_id", nullable = false, unique = true, updatable = false)
    private Long kontoId;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "erstellt_am", nullable = false, updatable = false)
    private Instant erstelltAm;

    protected Haushalt() {
        // fuer JPA
    }

    public Haushalt(String name, String vorname, long kontoId, Instant erstelltAm) {
        aendereNamen(name, vorname);
        this.kontoId = kontoId;
        this.einladungsstatus = Einladungsstatus.NICHT_EINGELADEN;
        this.erstelltAm = Objects.requireNonNull(erstelltAm, "erstelltAm");
    }

    public void aendereNamen(String neuerName, String neuerVorname) {
        this.name = Objects.requireNonNull(neuerName, "name");
        this.vorname = Objects.requireNonNull(neuerVorname, "vorname");
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getVorname() {
        return vorname;
    }

    public Einladungsstatus getEinladungsstatus() {
        return einladungsstatus;
    }

    public long getKontoId() {
        return kontoId;
    }

    public long getVersion() {
        return version;
    }

    public Instant getErstelltAm() {
        return erstelltAm;
    }
}
