package ch.janaclaudio.hochzeit.gaeste.web;

import ch.janaclaudio.hochzeit.gaeste.service.SammelAuswahl;
import ch.janaclaudio.hochzeit.gaeste.service.Sammelversand;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * „Neue Links senden“ (Story 3.8); Ablauf im {@link SammelversandController}. Mit {@code ?lauf=} nur an die nicht
 * erreichten Empfaenger dieses Laufs.
 */
@Controller
@RequestMapping(SammelLinks.NEUE_LINKS)
class NeueLinksController extends SammelversandController {

    /** Lauf-IDs beginnen bei 1: keine lesbare Kennung ist wie eine unbekannte. */
    private static final long UNBEKANNT = -1;

    NeueLinksController(Sammelversand sammelversand, MessageSource texte) {
        super(sammelversand, texte, SammelAuswahl.NEUE_LINKS);
    }

    @Override
    SammelAuswahl auswahl(String lauf) {
        return lauf == null ? SammelAuswahl.NEUE_LINKS : SammelAuswahl.nachsenden(id(lauf));
    }

    private static long id(String lauf) {
        try {
            return Long.parseLong(lauf);
        } catch (NumberFormatException e) {
            return UNBEKANNT;
        }
    }
}
