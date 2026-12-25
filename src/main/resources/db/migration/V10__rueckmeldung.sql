-- V10: Rueckmeldungen (Bereich rueckmeldung). Portabel nach den Regeln in V1__basis.sql.
--
-- Hoechstens eine Rueckmeldung pro Konto (Haushalt oder Admin-Konto) mit einer Antwort pro Anlass (Enum Anlass, als
-- Name). personen gilt fuer den ganzen Haushalt und alle Anlaesse; NULL, wenn alles abgesagt ist.
-- zusage: TRUE Zusage, FALSE Absage; ohne Zeile gibt es zu dem Anlass noch keine Antwort.

CREATE SEQUENCE rueckmeldung_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE rueckmeldung (
    id           BIGINT    NOT NULL,
    konto_id     BIGINT    NOT NULL,
    personen     INTEGER,
    bemerkung    VARCHAR(500),
    geaendert_am TIMESTAMP NOT NULL,
    version      BIGINT    DEFAULT 0 NOT NULL,
    CONSTRAINT pk_rueckmeldung PRIMARY KEY (id),
    CONSTRAINT uk_rueckmeldung_konto UNIQUE (konto_id),
    CONSTRAINT fk_rueckmeldung_konto FOREIGN KEY (konto_id) REFERENCES konto (id),
    CONSTRAINT ck_rueckmeldung_personen CHECK (personen BETWEEN 1 AND 10)
);

CREATE TABLE rueckmeldung_antwort (
    rueckmeldung_id BIGINT      NOT NULL,
    anlass          VARCHAR(30) NOT NULL,
    zusage          BOOLEAN     NOT NULL,
    CONSTRAINT pk_rueckmeldung_antwort PRIMARY KEY (rueckmeldung_id, anlass),
    CONSTRAINT fk_rueckmeldung_antwort FOREIGN KEY (rueckmeldung_id) REFERENCES rueckmeldung (id)
);
