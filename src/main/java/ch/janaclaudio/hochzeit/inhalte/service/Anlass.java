package ch.janaclaudio.hochzeit.inhalte.service;

import java.time.LocalTime;
import java.util.List;

/**
 * Inhalt einer Anlass-Sektion der Startseite. Die Texte stehen in den Message-Bundles unter
 * {@code anlass.<name>.}; hier stehen nur die Schluessel und was in allen Sprachen gleich ist.
 *
 * @param name     Teil der Message-Schluessel und des Fotonamens, z. B. {@code apero}
 * @param programm Programm der Info-Karte; leer, wenn die Karte Fakten zeigt
 * @param fakten   Message-Schluessel der Fakten, der Wert steht jeweils unter {@code <schluessel>.wert}
 */
public record Anlass(String name, List<Programmpunkt> programm, List<String> fakten) {

    /** Programmpunkt mit Uhrzeit (Ortszeit) und Message-Schluessel. */
    public record Programmpunkt(LocalTime zeit, String text) {
    }

    /** Message-Schluessel eines Texts dieses Anlasses. */
    public String text(String schluessel) {
        return "anlass." + name + "." + schluessel;
    }

    public String foto() {
        return "/img/anlass-" + name + ".jpg";
    }
}
