-- Exécuté au premier démarrage du conteneur postgres-medecins.
-- La base et l'utilisateur sont créés par POSTGRES_DB / POSTGRES_USER ; le schéma est géré par Flyway.
COMMENT ON DATABASE medecins_db IS 'MediBook - base privée du microservice Médecins et Disponibilités';
