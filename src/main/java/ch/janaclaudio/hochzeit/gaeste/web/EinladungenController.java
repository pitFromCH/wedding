package ch.janaclaudio.hochzeit.gaeste.web;

import ch.janaclaudio.hochzeit.gaeste.service.SammelAuswahl;
import ch.janaclaudio.hochzeit.gaeste.service.Sammelversand;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

/** „Einladungen senden“ (Story 3.6); Ablauf im {@link SammelversandController}. */
@Controller
@RequestMapping(SammelLinks.EINLADUNGEN)
class EinladungenController extends SammelversandController {

    EinladungenController(Sammelversand sammelversand, MessageSource texte) {
        super(sammelversand, texte, SammelAuswahl.EINLADUNGEN);
    }
}
