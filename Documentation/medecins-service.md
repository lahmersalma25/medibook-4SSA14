# Microservice « Médecins et Disponibilités » — dossier de conception

MediBook · Module Architecture Web Distribuée (MT-41) · ESPRIT 2026-2027
Responsable du microservice : Salma (étudiant 2 dans la répartition de l'équipe).

---

## 1. Responsabilité (bounded context)

Le service gère **qui soigne et quand** : les profils professionnels des praticiens, le référentiel des
spécialités et les créneaux de consultation. Test du « sans le mot *et* » : *il publie l'offre de soins des médecins*.

| Fait partie du contexte | N'en fait pas partie (autre service propriétaire) |
|---|---|
| Profil du médecin (spécialité, ville, cabinet, tarif, durée de consultation) | Compte, mot de passe, rôles → **Utilisateurs** / Keycloak |
| Référentiel des spécialités | Demande et cycle de vie d'un rendez-vous → **Rendez-vous** |
| Créneaux (LIBRE / RESERVEE / BLOQUEE) et règles anti double réservation | Envoi des confirmations → **Notifications** |
| Recherche de praticiens (spécialité, ville, nom, disponibilité) | Indicateurs agrégés → **Analytique** |

Cas d'utilisation couverts (présentation MediBook) : *Rechercher praticien* et *Consulter disponibilités* (patient),
*Gérer disponibilités* (médecin), administration des profils médecins (administrateur).

## 2. Données et choix de la base

**Base : PostgreSQL 16, base dédiée `medecins_db` (conteneur `postgres-medecins`).** MySQL est exclu par contrainte
de projet ; parmi les bases citées par la grille (H2, MongoDB, PostgreSQL) :

- les données sont **relationnelles et contraintes** (médecin → spécialité, médecin → créneaux) ;
- la règle métier critique, *pas de double réservation*, exige des **transactions ACID**, une **contrainte d'unicité**
  `(medecin_id, date_creneau, heure_debut)` et des `CHECK` (`heure_fin > heure_debut`, statut valide) : PostgreSQL les
  garantit au niveau du SGBD, MongoDB ne le ferait qu'au niveau applicatif ;
- les recherches combinent filtres et jointure (spécialité, ville, *a un créneau libre tel jour*) : SQL + index ;
- H2 ne convient pas en production (base embarquée, non partagée entre instances) : il n'est utilisé que pour le profil
  `local` (démarrage sans Docker), en mode compatibilité PostgreSQL.

Le schéma est **versionné par Flyway** (`db/migration/V1__schema_initial.sql`, `V2__specialites_reference.sql`) ;
Hibernate se contente de le valider (`ddl-auto: validate`).

**Database-per-Service** : aucune autre application n'accède à `medecins_db`. Les liens vers d'autres contextes sont des
**références logiques** sans clé étrangère : `medecin.utilisateur_id` (compte Keycloak / Utilisateurs) et
`disponibilite.rendez_vous_id` (rendez-vous). Diagramme : [Diagrams/medecins-service.md](Diagrams/medecins-service.md).

## 3. API REST

Base : `/api` (via la Gateway `http://localhost:8085`). Format JSON, dates ISO 8601, erreurs **Problem Details
(RFC 9457)**. Contrat OpenAPI 3 généré : `/v3/api-docs`, Swagger UI : `/swagger-ui.html`
(et portail unifié sur la Gateway).

| Méthode | URI | Rôle(s) | Succès | Erreurs |
|---|---|---|---|---|
| GET | `/api/specialites` | authentifié | 200 | 401 |
| GET | `/api/specialites/{id}` | authentifié | 200 | 404 |
| POST | `/api/specialites` | ADMIN | 201 + Location | 400, 403, 409 libellé existant |
| PUT | `/api/specialites/{id}` | ADMIN | 200 | 400, 404, 409 |
| DELETE | `/api/specialites/{id}` | ADMIN | 204 | 404, 409 utilisée |
| GET | `/api/medecins?nom=&specialiteId=&ville=&disponibleLe=&page=&size=&sort=` | authentifié | 200 (page) | 400 tri inconnu |
| GET | `/api/medecins/{id}` | authentifié | 200 | 404 (inconnu ou désactivé) |
| GET | `/api/medecins/moi` | MEDECIN | 200 | 404 profil non lié |
| POST | `/api/medecins` | ADMIN | 201 + Location | 400, 409 email/compte, **503 Utilisateurs indisponible** |
| PUT | `/api/medecins/{id}` | ADMIN ou médecin propriétaire | 200 | 400, 403, 404, 409 |
| PATCH | `/api/medecins/{id}/statut` `{actif}` | ADMIN | 200 | 404 |
| DELETE | `/api/medecins/{id}` | ADMIN | 204 | 404, 409 RDV à venir |
| GET | `/api/medecins/{id}/disponibilites?date=` ou `?du=&au=&statut=` | authentifié | 200 | 400 période > 92 j, 404 |
| POST | `/api/medecins/{id}/disponibilites` | médecin propriétaire, ADMIN | 201 + Location | 400 passé/horaires, 403, 409 chevauchement |
| POST | `/api/medecins/{id}/disponibilites/lot` | médecin propriétaire, ADMIN | 201 | 400, 403, 409 rien à créer |
| GET | `/api/disponibilites/{id}` | authentifié | 200 | 404 |
| GET | `/api/disponibilites/{id}/verification` | authentifié (Rendez-vous) | 200 `{reservable}` | 404 |
| PUT | `/api/disponibilites/{id}` | médecin propriétaire, ADMIN | 200 | 403, 409 réservé/chevauchement |
| PATCH | `/api/disponibilites/{id}/statut` `{statut, rendezVousId, motif}` | SERVICE/ADMIN (réserver, libérer) · médecin propriétaire/ADMIN (bloquer, débloquer) | 200 | 400, 403, 404, **409 conflit de réservation** |
| DELETE | `/api/disponibilites/{id}` | médecin propriétaire, ADMIN | 204 | 403, 409 réservé |

Principes appliqués (chapitre 2) : noms au pluriel sans verbe ; filtres, tri et pagination en query string ;
sous-ressource `/medecins/{id}/disponibilites` ; PUT = remplacement complet, PATCH = modification partielle ;
201 + en-tête `Location` ; 204 après suppression ; jamais de trace technique dans les réponses ; API sans état ;
**mise en cache** : chaque GET porte un `ETag`, une requête `If-None-Match` reçoit **304 Not Modified**.

**Minimisation des données** : l'identifiant du rendez-vous qui occupe un créneau (et le motif d'un blocage) n'est
visible que du médecin propriétaire, de l'administrateur et du service Rendez-vous ; un patient voit seulement que le
créneau est `RESERVEE`.

