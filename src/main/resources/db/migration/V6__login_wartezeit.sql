-- V6: Wartezeit nach Fehlversuchen am Konto (Bereich zugang). Portabel nach den Regeln in V1__basis.sql.
--
-- wartezeit_bis: Ende der Wartezeit nach dem dritten Fehlversuch in Folge (UTC), NULL ohne Wartezeit.
-- Der Zaehler fehlversuche und die Sperre gesperrt bestehen seit V4. Bestehende Konten warten nicht.

ALTER TABLE konto ADD COLUMN wartezeit_bis TIMESTAMP;
