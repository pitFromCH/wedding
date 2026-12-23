-- V8: Stand der Magic Links beim Start eines Massenlaufs (Bereich versand). Portabel nach den Regeln in
-- V1__basis.sql.
--
-- letzter_link: hoechste ID in magic_link, als der Lauf startete (0 ohne Links). Ein Konto mit einem Link mit
-- hoeherer ID hat seither schon einen neuen bekommen. Bewusst die ID und nicht der Zeitpunkt: TIMESTAMP hat auf
-- MariaDB nur Sekunden. Kein Fremdschluessel (anderer Bereich); NULL bei Laeufen von vor V8 (nur Einladungen).

ALTER TABLE mail_lauf ADD COLUMN letzter_link BIGINT;