Contrat OpenAPI exporté (source de vérité, importable dans Postman) :
[medecins-service-openapi.json](medecins-service-openapi.json).

## 4. Interactions avec les autres microservices

| Sens | Partenaire | Mode | Données | Justification |
|---|---|---|---|---|
| Appelé | **Rendez-vous** | Synchrone REST (OpenFeign côté Rendez-vous) | `GET /api/disponibilites/{id}/verification` → statut, `reservable` ; `PATCH …/statut` `{RESERVEE, rendezVousId}` | Rendez-vous **a besoin de la réponse pour continuer** (le créneau est-il libre ?) et la réservation doit être atomique : 409 immédiat si déjà pris. |
| Appelant | **Utilisateurs** | Synchrone (OpenFeign `UtilisateurClient`, nom logique `utilisateurs-service` résolu par Eureka) | `GET /api/utilisateurs/{id}` → `roles`, `actif` | À la création d'un profil, on doit savoir tout de suite si le compte existe et porte le rôle MEDECIN. |
| Consommateur | **Rendez-vous** | Asynchrone RabbitMQ : exchange topic `medibook.rendezvous.exchange`, clés `rendezvous.cree`, `rendezvous.annule` → queue `medecins-service.rendezvous.queue` | `{rendezVousId, disponibiliteId, …}` | Annonce d'un fait ; resynchronise le créneau même si l'appel synchrone a été perdu ; découplage temporel. |
| Producteur | **Rendez-vous** | Asynchrone : exchange topic `medibook.medecins.exchange` | `medecin.{cree,modifie,active,desactive,supprime}`, `disponibilite.{reservee,liberee,annulee,conflit}` | `disponibilite.annulee` : le médecin bloque un créneau réservé → Rendez-vous annule, Notifications prévient le patient. `disponibilite.conflit` : compensation (saga). |

