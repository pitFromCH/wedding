-- V9: Anmeldeschluss (Bereich rueckmeldung), ein Datum fuer alle Anlaesse. Portabel nach den Regeln in
-- V1__basis.sql.
--
-- Genau eine Zeile (id = 1), hier angelegt; die App aendert sie nur. ende: Beginn des Folgetages in Zuerich als
-- UTC-Zeitpunkt, also das exklusive Ende der Frist. NULL: noch nicht gesetzt.

CREATE TABLE anmeldeschluss (
    id      BIGINT NOT NULL,
    ende    TIMESTAMP,
    version BIGINT DEFAULT 0 NOT NULL,
    CONSTRAINT pk_anmeldeschluss PRIMARY KEY (id),
    CONSTRAINT ck_anmeldeschluss_eine_zeile CHECK (id = 1)
);

INSERT INTO anmeldeschluss (id, ende, version) VALUES (1, NULL, 0);
