package ch.janaclaudio.hochzeit.gaeste.web;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GastAnsicht;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.EnumSet;
import java.util.Set;

/**
 * Formular „Gast erfassen/bearbeiten“ mit Bean Validation. Bewusst eine Klasse mit Settern statt
 * eines Records: Feldbindung ({@code th:field}) und Typfehler (z. B. unbekannte Sprache) bleiben
 * so als Feldfehler mit den Eingaben erhalten. Texte werden beim Binden getrimmt.
 */
public class GastFormular {

    @NotBlank(message = "{admin.gaeste.fehler.name}")
    @Size(max = 100, message = "{admin.gaeste.fehler.zu-lang}")
    private String name;

    @NotBlank(message = "{admin.gaeste.fehler.vorname}")
    @Size(max = 100, message = "{admin.gaeste.fehler.zu-lang}")
    private String vorname;

    @NotBlank(message = "{admin.gaeste.fehler.email.leer}")
    @Email(message = "{admin.gaeste.fehler.email.ungueltig}")
    @Size(max = 254, message = "{admin.gaeste.fehler.zu-lang}")
    private String email;

    @NotEmpty(message = "{admin.gaeste.fehler.rollen}")
    private Set<Rolle> rollen = EnumSet.noneOf(Rolle.class);

    @NotNull(message = "{admin.gaeste.fehler.sprache}")
    private Sprache sprache = Sprache.STANDARD;

    /** Bestaetigung „Ja, voller Zugriff auf alles“ fuer die Vergabe von ADMINISTRATOR. */
    private boolean adminBestaetigt;

    /** Nur beim Bearbeiten: Versionen beim Laden des Formulars. */
    private Long haushaltVersion;
    private Long kontoVersion;

    static GastFormular aus(GastAnsicht gast) {
        GastFormular formular = new GastFormular();
        formular.name = gast.name();
        formular.vorname = gast.vorname();
        formular.email = gast.email();
        formular.rollen = gast.rollen().isEmpty() ? EnumSet.noneOf(Rolle.class) : EnumSet.copyOf(gast.rollen());
        formular.sprache = gast.sprache();
        formular.haushaltVersion = gast.haushaltVersion();
        formular.kontoVersion = gast.kontoVersion();
        return formular;
    }

    GastDaten daten() {
        return new GastDaten(name, vorname, email, rollen, sprache);
    }

    /** „Vorname Name“ fuer Meldungen. */
    String anzeigename() {
        return vorname + " " + name;
    }

    private static String getrimmt(String wert) {
        return wert == null ? null : wert.strip();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = getrimmt(name);
    }

    public String getVorname() {
        return vorname;
    }

    public void setVorname(String vorname) {
        this.vorname = getrimmt(vorname);
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = getrimmt(email);
    }

    public Set<Rolle> getRollen() {
        return rollen;
    }

    public void setRollen(Set<Rolle> rollen) {
        this.rollen = rollen == null || rollen.isEmpty() ? EnumSet.noneOf(Rolle.class) : EnumSet.copyOf(rollen);
    }

    public Sprache getSprache() {
        return sprache;
    }

    public void setSprache(Sprache sprache) {
        this.sprache = sprache;
    }

    public boolean isAdminBestaetigt() {
        return adminBestaetigt;
    }

    public void setAdminBestaetigt(boolean adminBestaetigt) {
        this.adminBestaetigt = adminBestaetigt;
    }

    public Long getHaushaltVersion() {
        return haushaltVersion;
    }

    public void setHaushaltVersion(Long haushaltVersion) {
        this.haushaltVersion = haushaltVersion;
    }

    public Long getKontoVersion() {
        return kontoVersion;
    }

    public void setKontoVersion(Long kontoVersion) {
        this.kontoVersion = kontoVersion;
    }
}
