// Absichtlich fehlerhafte Fixture fuer ArchitekturTest; nie als Vorlage verwenden.
package ch.janaclaudio.archfixture.common;

import ch.janaclaudio.archfixture.inhalte.web.SeiteController;

/** Verstoss: common importiert einen Fachbereich. */
public class Helfer {
    SeiteController controller;
}
