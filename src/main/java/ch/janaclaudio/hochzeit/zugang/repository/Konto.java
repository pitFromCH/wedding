package ch.janaclaudio.hochzeit.zugang.repository;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OptimisticLock;
import org.hibernate.type.SqlTypes;

/**
 * Konto (Bereich zugang): E-Mail-Adresse, optionaler Passwort-Hash, Rollen, Profilsprache
 * (Sprache aller spaeteren Mails), Sperre, Fehlversuchszaehler und Wartezeit. Die E-Mail wird
 * immer normalisiert ({@link #normalisiereEmail(String)}) gespeichert. {@code @Version} fuer
 * optimistisches Sperren; Fehlversuche und Wartezeit erhoehen die Version nicht. Darum schreibt
 * {@code @DynamicUpdate} nur geaenderte Spalten: Ein veralteter Stand ueberschreibt sie nicht.
 */
@Entity
@DynamicUpdate
@Table(name = "konto")
public class Konto {

    /** Fehlversuche in Folge, mit denen die Wartezeit beginnt. */
    static final int FEHLVERSUCHE_BIS_WARTEZEIT = 3;
    /** Fehlversuche in Folge, mit denen das Konto gesperrt wird. */
    static final int FEHLVERSUCHE_BIS_SPERRE = 5;
    static final Duration WARTEZEIT = Duration.ofMinutes(5);

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "konto_seq")
    @SequenceGenerator(name = "konto_seq", sequenceName = "konto_seq", allocationSize = 1)
    private Long id;

    @Column(name = "email", nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "passwort_hash")
    private String passwortHash;

    @Column(name = "erstellt_am", nullable = false)
    private Instant erstelltAm;

    // Als VARCHAR, nicht als natives ENUM (MariaDB): portabel und ohne Migration erweiterbar.
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "konto_rolle", joinColumns = @JoinColumn(name = "konto_id"))
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "rolle", nullable = false, length = 30)
    private Set<Rolle> rollen = EnumSet.noneOf(Rolle.class);

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "sprache", nullable = false, length = 2)
    private Sprache sprache;

    @Column(name = "gesperrt", nullable = false)
    private boolean gesperrt;

    /** Fehlgeschlagene Login-Versuche in Folge. */
    @OptimisticLock(excluded = true)
    @Column(name = "fehlversuche", nullable = false)
    private int fehlversuche;

    /** Ende der Wartezeit nach zu vielen Fehlversuchen, {@code null} ohne Wartezeit. */
    @OptimisticLock(excluded = true)
    @Column(name = "wartezeit_bis")
    private Instant wartezeitBis;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Konto() {
        // fuer JPA
    }

    public Konto(String email, String passwortHash, Set<Rolle> rollen, Sprache sprache, Instant erstelltAm) {
        this.email = normalisiereEmail(Objects.requireNonNull(email, "email"));
        this.passwortHash = passwortHash;
        this.rollen = kopie(rollen);
        this.sprache = Objects.requireNonNull(sprache, "sprache");
        this.erstelltAm = Objects.requireNonNull(erstelltAm, "erstelltAm");
    }

    /** Getrimmt und klein geschrieben (Locale.ROOT); {@code null} bleibt {@code null}. */
    public static String normalisiereEmail(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswortHash() {
        return passwortHash;
    }

    public Instant getErstelltAm() {
        return erstelltAm;
    }

    public Set<Rolle> getRollen() {
        return Collections.unmodifiableSet(rollen);
    }

    public Sprache getSprache() {
        return sprache;
    }

    public long getVersion() {
        return version;
    }

    public boolean isGesperrt() {
        return gesperrt;
    }

    public int getFehlversuche() {
        return fehlversuche;
    }

    public Instant getWartezeitBis() {
        return wartezeitBis;
    }

    /** Ob jetzt ein Login moeglich ist; die Sperre geht der Wartezeit vor. */
    public LoginStand loginStand(Instant jetzt) {
        if (gesperrt) {
            return LoginStand.GESPERRT;
        }
        return wartezeitBis != null && jetzt.isBefore(wartezeitBis) ? LoginStand.WARTEZEIT : LoginStand.OFFEN;
    }

    /**
     * Zaehlt einen Fehlversuch: Mit dem dritten in Folge beginnt die Wartezeit, mit dem fuenften
     * wird das Konto gesperrt. Ein nicht sperrbares Konto (Admin-Konto aus der Konfiguration)
     * beginnt stattdessen ab dem dritten mit jedem weiteren eine neue Wartezeit. Waehrend
     * Wartezeit oder Sperre aendert sich nichts.
     *
     * @return Stand danach
     */
    public LoginStand fehlversuch(Instant jetzt, boolean sperrbar) {
        LoginStand vorher = loginStand(jetzt);
        if (vorher != LoginStand.OFFEN) {
            return vorher;
        }
        fehlversuche++;
        wartezeitBis = null;
        if (sperrbar && fehlversuche >= FEHLVERSUCHE_BIS_SPERRE) {
            sperren();
        } else if (fehlversuche == FEHLVERSUCHE_BIS_WARTEZEIT
                || !sperrbar && fehlversuche > FEHLVERSUCHE_BIS_WARTEZEIT) {
            wartezeitBis = jetzt.plus(WARTEZEIT);
        }
        return loginStand(jetzt);
    }

    /** Setzt Zaehler und Wartezeit auf null (idempotent); eine Sperre bleibt. */
    public void fehlversucheZuruecksetzen() {
        this.fehlversuche = 0;
        this.wartezeitBis = null;
    }

    /** Sperrt das Konto (idempotent). */
    public void sperren() {
        this.gesperrt = true;
    }

    /** Hebt die Sperre auf und setzt Fehlversuchszaehler und Wartezeit auf null (idempotent). */
    public void reaktivieren() {
        this.gesperrt = false;
        fehlversucheZuruecksetzen();
    }

    /** Neue E-Mail, normalisiert gespeichert. */
    public void aendereEmail(String neueEmail) {
        this.email = normalisiereEmail(Objects.requireNonNull(neueEmail, "email"));
    }

    /** Ersetzt die Rollen. */
    public void aendereRollen(Set<Rolle> neueRollen) {
        Set<Rolle> kopie = kopie(neueRollen);
        if (!kopie.equals(rollen)) {
            rollen.clear();
            rollen.addAll(kopie);
        }
    }

    /**
     * Setzt den (bereits gehashten) Passwort-Hash mit Praefix, z. B. {@code {bcrypt}...}, und
     * beginnt bei den Fehlversuchen neu.
     */
    public void setzePasswort(String hash) {
        this.passwortHash = Objects.requireNonNull(hash, "hash");
        fehlversucheZuruecksetzen();
    }

    public void aendereSprache(Sprache neueSprache) {
        this.sprache = Objects.requireNonNull(neueSprache, "sprache");
    }

    private static Set<Rolle> kopie(Set<Rolle> rollen) {
        return rollen.isEmpty() ? EnumSet.noneOf(Rolle.class) : EnumSet.copyOf(rollen);
    }
}
