package ch.janaclaudio.hochzeit.gaeste.service;

import java.io.Serializable;
import java.util.List;

/**
 * Ein Grund, warum eine Import-Zeile nicht uebernommen wird. Der Text kommt ueber
 * {@code admin.properties}: {@link #schluessel()} mit {@link #argumente()} (als Text, damit
 * Zeilennummern nicht als Zahl mit Tausendertrennzeichen erscheinen).
 */
public record ImportFehler(String schluessel, List<String> argumente) implements Serializable {

    static final String PRAEFIX = "admin.gaeste.import.grund.";

    public ImportFehler {
        argumente = List.copyOf(argumente);
    }

    static ImportFehler von(String grund, String... argumente) {
        return new ImportFehler(PRAEFIX + grund, List.of(argumente));
    }

    /** Argumente fuer {@code MessageSource} bzw. {@code #{...}} in Thymeleaf. */
    public Object[] argumenteAlsArray() {
        return argumente.toArray();
    }
}
