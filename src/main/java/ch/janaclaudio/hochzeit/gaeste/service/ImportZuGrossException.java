package ch.janaclaudio.hochzeit.gaeste.service;

/** Die Import-Datei ist groesser als {@value ImportDateiLeser#MAX_BYTES} Bytes oder hat zu viele Datenzeilen. */
public class ImportZuGrossException extends RuntimeException {

    public ImportZuGrossException(String grund) {
        super(grund);
    }
}
