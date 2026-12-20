package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Sprache;
import java.io.Serializable;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Vorschau eines Imports: alle Zeilen mit ihren Fehlern. Liegt nur in der HTTP-Session; die
 * Datenbank bleibt bis zum Uebernehmen unberuehrt.
 *
 * @param dateiname Name der hochgeladenen Datei (nur zur Anzeige)
 * @param zeilen alle nicht leeren Zeilen in Dateireihenfolge
 */
public record ImportVorschau(String dateiname, List<ImportZeile> zeilen) implements Serializable {

    public ImportVorschau {
        zeilen = List.copyOf(zeilen);
    }

    /** Anzahl uebernehmbarer Zeilen. */
    public long anzahlGueltig() {
        return zeilen.stream().filter(ImportZeile::gueltig).count();
    }

    /** Anzahl Zeilen mit mindestens einem Fehler. */
    public long anzahlFehler() {
        return zeilen.size() - anzahlGueltig();
    }

    public List<ImportZeile> gueltigeZeilen() {
        return zeilen.stream().filter(ImportZeile::gueltig).toList();
    }

    public List<ImportZeile> fehlerZeilen() {
        return zeilen.stream().filter(z -> !z.gueltig()).toList();
    }

    /** Anzahl gueltiger Zeilen je Sprache, alle Sprachen in fester Reihenfolge (auch 0). */
    public Map<Sprache, Long> anzahlProSprache() {
        Map<Sprache, Long> anzahl = new EnumMap<>(Sprache.class);
        for (Sprache sprache : Sprache.values()) {
            anzahl.put(sprache, 0L);
        }
        gueltigeZeilen().forEach(z -> anzahl.merge(z.sprache(), 1L, Long::sum));
        return anzahl;
    }

    @Override
    public String toString() {
        return "ImportVorschau[zeilen=" + zeilen.size() + ", gueltig=" + anzahlGueltig() + "]";
    }
}
