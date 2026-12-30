# Rendez-vous — Fatma Ben Tarjem

## Responsabilités

Le service gère la réservation et le cycle de vie des rendez-vous. Médecins reste
responsable des disponibilités et Utilisateurs des comptes. La Gateway (8085)
achemine les requêtes vers `rendezvous-service` (8087 en interne).
Cette fiche décrit la conception cible des chapitres 2 à 9.

## Données et cohérence

La base PostgreSQL 16 dédiée `rendezvous_db` conserve les identifiants numériques
`id`, `patientId`, `medecinId` et `disponibiliteId` (Java Long), la date, les
heures de début et de fin, le motif, le statut, la date de création et la version.
Flyway gère le schéma. En local, `postgres-rendezvous` expose le port 127.0.0.1:5435.
Chaque service accède uniquement à sa base.

PostgreSQL permet un index unique partiel sur `disponibiliteId` pour les statuts
`EN_ATTENTE` et `CONFIRME`. Si deux patients demandent le même créneau au même
instant, une seule insertion réussit. La seconde demande reçoit une erreur 409.
La version empêche deux modifications concurrentes de s'écraser.

| Statut initial | Transitions possibles |
| --- | --- |
| EN_ATTENTE | CONFIRME, REFUSE, ANNULE |
| CONFIRME | ANNULE, TERMINE |
| REFUSE, ANNULE, TERMINE | Aucune |

## API et droits

Toutes les routes partent de `/api/rendezvous`.

| Méthode et chemin relatif | Fonction |
| --- | --- |
| POST à la racine | Demander un rendez-vous |
| GET à la racine | Lister avec pagination et filtres |
| GET /{id} | Consulter le détail, dont id, patientId, medecinId et statut pour Dossiers patients |
| PUT /{id} | Modifier les informations autorisées |
| PATCH /{id}/statut | Appliquer une transition autorisée |
| DELETE /{id} | Supprimer selon les droits et l'état |

Le patient voit ses rendez-vous et peut les annuler. Son identifiant provient
du champ `utilisateur_id` du JWT. Le médecin voit ses rendez-vous, les confirme,
les refuse ou les termine. Le service doit relier son compte à sa fiche Médecins
pour obtenir `medecinId`. L'administrateur voit tous les rendez-vous.

## Réservation et pannes

1. Vérifier via OpenFeign que le compte est actif et de rôle PATIENT, puis lire
   `GET /api/disponibilites/{id}/verification` pour valider le créneau et ses horaires.
2. Enregistrer le rendez-vous en attente dans une transaction locale courte.
3. Après validation de la transaction, appeler `PATCH /api/disponibilites/{id}/statut`
   avec RESERVEE et l'identifiant du rendez-vous. Keycloak fournit le jeton SERVICE
   au client `rendezvous-service` via `client_credentials`.
4. En cas de refus de réservation, retirer l'enregistrement provisoire. Si la réponse
   se perd, vérifier à quel rendez-vous appartient la réservation avant de la libérer.
   Un refus du médecin ou une annulation libère aussi le créneau.

Les appels réseau restent hors transaction. Délais limités, nouvelles tentatives
sur les opérations sûres et disjoncteur limitent les effets d'une panne.
Les erreurs suivent `application/problem+json` avec 400 pour une demande invalide,
403 pour un accès interdit, 404 pour une ressource absente, 409 pour un conflit
et 503 pour une dépendance indisponible.

## Événements RabbitMQ

Le service publie en JSON sur `medibook.rendezvous.exchange`. Les événements
`rendezvous.cree` et `rendezvous.annule` identifient le rendez-vous, le créneau,
le médecin et le patient. Pour le suivi médical, `rendezvous.termine` contient
`eventId`, `rendezVousId`, `patientId`, `medecinId`, `dateRendezVous`, `statut`
et `occurredAt`. Les deux dates sont des LocalDateTime sans suffixe Z.
Une publication en échec doit pouvoir être reprise sans annuler la réservation.

Le service déclare ses propres files et traite chaque message de façon idempotente.
Sur `medibook.medecins.exchange`, `disponibilite.annulee` ou `disponibilite.conflit`
entraîne l'annulation du rendez-vous concerné. Sur `medibook.utilisateurs.exchange`,
`utilisateur.ferme` entraîne l'annulation des rendez-vous à venir du patient.

## Documentation OpenAPI et front-end

La documentation est lisible par la Gateway : <http://localhost:8085/swagger-ui.html>, puis
« rendezvous-service ». Dans Angular, `/rendezvous` affiche les rendez-vous selon le rôle et
`/rendezvous/nouveau` permet au patient de réserver un créneau libre.
