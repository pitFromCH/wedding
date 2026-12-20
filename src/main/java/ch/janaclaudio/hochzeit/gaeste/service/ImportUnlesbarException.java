package ch.janaclaudio.hochzeit.gaeste.service;

/**
 * Die Import-Datei laesst sich nicht lesen: falsche Endung, leer, kaputt oder ohne Pflichtspalte.
 * Die Meldung ist technisch und enthaelt keine Inhalte der Datei.
 */
public class ImportUnlesbarException extends RuntimeException {

    public ImportUnlesbarException(String grund) {
        super(grund);
    }

    public ImportUnlesbarException(String grund, Throwable ursache) {
        super(grund, ursache);
    }
}
