-- V3: Haushalte (Bereich gaeste) und Konto-Erweiterung. Portabel nach den Regeln in V1__basis.sql.
--
-- Das Konto bekommt die Profilsprache (Enum Sprache als Name, DE/FR/IT/EN) und eine
-- Versionsspalte fuer optimistisches Sperren. Bestehende Konten (das Admin-Konto) erhalten DE.
-- Ein Haushalt (Name, Vorname, Einladungsstatus) gehoert zu genau einem Konto; das Admin-Konto
-- aus der Konfiguration hat keinen Haushalt.

ALTER TABLE konto ADD COLUMN sprache VARCHAR(2) DEFAULT 'DE' NOT NULL;
ALTER TABLE konto ADD COLUMN version BIGINT DEFAULT 0 NOT NULL;

CREATE SEQUENCE haushalt_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE haushalt (
    id               BIGINT       NOT NULL,
    name             VARCHAR(100) NOT NULL,
    vorname          VARCHAR(100) NOT NULL,
    einladungsstatus VARCHAR(30)  NOT NULL,
    konto_id         BIGINT       NOT NULL,
    version          BIGINT       DEFAULT 0 NOT NULL,
    erstellt_am      TIMESTAMP    NOT NULL,
    CONSTRAINT pk_haushalt PRIMARY KEY (id),
    CONSTRAINT uk_haushalt_konto UNIQUE (konto_id),
    CONSTRAINT fk_haushalt_konto FOREIGN KEY (konto_id) REFERENCES konto (id)
);
