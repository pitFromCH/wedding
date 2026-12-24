package ch.janaclaudio.hochzeit.rueckmeldung.service;

import java.time.LocalDate;

/**
 * Stand des Anmeldeschlusses zum Zeitpunkt der Abfrage.
 *
 * @param datum letzter Tag (Zuercher Zeit), {@code null} solange nicht gesetzt
 * @param vorbei {@code true} ab Mitternacht nach diesem Tag; nicht gesetzt ist nie vorbei
 * @param resttage Kalendertage bis {@code datum}: 0 am letzten Tag, auch 0 wenn vorbei oder nicht gesetzt
 * @param version Version fuer {@link AnmeldeschlussVerwaltung#setzen}
 */
public record AnmeldeschlussStand(LocalDate datum, boolean vorbei, long resttage, long version) {

    public boolean gesetzt() {
        return datum != null;
    }
}
