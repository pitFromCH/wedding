// Absichtlich fehlerhafte Fixture fuer ArchitekturTest; nie als Vorlage verwenden.
package ch.janaclaudio.archfixture.zugang.service;

import ch.janaclaudio.archfixture.gaeste.repository.GastRepository;

/** Verstoss: Zugriff auf das Repository eines fremden Bereichs. */
public class KontoService {
    GastRepository fremdesRepository;
}
