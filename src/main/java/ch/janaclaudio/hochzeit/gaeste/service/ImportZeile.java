package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import java.io.Serializable;
import java.util.EnumSet;
import java.util.List;

/**
 * Eine gepruefte Zeile der Import-Datei (Vorschau, liegt in der HTTP-Session).
 *
 * @param zeile Zeilennummer wie in der Datei (Kopfzeile = 1)
 * @param name getrimmt, leer wenn die Zelle leer ist
 * @param vorname getrimmt
 * @param email getrimmt, wie in der Datei geschrieben
 * @param rollenText Rollen wie in der Datei (fuer die Anzeige bei Fehlern)
 * @param rollen erkannte Rollen in Anzeigereihenfolge
 * @param spracheText Sprache wie in der Datei
 * @param sprache erkannte Sprache, {@code null} wenn ungueltig
 * @param fehler alle Gruende, leer bei einer gueltigen Zeile
 */
public record ImportZeile(int zeile, String name, String vorname, String email, String rollenText,
        List<Rolle> rollen, String spracheText, Sprache sprache, List<ImportFehler> fehler) implements Serializable {

    public ImportZeile {
        rollen = List.copyOf(rollen);
        fehler = List.copyOf(fehler);
    }

    public boolean gueltig() {
        return fehler.isEmpty();
    }

    /** Daten fuer {@link GaesteVerwaltung#erfassen(GastDaten)}; nur fuer gueltige Zeilen. */
    GastDaten daten() {
        if (!gueltig()) {
            throw new IllegalStateException("Zeile " + zeile + " ist ungueltig");
        }
        return new GastDaten(name, vorname, email, EnumSet.copyOf(rollen), sprache);
    }

    @Override
    public String toString() {
        return "ImportZeile[zeile=" + zeile + ", name=***, vorname=***, email=***, rollen=" + rollen + ", sprache="
                + sprache + ", fehler=" + fehler.stream().map(ImportFehler::schluessel).toList() + "]";
    }
}
