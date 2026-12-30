-- Comptes de démonstration, présents aussi dans docker/keycloak/medibook-realm.json.
INSERT INTO utilisateurs (id, keycloak_id, nom, prenom, email, role) VALUES
    (500, 'a1000000-0000-4000-8000-000000000500', 'MediBook', 'Admin', 'admin@medibook.tn', 'ADMIN'),
    (501, 'a1000000-0000-4000-8000-000000000501', 'Mansour', 'Lina', 'patient1@medibook.tn', 'PATIENT'),
    (502, 'a1000000-0000-4000-8000-000000000502', 'Jaziri', 'Sami', 'patient2@medibook.tn', 'PATIENT'),
    (503, 'b7d8a0c2-1f4e-4c39-9a51-0d2b6f3e8a11', 'Ben Salah', 'Amira', 'amira.bensalah@medibook.tn', 'MEDECIN'),
    (504, 'c3e9b1d4-2a5f-4d4a-8b62-1e3c7a4f9b22', 'Trabelsi', 'Karim', 'karim.trabelsi@medibook.tn', 'MEDECIN');
