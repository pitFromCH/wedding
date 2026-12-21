package ch.janaclaudio.hochzeit.gaeste.service;

import java.time.Duration;
import java.time.Instant;

/** Resttage eines offenen Links fuer die Anzeige „Link offen · n T.“. */
public final class Resttage {

    private static final long MILLIS_PRO_TAG = Duration.ofDays(1).toMillis();

    private Resttage() {
    }

    /**
     * {@code ceil((gueltigBis - jetzt) / 1 Tag)}: 14 direkt nach dem Senden, 1 am letzten Tag, 0 wenn
     * abgelaufen.
     */
    public static int bis(Instant gueltigBis, Instant jetzt) {
        long millis = Duration.between(jetzt, gueltigBis).toMillis();
        if (millis <= 0) {
            return 0;
        }
        return (int) ((millis + MILLIS_PRO_TAG - 1) / MILLIS_PRO_TAG);
    }
}
