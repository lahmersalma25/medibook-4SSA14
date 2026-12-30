-- Les numéros 1 à 999 sont réservés aux comptes de démonstration.
CREATE SEQUENCE utilisateurs_id_seq START 1000;

CREATE TABLE utilisateurs (
    id            BIGINT PRIMARY KEY,             -- identifiant MediBook, partagé avec les autres services
    nom           VARCHAR(80)  NOT NULL,
    prenom        VARCHAR(80)  NOT NULL,
    email         VARCHAR(160) NOT NULL,
    telephone     VARCHAR(20),
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('PATIENT', 'MEDECIN', 'ADMIN')),
    actif         BOOLEAN      NOT NULL DEFAULT TRUE,
    date_creation TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version       BIGINT       NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uk_utilisateurs_email ON utilisateurs (lower(email));
CREATE INDEX idx_utilisateurs_role ON utilisateurs (role);
