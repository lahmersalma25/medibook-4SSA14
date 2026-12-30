# Dossier de conception — microservice Gestion des Utilisateurs (`utilisateurs-service`)

Responsable : Khalil Ben Othmen. Port 8086, accessible uniquement par la Gateway (`http://localhost:8085`).

## Responsabilité

Contexte borné « Identité » : qui est l'utilisateur, quel est son rôle, son compte est-il actif.

## Modèle de données

Base `utilisateurs_db`, table `utilisateurs` : `id` (numéro MediBook), `keycloak_id` (UUID, unique), `nom`, `prenom`, `email` (unique sans tenir compte des
majuscules), `telephone`, `role` (PATIENT, MEDECIN, ADMIN), `actif`, `date_creation`, `version` (verrou optimiste).

Aucun mot de passe n'est stocké ici : Keycloak s'en charge.

**Pourquoi PostgreSQL ?** Données structurées et stables, unicité de l'email garantie par un index sur `lower(email)`,
transactions ACID, recherche filtrée et paginée simple en SQL.

### Deux identifiants pour un compte

| Identifiant | Dans le jeton | Utilisé par |
|---|---|---|
| `id` (numéro, ex. 501) | `utilisateur_id` | dossiers-patients-service, rendezvous-service (`patientId`) |
| `keycloakId` (UUID) | `sub` | medecins-service (`utilisateurId`) |

`GET /api/utilisateurs/{id}` accepte les deux. À la création d'un compte, le service réserve le numéro dans une séquence
PostgreSQL et l'enregistre dans l'attribut Keycloak `utilisateur_id`, qui le recopie ensuite dans le jeton.
Les numéros 1 à 999 sont réservés aux comptes de démonstration.

## API REST

| Méthode | URI | Succès | Erreurs |
|---|---|---|---|
| POST | `/api/auth/inscription` | 201 | 400, 409 email déjà utilisé, 503 |
| POST | `/api/auth/connexion` | 200 | 400, 401, 503 |
| POST | `/api/auth/rafraichir` | 200 | 401, 503 |
| POST | `/api/auth/deconnexion` | 204 | 400, 503 |
| GET, PUT | `/api/utilisateurs/moi` | 200 | 400, 401 |
| GET | `/api/utilisateurs?role&actif&recherche&page` | 200 | 401, 403 |
| POST | `/api/utilisateurs` | 201 | 400, 403, 409 |
| GET | `/api/utilisateurs/{id}` | 200 | 400, 403, 404 |
| PUT | `/api/utilisateurs/{id}` | 200 | 400, 403, 404 |
| PATCH | `/api/utilisateurs/{id}/statut` et `/role` | 200 | 400, 403, 404, 409 sur son propre compte |
| DELETE | `/api/utilisateurs/{id}` | 204 | 403, 404, 409 sur son propre compte |

Réponse d'un compte : `{ "id": 501, "keycloakId": "…", "nom": "Mansour", "prenom": "Lina", "email": "…", "telephone": null,
"role": "PATIENT", "roles": ["PATIENT"], "actif": true, "dateCreation": "…" }`

Chaque opération est décrite dans le Swagger unifié (`http://localhost:8085/swagger-ui.html`, liste « utilisateurs-service ») :
rôles, codes de retour, format des erreurs et exemples. Pour un scénario complet, exécuter la collection
[Postman](Postman/MediBook-utilisateurs-service.postman_collection.json) dans l'ordre.

### Droits

| Action | PATIENT | MEDECIN | ADMIN | SERVICE | Sans jeton |
|---|---|---|---|---|---|
| Inscription, connexion | ✅ | ✅ | ✅ | ✅ | ✅ |
| Lire et modifier son compte (`/moi`) | ✅ | ✅ | ✅ | — | 401 |
| Lire un compte (`/{id}`) | le sien, sinon 403 | ✅ | ✅ | ✅ | 401 |
| Lister, créer, changer rôle ou statut, supprimer | 403 | 403 | ✅ | 403 | 401 |

MEDECIN et SERVICE peuvent lire un compte, car les autres microservices relaient le jeton de l'appelant pour vérifier un patient.

## Écrans Angular

| Page | Accès | Rôle |
|---|---|---|
| `/inscription` | public | Créer un compte patient |
| `/comptes` | ADMIN | Rechercher, créer, modifier, changer le rôle, désactiver, supprimer |

Un administrateur ne peut ni se désactiver, ni se supprimer, ni changer son propre rôle : les boutons sont masqués et l'API répond 409.
Pour créer la fiche d'un médecin, copier son identifiant Keycloak depuis la page des comptes.

## Interactions

| Sens | Service | Mode | Données |
|---|---|---|---|
| Appelle | Keycloak | HTTP synchrone | Création, rôle, activation, jetons |
| Appelé par | `medecins-service` | OpenFeign synchrone | `GET /api/utilisateurs/{uuid}` : compte actif avec le rôle MEDECIN |
| Appelé par | `dossiers-patients-service` | OpenFeign synchrone | `GET /api/utilisateurs/{numéro}` : le compte est un PATIENT |
| Appelé par | `rendezvous-service` (à intégrer) | OpenFeign synchrone | `GET /api/utilisateurs/{id}` : patient actif |
| Publie | RabbitMQ, exchange `medibook.utilisateurs.exchange` (topic), clé `utilisateur.ferme` | Asynchrone | `eventId`, `utilisateurId` (numéro), `keycloakId`, `role`, `occurredAt` |

`utilisateur.ferme` est publié quand un compte est désactivé ou supprimé. rendezvous-service pourra ainsi annuler ses
rendez-vous à venir.

## Cas de panne

| Panne | Comportement |
|---|---|
| Keycloak ne répond pas | 503 après 5 s au plus ; rien n'est écrit en base |
| utilisateurs-service arrêté | La Gateway répond 503 ; medecins-service et dossiers-patients-service refusent les créations qui demandent une vérification |
| La base refuse après la création dans Keycloak | Le compte Keycloak est supprimé (compensation) |
| RabbitMQ arrêté | Le compte est bien désactivé, l'événement est seulement écrit dans les logs. Amélioration prévue : table outbox |

## Lancement et tests

```bash
docker compose up -d --build                          # pile complète, depuis la racine
cd Backend/utilisateurs-service && mvn test           # 10 tests : règles métier, droits, contrat JSON, Swagger
```

Pour lancer le service hors de Docker, démarrer d'abord sa base, RabbitMQ et Keycloak :
`docker compose up -d postgres-utilisateurs rabbitmq keycloak`, puis `mvn spring-boot:run`.