Le producteur publie **après le commit** (`@TransactionalEventListener(AFTER_COMMIT)`) : on n'annonce jamais un fait
annulé par un rollback. L'envoi se fait en arrière-plan : RabbitMQ arrêté, la réservation d'un créneau ne ralentit pas,
mais l'événement est seulement journalisé. Le consommateur est **idempotent** (un message peut arriver deux fois) et les messages en échec
après 3 tentatives partent dans une **dead-letter queue** (`medecins-service.rendezvous.dlq`) au lieu d'être perdus ou
rejoués à l'infini. C'est le consumer qui déclare sa queue ; le producer publie toujours vers un exchange.

### Comportement en cas de panne

| Panne | Comportement prévu |
|---|---|
| **Utilisateurs** lent ou en panne | Timeout (connexion 2 s, lecture 3 s) → **Retry** 3 tentatives avec back-off exponentiel, uniquement sur erreurs transitoires (5xx, réseau) → **circuit breaker** Resilience4j (ouvert à 50 % d'échecs sur 10 appels, 20 s) → repli : **503** Problem Details, rien n'est enregistré. Un 404 distant n'est pas une panne : 400 « compte inexistant ». Le retry du LoadBalancer est désactivé pour éviter les retries en cascade. L'état du circuit est visible dans `/actuator/health` sans rendre le service DOWN. |
| **RabbitMQ** indisponible | L'opération métier reste valide (déjà commitée) ; l'échec de publication est journalisé. Les messages entrants attendent dans la queue durable jusqu'au retour du service. Amélioration possible : *Transactional Outbox*. |
| **medecins-service** indisponible (vu de l'extérieur) | La Gateway répond 503 via son circuit breaker et sa route de repli `/fallback/medecins-service` ; Rendez-vous doit appliquer timeout + retry + circuit breaker sur ses appels Feign et refuser la réservation plutôt que l'enregistrer sans vérification. |
| **PostgreSQL** indisponible | `/actuator/health` passe DOWN ; avec `eureka.client.healthcheck.enabled=true`, l'instance est marquée DOWN dans Eureka et n'est plus proposée aux appelants. |
| Deux réservations simultanées | Verrou optimiste (`@Version`) + statut vérifié dans la transaction + contrainte unique → la seconde reçoit **409**. Une même réservation rejouée (même `rendezVousId`) est idempotente (200). |

## 5. Sécurité (Keycloak)

- Realm `medibook`, rôles **ADMIN, MEDECIN, PATIENT, SERVICE** ; client public `medibook-frontend` (Angular),
  client confidentiel `api-gateway`, client `rendezvous-service` à compte de service portant le rôle SERVICE
  (grant *client credentials* pour les appels inter-services). Export : `Documentation/Keycloak/medibook-realm.json`.
- **Gateway** (1er contrôle) : validation du JWT (signature via JWKS, issuer, expiration) et règles par URL/méthode.
- **Microservice** (2e contrôle) : resource server qui revalide le JWT, convertit `realm_access.roles` et
  `resource_access.*.roles` en `ROLE_xxx`, puis `@PreAuthorize` par méthode et **contrôle de propriété**
  (un médecin ne gère que son profil et ses créneaux : `jwt.sub == medecin.utilisateurId`).
- 401 (jeton absent/expiré/invalide) et 403 (rôle ou propriété insuffisants) au format Problem Details ; session
  `STATELESS` ; le jeton et le `X-Correlation-Id` sont relayés dans les appels Feign.

## 6. Découverte, configuration, observabilité

- **Eureka** : enregistrement sous le nom logique `MEDECINS-SERVICE`, heartbeat 30 s, `prefer-ip-address`,
  statut Actuator publié dans Eureka (`eureka.client.healthcheck.enabled=true`).
- **Config Server** : `spring.config.import=optional:configserver:` ; fichiers `config/medecins-service.yml`,
  `-docker.yml`, `-local.yml` (paramètres métier, résilience). **Rechargement à chaud** : après modification sur le
  Config Server, `POST /actuator/refresh` (rôle ADMIN) re-lie `MedibookProperties` sans redémarrage — d'où une classe
  mutable plutôt qu'un record, que Spring Cloud ne peut pas re-lier.
- **Actuator** : `health` (avec *liveness*/*readiness*, composant métier `planning`, état des circuit breakers),
  `info` (build, Java, OS), `metrics`, `prometheus`. Les endpoints de diagnostic sont réservés à l'ADMIN.
- **Logs** : identifiant de corrélation `X-Correlation-Id` généré par la Gateway, placé dans le MDC, renvoyé au client
  et propagé dans OpenFeign et dans les en-têtes RabbitMQ. Sous Docker, logs **structurés JSON** (format ECS).
- **Traces distribuées** (3e pilier) : Micrometer Tracing (Brave) + **Zipkin** (`http://localhost:9411`). La trace
  traverse Gateway → service → appels Feign → messages RabbitMQ (observation activée sur le template et le listener) ;
  `traceId`/`spanId` apparaissent dans chaque ligne de log. Vérifié : même `traceId` dans les logs de la Gateway et du
  service pour une même requête.

- **Supervision** (`docker-compose.monitoring.yml`) : **Prometheus** trouve les instances de `medecins-service` dans
  Eureka et lit `/actuator/prometheus` toutes les 10 s ; **Grafana** affiche le tableau de bord « Médecins et
  Disponibilités » (requêtes, erreurs 5xx, temps de réponse, conflits 409, mémoire, connexions, circuit breaker).
  Trois alertes Prometheus : service indisponible, plus de 5 % d'erreurs 5xx, circuit vers Utilisateurs ouvert.
- **Intégration continue** (`.github/workflows/ci.yml`) : tests de tous les modules, puis démarrage de la pile Docker
  et contrôle par `.github/scripts/verifier-pile.sh`.

*Activité de veille (chapitre 4) — équivalents d'Actuator :* Node.js — `express-actuator` (`/health`, `/info`,
`/metrics`) ou `@godaddy/terminus` pour les sondes, `prom-client` pour `/metrics` Prometheus, `eureka-js-client` pour
l'enregistrement ; Python — `py-healthcheck` / `fastapi-health` pour `/health`, `prometheus-fastapi-instrumentator` ou
`prometheus_client` pour `/metrics`, `py-eureka-client` pour Eureka. Différence principale : ces bibliothèques ne
fournissent pas d'auto-configuration ni d'indicateurs prêts à l'emploi (base, disque, broker) : chaque check est codé.

*Rate limiting (chapitre 5, « rate limiting différencié selon les profils clients ») :* filtre `RequestRateLimiter`
de Spring Cloud Gateway sur la route `medecins-service`, avec un algorithme du seau à jetons par utilisateur
(`ProfilRateLimiter`). La clé est `PROFIL:subject` du JWT (`ANONYME:ip` sans jeton), et les limites dépendent du
rôle : PATIENT et MEDECIN 30 requêtes en rafale puis 10/s, ADMIN 60 puis 20/s, SERVICE (Rendez-vous) 200 puis
100/s, défaut 10 puis 2/s. Au-delà : **429 Too Many Requests** avec `Retry-After` et `X-RateLimit-*`. Désactivable
avec `RATE_LIMIT_ENABLED=false`. Les compteurs sont en mémoire, ce qui suffit pour la Gateway unique du compose ;
avec plusieurs instances de Gateway il faudrait des compteurs partagés (`RedisRateLimiter`).

*Atelier Gateway — load balancing :* Spring Cloud LoadBalancer utilise **Round Robin** par défaut. L'algorithme
**Random** est implémenté pour `medecins-service` seulement (`RandomLoadBalancerConfig`), activable par
`LB_RANDOM=true`. Démonstration : `docker compose up -d --scale medecins-service=2` (le service est sans état et
n'a pas de `container_name`, ses instances s'enregistrent séparément dans Eureka).

## 7. Tests (pyramide de tests, chapitre 5)

`mvn test` dans `Backend/medecins-service` — **29 tests, sans Docker** (Java 17) :

| Classe | Niveau | Ce qui est vérifié |
|---|---|---|
| `DisponibiliteServiceTest` | Unitaire (JUnit 5 + Mockito, horloge figée) | génération de planning, limites, créneau passé, conflit, idempotence des annulations |
| `KeycloakRolesConverterTest` | Unitaire | lecture des rôles realm + client |
| `ConfigurationRefreshTest` | Intégration | nouvelle valeur de configuration prise en compte à chaud (EnvironmentChangeEvent) |
| `MedecinsApiIntegrationTest` | Intégration HTTP sur **vrai PostgreSQL** embarqué (migrations Flyway) | 200/201/204/304/400/401/403/404/409, Location, ETag, pagination, propriété, minimisation, anti double réservation (dont **8 réservations simultanées : 1 succès, 7 × 409**), événements après commit, OpenAPI |
| `UtilisateurClientResilienceTest` | Intégration OpenFeign + **WireMock** | relais du jeton, 404 métier, retry 3×, timeout, ouverture du circuit, repli 503 |
| `EvenementPublisherTest` | Unitaire | un broker injoignable ne bloque pas l'appelant, l'envoi suivant part |
| `RabbitMessagingIntegrationTest` | Intégration sur **vrai broker AMQP 0-9-1** embarqué | consommation `rendezvous.cree/annule`, idempotence, conflit, publication `disponibilite.*`, message illisible rejeté sans bloquer la file |

La Gateway a ses propres tests, **11 au total** : `GatewaySecurityTest` (401, 403, repli 503, conversion des rôles,
chargement du load balancer Random), `ProfilRateLimiterTest` (rafale, recharge, isolation par utilisateur et par
profil, purge des seaux inactifs, choix du profil), `GatewayRateLimitTest` (429 sur la route réelle).

Vérifications manuelles effectuées en plus, avec un **vrai Keycloak 26.3.1** et le realm importé : jetons des 5 comptes,
401/403/201/409 à travers la Gateway, second contrôle des rôles en contournant la Gateway, ETag → 304, propagation de
trace Gateway → service. Puis, avec le service en **profil `docker`** sur un vrai PostgreSQL : logs JSON ECS,
migrations Flyway, surcharges `-docker.yml` du Config Server ; **rafale de 60 requêtes d'un patient : 52 acceptées,
8 refusées en 429** ; **rechargement à chaud** d'une règle métier (200 devient 400 sans redémarrage) ; **arrêt de
PostgreSQL** : health `db` et `planning` DOWN, instance DOWN dans Eureka en 24 s, Gateway en repli 503. Non exécutés faute de Docker sur le poste de développement : `docker compose up`, et la
dead-letter queue sur un vrai RabbitMQ.

## 8. Correspondance avec le cours et la grille

| Chapitre / critère | Mise en œuvre dans ce microservice |
|---|---|
| Ch. 1 – REST, systèmes distribués | API RESTful sans état, client-serveur, système en couches (Gateway) |
| Ch. 2 – API REST | ressources/URI, méthodes et idempotence, codes de statut, Problem Details, ETag/304, OpenAPI/Swagger |
| Ch. 3 – Microservices | contexte borné, responsabilité unique, base privée, communication par API, déploiement indépendant (image Docker), stateless donc scalable horizontalement, saga par compensation |
| Ch. 4 – Eureka + observabilité | client Eureka, Actuator (health/liveness/readiness, info, metrics, prometheus), HealthIndicator métier, healthcheck Eureka, logs corrélés, traces Zipkin |
| Ch. 5 – Gateway + documentation | routes `lb://`, Round Robin / Random, **rate limiting différencié par profil (429)**, circuit breaker + fallback, retry GET, timeouts, CORS, corrélation, Swagger agrégé, contrat OpenAPI exporté, pyramide de tests |
| Ch. 6 – Synchrone | OpenFeign + LoadBalancer + timeouts + Retry + CircuitBreaker |
| Ch. 7 – Asynchrone | RabbitMQ : exchanges topic, queue durable, DLQ, producer/consumer, JSON |
| Ch. 8 – Sécurité | Keycloak, JWT, rôles, 401/403, double contrôle Gateway + service, compte de service |
| Ch. 9 – Conteneurisation | Dockerfile multi-étapes (JRE, non root), docker-compose avec healthchecks, volume, réseau et dépendances, `--scale`, images nommées pour Docker Hub (`DOCKERHUB_USER`), `docker-compose.hub.yml` sans build pour KillerCoda |
| I1 – Conception | responsabilités, entités, choix de base justifié, API complète (§1–3) |
| I2 – Interactions | appelés/appelants, données, modes justifiés, pannes (§4) |
| I3 – Projet | projet Spring Boot dans `Backend/medecins-service`, compile, démarre, testé |

## 9. Préparation aux questions individuelles (critère I4)

**Pourquoi ce périmètre est-il un contexte borné ?** Il a son propre vocabulaire (praticien, spécialité, créneau,
statut LIBRE/RESERVEE/BLOQUEE) et une seule raison de changer : l'offre de soins. Le « rendez-vous » n'y existe que
comme un identifiant ; son cycle de vie appartient au service Rendez-vous.

**Pourquoi une base par service, et que se passe-t-il sans jointure ?** Pour que chaque service évolue et se déploie
seul (sinon : monolithe distribué). Quand Rendez-vous a besoin d'un créneau, il appelle l'API ; il peut garder une copie
locale (date, heure, nom du médecin) au moment de la réservation.

**API Gateway ou Eureka ?** Eureka est un annuaire : il ne voit passer aucune requête métier. La Gateway est le point
d'entrée unique : elle reçoit la requête, valide le jeton, demande à Eureka (via le LoadBalancer) les instances de
`medecins-service` et en choisit une (Round Robin).

**Synchrone ou asynchrone ?** Synchrone quand l'appelant a besoin de la réponse pour continuer (Rendez-vous doit savoir
si le créneau est libre ; je dois savoir si le compte est un médecin). Asynchrone pour annoncer un fait
(`disponibilite.annulee`) : l'émetteur n'attend pas, les consommateurs peuvent être hors ligne.

**Que se passe-t-il si Utilisateurs tombe ?** Timeout puis 3 tentatives, puis le circuit s'ouvre et les appels échouent
tout de suite ; la création renvoie 503 sans rien enregistrer. Mon service reste UP : le reste de l'API fonctionne.

**Comment empêchez-vous une double réservation ?** Le statut est vérifié dans la transaction, le verrou optimiste
(`version`) fait échouer la seconde écriture concurrente, et la contrainte unique protège en dernier recours : la
seconde demande reçoit 409. Testé avec 8 requêtes simultanées.

**401 ou 403 ?** 401 : pas de jeton valide (qui es-tu ?). 403 : jeton valide mais rôle ou propriété insuffisants
(as-tu le droit ?) — par exemple un médecin qui modifie le planning d'un autre.

**Pourquoi PostgreSQL ?** Données relationnelles, contraintes d'unicité et CHECK appliquées par le SGBD, transactions
ACID pour la réservation, recherches multicritères indexées.
