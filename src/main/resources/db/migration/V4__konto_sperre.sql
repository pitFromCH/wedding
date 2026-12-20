-- V4: Sperre und Fehlversuchszaehler am Konto (Bereich zugang). Portabel nach den Regeln in V1__basis.sql.
--
-- Ein gesperrtes Konto kann sich nicht einloggen; Reaktivieren hebt die Sperre auf und setzt den
-- Zaehler auf null. Der Zaehler wird erst mit Epic 3 (Login-Sperre nach Fehlversuchen) hochgezaehlt.
-- Bestehende Konten sind nicht gesperrt und haben null Fehlversuche.

ALTER TABLE konto ADD COLUMN gesperrt BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE konto ADD COLUMN fehlversuche INTEGER DEFAULT 0 NOT NULL;
