-- V5: Versand-Outbox (Bereich versand) und Magic Links (Bereich zugang). Portabel nach den Regeln
-- in V1__basis.sql.
--
-- mail_auftrag: jede Mail ist ein Auftrag. Status OFFEN -> IN_VERSAND -> GESENDET | FEHLGESCHLAGEN,
-- Prioritaet EINZEL vor MASSE. Ein Magic-Link-Auftrag speichert nur Typ, konto_id und die Anrede
-- (Vorname); Adresse, Sprache und Token kommen erst beim Versand aus zugang. Nach dem Versand werden
-- Anrede und Inhalt geleert. konto_id bewusst ohne Fremdschluessel: versand kennt keinen anderen
-- Bereich, und ein geloeschtes Konto laesst seine Auftraege als Verlauf stehen.
--
-- magic_link: Token nur als SHA-256-Hash (hex, 64 Zeichen), 14 Tage gueltig, einmal verwendbar.
-- Ein neuer Link setzt alle aelteren des Kontos auf ungueltig.

CREATE SEQUENCE mail_auftrag_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE mail_auftrag (
    id          BIGINT        NOT NULL,
    typ         VARCHAR(30)   NOT NULL,
    lauf_id     BIGINT,
    prioritaet  VARCHAR(10)   NOT NULL,
    status      VARCHAR(20)   NOT NULL,
    konto_id    BIGINT,
    empfaenger  VARCHAR(254),
    sprache     VARCHAR(2),
    anrede      VARCHAR(100),
    inhalt      VARCHAR(4000),
    fehler      VARCHAR(255),
    erstellt_am TIMESTAMP     NOT NULL,
    gesendet_am TIMESTAMP,
    version     BIGINT        DEFAULT 0 NOT NULL,
    CONSTRAINT pk_mail_auftrag PRIMARY KEY (id)
);

CREATE INDEX ix_mail_auftrag_status ON mail_auftrag (status, prioritaet, erstellt_am);

CREATE SEQUENCE magic_link_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE magic_link (
    id            BIGINT      NOT NULL,
    konto_id      BIGINT      NOT NULL,
    token_hash    VARCHAR(64) NOT NULL,
    erstellt_am   TIMESTAMP   NOT NULL,
    gueltig_bis   TIMESTAMP   NOT NULL,
    eingeloest_am TIMESTAMP,
    ungueltig     BOOLEAN     DEFAULT FALSE NOT NULL,
    version       BIGINT      DEFAULT 0 NOT NULL,
    CONSTRAINT pk_magic_link PRIMARY KEY (id),
    CONSTRAINT uk_magic_link_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_magic_link_konto FOREIGN KEY (konto_id) REFERENCES konto (id)
);

CREATE INDEX ix_magic_link_konto ON magic_link (konto_id);
