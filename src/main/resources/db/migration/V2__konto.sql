-- V2: Konten (Bereich zugang). Portabel nach den Regeln in V1__basis.sql.
--
-- Ein Konto ist eine E-Mail-Adresse (getrimmt, klein geschrieben, eindeutig) mit
-- optionalem Passwort-Hash ({bcrypt}..., DelegatingPasswordEncoder) und beliebig
-- vielen Rollen (Enum Rolle, als Name gespeichert). Kein Haushalt, keine Fremdreferenz.

CREATE SEQUENCE konto_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE konto (
    id            BIGINT       NOT NULL,
    email         VARCHAR(254) NOT NULL,
    passwort_hash VARCHAR(255),
    erstellt_am   TIMESTAMP    NOT NULL,
    CONSTRAINT pk_konto PRIMARY KEY (id),
    CONSTRAINT uk_konto_email UNIQUE (email)
);

CREATE TABLE konto_rolle (
    konto_id BIGINT      NOT NULL,
    rolle    VARCHAR(30) NOT NULL,
    CONSTRAINT pk_konto_rolle PRIMARY KEY (konto_id, rolle),
    CONSTRAINT fk_konto_rolle_konto FOREIGN KEY (konto_id) REFERENCES konto (id)
);
