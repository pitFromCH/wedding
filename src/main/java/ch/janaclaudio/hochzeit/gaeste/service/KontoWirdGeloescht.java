package ch.janaclaudio.hochzeit.gaeste.service;

/**
 * Wird beim Loeschen eines Gasts veroeffentlicht, bevor Haushalt und Konto entfernt werden.
 * Synchron und in derselben Transaktion: {@code @EventListener} spaeterer Bereiche (Rueckmeldungen,
 * Reservationen) entfernen dort ihre Daten zum Konto. Ein Listener darf werfen; dann wird nichts
 * geloescht (Rollback der ganzen Transaktion).
 *
 * @param kontoId ID des Kontos, das geloescht wird
 */
public record KontoWirdGeloescht(long kontoId) {
}
