-- Relie chaque profil à son compte Keycloak (claim "sub"). Aucun compte réel n'existe avant cette version.
ALTER TABLE utilisateurs ADD COLUMN keycloak_id UUID NOT NULL UNIQUE;
