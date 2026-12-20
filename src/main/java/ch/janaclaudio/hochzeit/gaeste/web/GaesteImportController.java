package ch.janaclaudio.hochzeit.gaeste.web;

import ch.janaclaudio.hochzeit.common.UploadGrenzeFilter;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteImport;
import ch.janaclaudio.hochzeit.gaeste.service.ImportErgebnis;
import ch.janaclaudio.hochzeit.gaeste.service.ImportUnlesbarException;
import ch.janaclaudio.hochzeit.gaeste.service.ImportVorschau;
import ch.janaclaudio.hochzeit.gaeste.service.ImportZuGrossException;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Gaeste-Import in drei Schritten: (1) Datei hochladen, (2) Vorschau aus der HTTP-Session, (3)
 * gueltige Zeilen uebernehmen. Vor Schritt 3 wird nichts gespeichert. Aufrufe von Schritt 1 (auch
 * „Zurueck“) verwerfen eine vorhandene Vorschau; ohne Vorschau fuehren Vorschau und Uebernehmen
 * zurueck zu Schritt 1. Fachlogik in {@link GaesteImport}.
 */
@Controller
@RequestMapping(GaesteImportController.PFAD)
class GaesteImportController {

    static final String PFAD = ListenLinks.PFAD + "/import";
    static final String SCHRITT_1 = "gaeste/import";
    static final String VORSCHAU = "gaeste/import-vorschau";
    /** Session-Attribut mit der {@link ImportVorschau}. */
    static final String SESSION_VORSCHAU = GaesteImportController.class.getName() + ".vorschau";
    static final String FILTER_FEHLER = "fehler";

    private static final Logger LOG = LoggerFactory.getLogger(GaesteImportController.class);
    private static final String ZU_SCHRITT_1 = "redirect:" + PFAD;

    private final GaesteImport importer;
    private final MessageSource texte;

    GaesteImportController(GaesteImport importer, MessageSource texte) {
        this.importer = importer;
        this.texte = texte;
    }

    /** Schritt 1; nach einem Upload ueber der Multipart-Grenze ({@link UploadGrenzeFilter}) mit Grenzen-Meldung. */
    @GetMapping
    String schritt1(HttpSession session, Model model, Locale locale) {
        session.removeAttribute(SESSION_VORSCHAU);
        if (Boolean.TRUE.equals(model.getAttribute(UploadGrenzeFilter.FLASH_ZU_GROSS))) {
            model.addAttribute("fehler", texte.getMessage("admin.gaeste.import.fehler.zu-gross", null, locale));
        }
        return SCHRITT_1;
    }

    @PostMapping
    String hochladen(@RequestParam(name = "datei", required = false) MultipartFile datei, HttpSession session,
            RedirectAttributes flash, Locale locale) {
        session.removeAttribute(SESSION_VORSCHAU);
        if (datei == null || datei.isEmpty()) {
            return fehler(flash, "admin.gaeste.import.fehler.unlesbar", locale);
        }
        try (InputStream inhalt = datei.getInputStream()) {
            ImportVorschau vorschau = importer.pruefen(datei.getOriginalFilename(), inhalt);
            session.setAttribute(SESSION_VORSCHAU, vorschau);
            return "redirect:" + PFAD + "/vorschau";
        } catch (ImportZuGrossException e) {
            LOG.info("Import abgelehnt: {}", e.getMessage());
            return fehler(flash, "admin.gaeste.import.fehler.zu-gross", locale);
        } catch (ImportUnlesbarException | IOException e) {
            LOG.info("Import abgelehnt: {}", e.getMessage());
            return fehler(flash, "admin.gaeste.import.fehler.unlesbar", locale);
        }
    }

    @GetMapping("/vorschau")
    String vorschau(@RequestParam(required = false) String filter, HttpSession session, Model model) {
        if (!(session.getAttribute(SESSION_VORSCHAU) instanceof ImportVorschau vorschau)) {
            return ZU_SCHRITT_1;
        }
        boolean nurFehler = FILTER_FEHLER.equals(filter);
        model.addAttribute("vorschau", vorschau);
        model.addAttribute("nurFehler", nurFehler);
        model.addAttribute("zeilen", nurFehler ? vorschau.fehlerZeilen() : vorschau.zeilen());
        return VORSCHAU;
    }

    @PostMapping("/uebernehmen")
    String uebernehmen(HttpSession session, RedirectAttributes flash, Locale locale) {
        if (!(session.getAttribute(SESSION_VORSCHAU) instanceof ImportVorschau vorschau)) {
            return ZU_SCHRITT_1;
        }
        // Vorher entfernen: Ein zweiter, paralleler POST (Doppelklick) findet so keine Vorschau mehr.
        session.removeAttribute(SESSION_VORSCHAU);
        ImportErgebnis ergebnis = importer.uebernehmen(vorschau);
        flash.addFlashAttribute("meldung", texte.getMessage("admin.gaeste.import.erledigt",
                new Object[] {ergebnis.importiert(), ergebnis.uebersprungen()}, locale));
        return "redirect:" + ListenLinks.PFAD;
    }

    private String fehler(RedirectAttributes flash, String schluessel, Locale locale) {
        flash.addFlashAttribute("fehler", texte.getMessage(schluessel, null, locale));
        return ZU_SCHRITT_1;
    }
}
