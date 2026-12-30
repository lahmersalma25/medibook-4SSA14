# Sécurité Keycloak / JWT — dossiers-patients-service

## Principe
1. L'utilisateur se connecte sur Keycloak (realm `medibook`) depuis Angular : flux *authorization code + PKCE*, client public `medibook-frontend` (aucun secret côté navigateur).
2. Angular envoie `Authorization: Bearer <jeton>` sur chaque appel `/api/**`.
3. La **Gateway** refuse toute requête `/api/**` sans jeton valide (401).
4. Le **service** revérifie le jeton (signature, émetteur, expiration) puis applique les règles par rôle.
5. Pour les appels OpenFeign, le service relaie le même jeton aux services des collègues.

Les clés publiques sont lues sur `jwk-set-uri` au premier appel : les services démarrent même si Keycloak n'est pas encore prêt.

## Matrice des droits

| Endpoint | MEDECIN | PATIENT | ADMIN | Sans jeton |
|---|---|---|---|---|
| `POST /api/dossiers-patients` | ✅ | ❌ 403 | ❌ 403 | 401 |
| `GET /api/dossiers-patients` (liste) | ✅ | ❌ 403 | ❌ 403 | 401 |
| `GET /api/dossiers-patients/{id}` | ✅ | ✅ seulement **son** dossier | ❌ 403 | 401 |
| `GET /api/dossiers-patients/patient/{patientId}` | ✅ | ✅ si `patientId` = son identifiant | ❌ 403 | 401 |
| `PUT` / `PATCH /api/dossiers-patients/{id}` | ✅ | ❌ | ❌ | 401 |
| `POST /{id}/consultations` | ✅ | ❌ | ❌ | 401 |
| `GET /{id}/consultations` | ✅ | ✅ son dossier | ❌ | 401 |
| `GET /{id}/suivis-rendez-vous` | ✅ | ❌ | ❌ | 401 |
| `GET /api/consultations/{id}` | ✅ | ✅ si consultation de son dossier | ❌ | 401 |
| `PUT` / `DELETE /api/consultations/{id}` | ✅ | ❌ | ❌ | 401 |
| `/actuator/health`, `/actuator/info` | public | public | public | public |
| `/actuator/metrics` | ❌ | ❌ | ✅ | 401 |
| `/v3/api-docs`, Swagger | public (documentation, aucune donnée) | | | |

- L'**ADMIN** est un superviseur : il n'a **pas** d'accès automatique aux données médicales.
- Pour un patient, un dossier inexistant et le dossier d'un autre patient donnent le même **403**, ce qui évite de révéler quels dossiers existent.
- L'identifiant du patient vient du claim `utilisateur_id` du jeton. C'est l'attribut Keycloak `utilisateur_id`, qui doit correspondre à l'id géré par **utilisateurs-service** (Khalil), à relier lors de l'intégration.

## Limite connue
Un médecin peut lire tous les dossiers. Le restreindre à « ses » patients demande l'appel à rendezvous-service (Fatma) : c'est à faire lors de l'intégration.

## Realm commun `Documentation/Keycloak/medibook-realm.json`
- Rôles : `PATIENT`, `MEDECIN`, `ADMIN`, `SERVICE`. Client public `medibook-frontend` (PKCE S256).
- Ajouté pour ce service : l'attribut `utilisateur_id`, copié dans le jeton, et le compte `patient2`.
- Comptes de démonstration **fictifs** (mot de passe `password`, à ne jamais réutiliser ailleurs) :

  | Compte | Rôle | `utilisateur_id` |
  |---|---|---|
  | `patient1` | PATIENT | 501 |
  | `patient2` | PATIENT | 502 |
  | `dr.bensalah`, `dr.trabelsi` | MEDECIN | — (relié à son profil par medecins-service) |
  | `admin1` | ADMIN | — |

Keycloak n'importe le realm qu'au premier démarrage : après une modification du fichier, recréer le conteneur (`docker compose up -d --force-recreate keycloak`).

## Tests
| Type | Détail |
|---|---|
| Simulé (MockMvc) | `SecuriteApiTest` : 401, 403 par rôle, patient propriétaire ; `KeycloakJwtConverterTest` |
| Gateway (WebTestClient) | `GatewayDossiersPatientsTest` : 401, ADMIN refusé, patient en lecture seule |
| Réel (Docker) | [tests-integration](tests-integration/README.md) et collection Postman `MediBook-dossiers-patients-service` |
