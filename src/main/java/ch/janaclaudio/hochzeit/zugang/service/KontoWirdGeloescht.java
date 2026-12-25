package ch.janaclaudio.hochzeit.zugang.service;

/**
 * Wird beim Loeschen eines Gasts veroeffentlicht (von {@code gaeste}), bevor Haushalt und Konto entfernt werden.
 * Synchron und in derselben Transaktion: {@code @EventListener} anderer Bereiche (Rueckmeldungen, spaeter
 * Reservationen) entfernen dort ihre Daten zum Konto. Ein Listener darf werfen; dann wird nichts
 * geloescht (Rollback der ganzen Transaktion). Liegt hier und nicht in {@code gaeste}, damit diese Bereiche nicht
 * von {@code gaeste} abhaengen.
 *
 * @param kontoId ID des Kontos, das geloescht wird
 */
public record KontoWirdGeloescht(long kontoId) {
}
