-- V7: Massenlauf (Bereich versand). Portabel nach den Regeln in V1__basis.sql.
--
-- mail_lauf: eine Aktion „Einladungen senden“ mit einem MASSE-Auftrag pro Empfaenger
-- (mail_auftrag.lauf_id, weiterhin ohne Fremdschluessel). Zahlen je Status kommen immer aus
-- mail_auftrag; hier steht nur, was einen Neustart ueberleben muss: Etappengroesse beim Start,
-- freigegebene Etappe und fruehester Start der naechsten (NULL ohne Pause).
-- aktiv ist TRUE, solange der Lauf laeuft, danach NULL: der eindeutige Schluessel laesst beliebig
-- viele NULL zu, aber hoechstens einen laufenden Lauf.

CREATE SEQUENCE mail_lauf_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE mail_lauf (
    id                 BIGINT      NOT NULL,
    typ                VARCHAR(30) NOT NULL,
    gestartet_am       TIMESTAMP   NOT NULL,
    anzahl             INTEGER     NOT NULL,
    etappengroesse     INTEGER     NOT NULL,
    etappe             INTEGER     NOT NULL,
    naechste_etappe_ab TIMESTAMP,
    beendet_am         TIMESTAMP,
    aktiv              BOOLEAN,
    version            BIGINT      DEFAULT 0 NOT NULL,
    CONSTRAINT pk_mail_lauf PRIMARY KEY (id),
    CONSTRAINT uk_mail_lauf_aktiv UNIQUE (aktiv)
);

CREATE INDEX ix_mail_auftrag_lauf ON mail_auftrag (lauf_id, status);
