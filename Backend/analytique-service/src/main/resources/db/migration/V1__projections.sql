-- Projections de lecture : ni patient, ni motif, ni donnée médicale.
CREATE TABLE rendez_vous (
    id BIGINT PRIMARY KEY,
    medecin_id BIGINT NOT NULL,
    jour DATE NOT NULL,
    jour_semaine SMALLINT NOT NULL CHECK (jour_semaine BETWEEN 1 AND 7),
    heure SMALLINT NOT NULL CHECK (heure BETWEEN 0 AND 23),
    statut VARCHAR(20) NOT NULL,
    maj_le TIMESTAMP NOT NULL
);
CREATE INDEX rendez_vous_periode ON rendez_vous (jour, medecin_id);

CREATE TABLE consultation (
    id BIGINT PRIMARY KEY,
    medecin_id BIGINT NOT NULL,
    jour DATE NOT NULL,
    avec_rendez_vous BOOLEAN NOT NULL
);
CREATE INDEX consultation_periode ON consultation (jour, medecin_id);
