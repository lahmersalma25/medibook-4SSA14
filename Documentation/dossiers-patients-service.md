# Microservice « Dossiers patients » — dossier de conception

MediBook · Module Architecture Web Distribuée (MT-41) · ESPRIT 2026-2027
Responsable du microservice : Hiba Ghrandi.

## 1. Responsabilité (bounded context)

Le service garde **l'histoire médicale d'un patient** : son dossier et ses consultations.

| Fait partie du contexte | N'en fait pas partie (autre service propriétaire) |
|---|---|
| Dossier médical : groupe sanguin, allergies, antécédents | Compte et rôles → **Utilisateurs** / Keycloak |
| Consultations : motif, diagnostic, traitement, observations | Profil du médecin, créneaux → **Médecins** |
| Suivi des rendez-vous terminés à documenter | Cycle de vie du rendez-vous → **Rendez-vous** |

Aucune entité Patient, Médecin ou RendezVous n'est recopiée : seuls `patientId`, `medecinId` et `rendezVousId` sont stockés.

## 2. Données et choix de la base

**MySQL 8.4, base dédiée `medibook_dossiers_patients`** (conteneur `mysql-dossiers`). MySQL fait partie des bases de la
grille (H2, MySQL, MongoDB, PostgreSQL). Les données sont relationnelles (un dossier, plusieurs consultations) et
demandent des transactions et des contraintes d'unicité :

- `patientId` unique : un seul dossier par patient ;
- `rendezVousId` unique : une seule consultation par rendez-vous.

Modèle : [Diagrams/dossiers-patients-service.md](Diagrams/dossiers-patients-service.md).

## 3. API REST (via la Gateway `http://localhost:8085`)

| Méthode | URI | Rôle | Succès | Erreurs |
|---|---|---|---|---|
| POST | `/api/dossiers-patients` | MEDECIN | 201 | 400, 404, 409, 503 |
| GET | `/api/dossiers-patients` | MEDECIN | 200 | 403 |
| GET | `/api/dossiers-patients/{id}` | MEDECIN, patient propriétaire | 200 | 403, 404 |
| GET | `/api/dossiers-patients/patient/{patientId}` | MEDECIN, patient propriétaire | 200 | 403, 404 |
| PUT, PATCH | `/api/dossiers-patients/{id}` | MEDECIN | 200 | 400, 404, 409 |
| POST | `/api/dossiers-patients/{id}/consultations` | MEDECIN | 201 | 400, 404, 409, 503, 504 |
| GET | `/api/dossiers-patients/{id}/consultations` | MEDECIN, patient propriétaire | 200 | 403, 404 |
| GET | `/api/dossiers-patients/{id}/suivis-rendez-vous` | MEDECIN | 200 | 403, 404 |
| GET | `/api/consultations/{id}` | MEDECIN, patient propriétaire | 200 | 403, 404 |
| PUT, DELETE | `/api/consultations/{id}` | MEDECIN | 200 / 204 | 400, 404 |

Un dossier ne peut pas être supprimé (405).

## 4. Communication

| Avec | Mode | Pourquoi |
|---|---|---|
| medecins-service | OpenFeign `GET /api/medecins/{id}` | La réponse est nécessaire avant d'enregistrer une consultation |
| utilisateurs-service | OpenFeign `GET /api/utilisateurs/{id}` | Le patient doit exister avant de créer son dossier |
| rendezvous-service | OpenFeign `GET /api/rendezvous/{id}` | Le rendez-vous doit concerner ce patient et ce médecin |
| rendezvous-service | RabbitMQ, reçoit `rendezvous.termine` | Un fait annoncé : personne n'attend |
| analytique-service | RabbitMQ, publie `consultation.ajoutee` | Statistiques, sans donnée médicale ni identifiant du patient |

Contrats : [OpenFeign](contrats-api-attendus-openfeign.md) · [RabbitMQ](contrats-evenements-rabbitmq.md) ·
[sécurité](securite-keycloak.md).

## 5. Intégration avec medecins-service (Salma Lahmer)

| Point commun | Mise en œuvre |
|---|---|
| Entrée | Une seule Gateway : routes, limitation de débit, circuit breaker et Swagger pour les deux services |
| Identité | Un seul realm Keycloak ; l'attribut `utilisateur_id` relie un compte patient à son dossier |
| Synchrone | Le médecin d'une consultation est vérifié dans medecins-service ; un médecin désactivé est refusé (404) |
| Asynchrone | Même exchange `medibook.rendezvous.exchange` : Médecins lit `cree` et `annule`, Dossiers lit `termine` |
| Interface | Une seule application Angular ; le formulaire de consultation propose les praticiens de medecins-service |

Test réel : [tests-integration](tests-integration/README.md).

## 6. Limites connues

- utilisateurs-service et rendezvous-service ne sont pas encore dans le dépôt : sans eux, la création d'un dossier répond 503.
- Un médecin peut lire tous les dossiers. Le limiter à ses patients demande rendezvous-service.
- Si RabbitMQ est arrêté, la consultation est enregistrée mais le message `consultation.ajoutee` est perdu.
