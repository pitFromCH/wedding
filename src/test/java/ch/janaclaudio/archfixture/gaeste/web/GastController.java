// Absichtlich fehlerhafte Fixture fuer ArchitekturTest; nie als Vorlage verwenden.
package ch.janaclaudio.archfixture.gaeste.web;

import ch.janaclaudio.archfixture.gaeste.repository.GastRepository;

/** Verstoss: web greift direkt auf repository zu. */
public class GastController {
    GastRepository repository;
}
