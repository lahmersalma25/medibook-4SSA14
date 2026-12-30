CREATE TABLE evenements (
    event_id VARCHAR(64) PRIMARY KEY,
    type VARCHAR(40) NOT NULL,
    reference_id BIGINT NOT NULL,
    medecin_id BIGINT NOT NULL,
    date_acte TIMESTAMP NOT NULL,
    survenu_le TIMESTAMP NOT NULL
);
CREATE INDEX evenements_periode ON evenements(survenu_le);
