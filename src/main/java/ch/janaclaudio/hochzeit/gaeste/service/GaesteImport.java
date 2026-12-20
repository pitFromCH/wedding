package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.zugang.service.KontoVerwaltung;
import jakarta.validation.Validator;
import java.io.InputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gaesteliste aus {@code .xlsx} oder {@code .csv} importieren: {@link #pruefen} liest und prueft
 * die Datei ohne die Datenbank zu aendern (die Vorschau haelt der Aufrufer in der Session),
 * {@link #uebernehmen} legt die gueltigen Zeilen ueber {@link GaesteVerwaltung#erfassen} in einer
 * Transaktion an (Status „Nicht eingeladen“, keine Mail). Logs enthalten nur Zahlen.
 */
@Service
@PreAuthorize("hasRole('ADMINISTRATOR')")
public class GaesteImport {

    private static final Logger LOG = LoggerFactory.getLogger(GaesteImport.class);

    private final GaesteVerwaltung gaeste;
    private final KontoVerwaltung konten;
    private final Validator validator;

    GaesteImport(GaesteVerwaltung gaeste, KontoVerwaltung konten, Validator validator) {
        this.gaeste = gaeste;
        this.konten = konten;
        this.validator = validator;
    }

    /**
     * Liest und prueft die Datei; speichert nichts.
     *
     * @throws ImportUnlesbarException bei falscher Endung, leerer oder kaputter Datei oder fehlender Spalte
     * @throws ImportZuGrossException ueber 1 MB oder 500 Datenzeilen
     */
    public ImportVorschau pruefen(String dateiname, InputStream inhalt) {
        ImportVorschau vorschau = new ImportPruefung(validator, email -> konten.emailVergeben(email, null))
                .pruefen(dateiname, ImportDateiLeser.lesen(dateiname, inhalt));
        LOG.info("Import geprueft: {} Zeilen, {} uebernehmbar, {} mit Fehlern", vorschau.zeilen().size(),
                vorschau.anzahlGueltig(), vorschau.anzahlFehler());
        return vorschau;
    }

    /**
     * Legt alle gueltigen Zeilen an. Vor jeder Anlage wird die E-Mail erneut geprueft; inzwischen
     * vergebene Adressen werden uebersprungen (ohne Ausnahme, die die Transaktion als rollback-only
     * markieren wuerde).
     */
    @Transactional
    public ImportErgebnis uebernehmen(ImportVorschau vorschau) {
        int importiert = 0;
        int uebersprungen = (int) vorschau.anzahlFehler();
        for (ImportZeile zeile : vorschau.gueltigeZeilen()) {
            if (konten.emailVergeben(zeile.email(), null)) {
                uebersprungen++;
                continue;
            }
            gaeste.erfassen(zeile.daten());
            importiert++;
        }
        LOG.info("Import uebernommen: {} Gaeste angelegt, {} uebersprungen", importiert, uebersprungen);
        return new ImportErgebnis(importiert, uebersprungen);
    }
}
