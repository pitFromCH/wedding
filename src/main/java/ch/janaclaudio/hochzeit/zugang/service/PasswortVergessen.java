package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.versand.service.Versand;
import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import ch.janaclaudio.hochzeit.zugang.repository.MagicLinkRepository;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * „Passwort vergessen“ (Story 3.5): legt fuer ein berechtigtes Konto einen Mail-Auftrag mit neuem Link an.
 * Berechtigt sind nicht gesperrte Konten mit Passwort oder mit mindestens einem frueheren Link; noch nicht
 * eingeladene Gaeste bekommen nichts. Oeffentlich aufrufbar, deshalb ohne {@code @PreAuthorize}. Der Aufrufer
 * erfaehrt nie, ob ein Auftrag entstanden ist. Die Mail sendet der Scheduler, damit die Antwort nicht auf
 * SMTP wartet; ein berechtigtes Konto kostet nur noch einige Millisekunden mehr (Auftrag speichern).
 */
@Service
public class PasswortVergessen {

    private final KontoRepository konten;
    private final MagicLinkRepository links;
    private final Versand versand;

    /**
     * Hoechstens eine Anforderung gleichzeitig, damit parallele Anfragen fuer ein Konto nur einen Auftrag
     * ergeben (genau eine App-Instanz). Bewusst keine Zeilensperre am Konto: Der Versand haelt die Zeile
     * waehrend SMTP, und jede Anforderung wuerde darauf warten. Wird das Konto dazwischen gesperrt, lehnt
     * {@link MagicLinks#erzeuge} beim Versand ab.
     */
    private final Lock nacheinander = new ReentrantLock();

    PasswortVergessen(KontoRepository konten, MagicLinkRepository links, Versand versand) {
        this.konten = konten;
        this.links = links;
        this.versand = versand;
    }

    /** Fordert einen neuen Link an; ohne berechtigtes Konto oder im Zeitfenster passiert nichts. */
    public void anfordern(String email) {
        String normalisiert = Konto.normalisiereEmail(email);
        nacheinander.lock();
        try {
            konten.findByEmail(normalisiert)
                    .filter(this::berechtigt)
                    .ifPresent(konto -> versand.passwortVergessenAuftrag(konto.getId()));
        } finally {
            nacheinander.unlock();
        }
    }

    private boolean berechtigt(Konto konto) {
        return !konto.isGesperrt()
                && (StringUtils.hasText(konto.getPasswortHash()) || links.existsByKontoId(konto.getId()));
    }
}
