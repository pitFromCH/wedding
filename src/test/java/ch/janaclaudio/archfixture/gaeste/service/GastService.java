// Absichtlich fehlerhafte Fixture fuer ArchitekturTest; nie als Vorlage verwenden.
package ch.janaclaudio.archfixture.gaeste.service;

import ch.janaclaudio.archfixture.gaeste.web.GastController;
import ch.janaclaudio.archfixture.zugang.service.KontoService;

/** Verstoesse: service greift auf web zu; mit KontoService Zyklus gaeste -> zugang -> gaeste. */
public class GastService {
    KontoService kontoService;
    GastController controller;
}
