package ch.janaclaudio.hochzeit.versand.service;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Versendet offene Auftraege im Intervall {@code app.versand.intervall} (erster Lauf nach einem
 * Intervall). Vorher, noch beim Start, werden haengende {@code IN_VERSAND}-Auftraege zu
 * {@code FEHLGESCHLAGEN}.
 */
@Component
class VersandScheduler implements SmartInitializingSingleton {

    private final Versand versand;

    VersandScheduler(Versand versand) {
        this.versand = versand;
    }

    @Override
    public void afterSingletonsInstantiated() {
        versand.raeumeNachNeustartAuf();
    }

    @Scheduled(fixedDelayString = "${app.versand.intervall:PT10S}", initialDelayString = "${app.versand.intervall:PT10S}")
    void lauf() {
        versand.sendeOffene();
    }
}
