// Absichtlich fehlerhafte Fixture fuer ArchitekturTest; nie als Vorlage verwenden.
package ch.janaclaudio.archfixture.inhalte.web;

import ch.janaclaudio.archfixture.gaeste.Haushalt;

/** Verstoss: Nutzung einer fremden Entity. */
public class SeiteController {
    Haushalt haushalt;
}
