# Rendez-vous — Fatma Ben Tarjem

## Responsabilités

Le service gère la réservation et le cycle de vie des rendez-vous. Médecins reste
responsable des disponibilités et Utilisateurs des comptes. La Gateway (8085)
achemine les requêtes vers `rendezvous-service` (8087 en interne).

## Données et cohérence

La base PostgreSQL 16 dédiée `rendezvous_db` conserve les identifiants numériques
`id`, `patientId`, `medecinId` et `disponibiliteId` (Java Long), la date, les
heures de début et de fin, le motif, le nom du patient, le statut, la date de création et la version.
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
| GET à la racine | Lister page par page (`page`, `taille`), avec les filtres `statut`, `date`, `du`, `au`, `patientId`, `medecinId` |
| GET /{id} | Consulter le détail, dont id, patientId, medecinId et statut pour Dossiers patients |
| PUT /{id} | Corriger le motif (ADMIN), avec la version lue |
| PATCH /{id}/statut | Appliquer une transition autorisée |
| DELETE /{id} | Supprimer un rendez-vous clos (ADMIN) |

Le patient voit ses rendez-vous et peut les annuler. Son identifiant provient
du champ `utilisateur_id` du JWT. Le médecin voit ses rendez-vous, les confirme,
les refuse, les annule ou les termine. Le service doit relier son compte à sa fiche Médecins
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
`rendezvous.confirme` sert aux statistiques.
L'événement est d'abord enregistré dans PostgreSQL (outbox), puis supprimé quand RabbitMQ l'a confirmé :
si RabbitMQ est arrêté, il part à son retour.

Le service déclare ses propres files et traite chaque message de façon idempotente.
Sur `medibook.medecins.exchange`, `disponibilite.annulee` ou `disponibilite.conflit`
entraîne l'annulation du rendez-vous concerné. Sur `medibook.utilisateurs.exchange`,
`utilisateur.ferme` entraîne l'annulation des rendez-vous à venir du patient.

## Documentation, métriques et démonstration

- **OpenAPI** : [Swagger commun de la Gateway](http://localhost:8085/swagger-ui.html), choisir « rendezvous-service ».
  Chaque opération indique les rôles, les codes de retour et un exemple.
- **Postman** : `Postman/MediBook-rendezvous-service.postman_collection.json` déroule tout le parcours, puis supprime
  le rendez-vous créé.
- **Métrique métier** : `medibook_rendezvous_evenements_total`, affichée dans Grafana par action.
- **Écrans** : `/medecins/{id}` pour réserver, `/rendez-vous` pour suivre et répondre.
- **Historique de démonstration** : `db/demo/V3_1__historique_demo.sql` ajoute quatre semaines de rendez-vous passés,
  utiles aux statistiques.

```bash
cd Backend/rendezvous-service && mvn test                          # 10 tests
node Documentation/tests-integration/rendezvous.mjs --fermeture    # sur la pile réelle
```
