// Absichtlich fehlerhafte Fixture fuer ArchitekturTest; nie als Vorlage verwenden.
package ch.janaclaudio.archfixture.gaeste.repository;

import ch.janaclaudio.archfixture.gaeste.service.GastService;
import ch.janaclaudio.archfixture.gaeste.web.GastController;

/** Verstoesse: repository greift auf service und auf web zu. */
public class GastRepository {
    GastService service;
    GastController controller;
}
