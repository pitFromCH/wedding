package ch.janaclaudio.hochzeit.rueckmeldung.repository;

import ch.janaclaudio.hochzeit.common.Anlass;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import org.hibernate.annotations.MapKeyJdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Rueckmeldung eines Kontos (Bereich rueckmeldung): Zu- oder Absage pro Anlass, eine Personenzahl und eine Bemerkung
 * fuer alle Anlaesse. Hoechstens eine pro Konto; {@code @Version} fuer optimistisches Sperren.
 */
@Entity
@Table(name = "rueckmeldung")
public class Rueckmeldung {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "rueckmeldung_seq")
    @SequenceGenerator(name = "rueckmeldung_seq", sequenceName = "rueckmeldung_seq", allocationSize = 1)
    private Long id;

    @Column(name = "konto_id", nullable = false, unique = true)
    private long kontoId;

    // Schluessel als VARCHAR, nicht als natives ENUM (MariaDB): portabel und ohne Migration erweiterbar.
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "rueckmeldung_antwort", joinColumns = @JoinColumn(name = "rueckmeldung_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyJdbcTypeCode(SqlTypes.VARCHAR)
    @MapKeyColumn(name = "anlass", length = 30)
    @Column(name = "zusage", nullable = false)
    private Map<Anlass, Boolean> antworten = new EnumMap<>(Anlass.class);

    @Column(name = "personen")
    private Integer personen;

    @Column(name = "bemerkung", length = 500)
    private String bemerkung;

    @Column(name = "geaendert_am", nullable = false)
    private Instant geaendertAm;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Rueckmeldung() {
        // fuer JPA
    }

    public Rueckmeldung(long kontoId) {
        this.kontoId = kontoId;
    }

    /** Ersetzt die ganze Antwort. */
    public void ersetze(Map<Anlass, Boolean> neueAntworten, Integer neuePersonen, String neueBemerkung,
            Instant jetzt) {
        antworten.keySet().retainAll(neueAntworten.keySet());
        antworten.putAll(neueAntworten);
        this.personen = neuePersonen;
        this.bemerkung = neueBemerkung;
        this.geaendertAm = Objects.requireNonNull(jetzt, "jetzt");
    }

    public Long getId() {
        return id;
    }

    public long getKontoId() {
        return kontoId;
    }

    /** {@code true} Zusage, {@code false} Absage; ohne Eintrag gibt es zum Anlass keine Antwort. */
    public Map<Anlass, Boolean> getAntworten() {
        return Collections.unmodifiableMap(antworten);
    }

    /** Personen des Haushalts, {@code null} wenn alles abgesagt ist. */
    public Integer getPersonen() {
        return personen;
    }

    public String getBemerkung() {
        return bemerkung;
    }

    public Instant getGeaendertAm() {
        return geaendertAm;
    }

    public long getVersion() {
        return version;
    }
}
