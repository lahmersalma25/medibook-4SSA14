-- Historique de démonstration : quatre semaines de rendez-vous passés, pour l'agenda et les statistiques.
-- Patients 501 et 502 (utilisateurs-service), médecins 1 à 3 (medecins-service).
-- Les créneaux passés n'existent pas dans medecins-service : disponibilite_id est négatif.
WITH jours AS (
    SELECT d::date AS jour, row_number() OVER (ORDER BY d) AS rang, extract(isodow FROM d) AS semaine
    FROM generate_series(CURRENT_DATE - 28, CURRENT_DATE - 1, interval '1 day') d
    WHERE extract(isodow FROM d) < 6
), demandes AS (
    SELECT jour, 1 + rang % 3 AS medecin, TIME '09:30' + (rang % 4) * interval '30 minutes' AS debut FROM jours WHERE semaine > 1
    UNION ALL
    SELECT jour, m, CASE WHEN m = 3 THEN TIME '09:30' ELSE TIME '09:00' END FROM jours CROSS JOIN generate_series(1, 3) m WHERE semaine = 1
), numerotees AS (
    SELECT *, row_number() OVER (ORDER BY jour, debut, medecin) AS n FROM demandes
)
INSERT INTO rendezvous (patient_id, patient_nom, medecin_id, disponibilite_id, date, heure_debut, heure_fin, motif, statut,
                        date_creation, version)
SELECT CASE WHEN n % 2 = 1 THEN 501 ELSE 502 END,
       CASE WHEN n % 2 = 1 THEN 'Lina Mansour' ELSE 'Sami Jaziri' END,
       medecin, -n, jour, debut, debut + interval '30 minutes',
       (ARRAY ['Contrôle annuel', 'Suivi du traitement', 'Première consultation', 'Résultats d''analyses'])[1 + n % 4],
       CASE WHEN medecin = 2 AND n % 5 < 2 THEN 'ANNULE' WHEN n % 11 = 0 THEN 'REFUSE' ELSE 'TERMINE' END,
       jour - 3 + TIME '10:00', 0
FROM numerotees;
