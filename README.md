# MediBook — plateforme de réservation médicale

Mini-projet du module **Architecture Web Distribuée (MT-41)** — ESPRIT, 4e année, 2026-2027.

Les patients recherchent un praticien et consultent ses disponibilités, les médecins organisent leurs créneaux et
leurs rendez-vous, l'administrateur supervise la plateforme. L'application est découpée en microservices, un par
domaine métier, chacun avec sa propre base de données.

## Équipe et répartition

| Membre | Microservice |
|---|---|
| Khalil Ben Othmen | **Gestion des Utilisateurs (`utilisateurs-service`)** — implémenté dans ce dépôt |
| Salma Lahmer | **Médecins et Disponibilités (`medecins-service`)** — implémenté dans ce dépôt |
| Fatma Ben Tarjem | [Rendez-vous (`rendezvous-service`)](Documentation/rendezvous-service.md) |
| Hiba Ghrandi | **Gestion des Dossiers Patients (`dossiers-patients-service`)** — implémenté dans ce dépôt |
| Collectif | [Analytique et aide à la décision (`analytique-service`)](Documentation/analytique-service.md), infrastructure |

## Architecture

```
Angular ──► API Gateway (:8085) ──lb://──► microservices Spring Boot ──► une base par service
                │  JWT Keycloak (:8099)        │  Eureka (:8761) · Config Server (:8888)
                └──────────────────────────────┴─► RabbitMQ (:5672) pour les événements
```

Diagramme complet : [Documentation/Diagrams/architecture.md](Documentation/Diagrams/architecture.md) ·
dossier de conception du microservice Médecins :
[Documentation/medecins-service.md](Documentation/medecins-service.md) ·
du microservice Dossiers patients : [Documentation/dossiers-patients-service.md](Documentation/dossiers-patients-service.md) ·
du microservice Utilisateurs : [Documentation/utilisateurs-service.md](Documentation/utilisateurs-service.md).

| Composant | Technologie | Port |
|---|---|---|
| API Gateway | Spring Cloud Gateway (WebFlux), Resilience4j, Spring Security OAuth2, rate limiting par profil | 8085 |
| Découverte | Netflix Eureka | 8761 |
| Configuration | Spring Cloud Config Server (backend native) | 8888 |
| Identité | Keycloak 26.3 (realm `medibook`) | 8099 |
| Messagerie | RabbitMQ 3.13 (management : 15672) | 5672 |
| Traces | Zipkin 3 (Micrometer Tracing) | 9411 |
| medecins-service | Spring Boot 3.5, Java 17, PostgreSQL 16, Flyway, OpenFeign, AMQP | 8081 |
| dossiers-patients-service | Spring Boot 3.5, Java 17, MySQL 8.4, OpenFeign, AMQP | 8084 (interne, via la Gateway) |
| rendezvous-service | Spring Boot 3.5, Java 17, PostgreSQL 16, Flyway, OpenFeign, AMQP | 8087 (interne, via la Gateway) |
| analytique-service | Spring Boot 3.5, Java 17, PostgreSQL 16, Flyway, AMQP | 8088 (interne, via la Gateway) |
| utilisateurs-service | Spring Boot 3.5, Java 17, PostgreSQL 16, Flyway, API d'administration Keycloak, AMQP | 8086 (interne, via la Gateway) |

## Structure du dépôt

```
MediBook/
├── Backend/
│   ├── medecins-service/      microservice Médecins et Disponibilités
│   ├── dossiers-patients-service/  microservice Dossiers patients
│   ├── utilisateurs-service/  microservice Gestion des Utilisateurs
│   ├── rendezvous-service/    microservice Rendez-vous
│   ├── analytique-service/    microservice partagé : indicateurs et conseils
│   ├── api-gateway/           point d'entrée unique
│   ├── eureka-server/         annuaire des services
│   └── config-server/         configuration centralisée (config/*.yml)
├── Frontend/                  application Angular
├── Documentation/
│   ├── Presentation/          support de la validation 1
│   ├── Diagrams/              architecture, modèle de données, séquences (Mermaid)
│   ├── Postman/               collection de démonstration
│   ├── Dossier-technique-medecins-service.docx   dossier technique (Word)
│   ├── medecins-service.md    dossier de conception du microservice Médecins
│   ├── dossiers-patients-service.md  dossier de conception du microservice Dossiers patients
│   ├── utilisateurs-service.md  dossier de conception du microservice Utilisateurs
│   ├── rendezvous-service.md    conception du microservice Rendez-vous
│   └── tests-integration/     test réel Dossiers patients ↔ Médecins
├── docker/                    realm Keycloak, script d'init PostgreSQL, configuration Prometheus et Grafana
├── .github/                   intégration continue (GitHub Actions)
├── docker-compose.yml
├── docker-compose.monitoring.yml  supervision Prometheus + Grafana
├── docker-compose.hub.yml     variante Docker Hub / KillerCoda
└── README.md
```

## Lancement

### Avec Docker (environnement complet)

```bash
docker compose up -d --build
```

Sur un poste avec peu de mémoire (Docker Desktop à 2 Go), JVM plafonnées et sans Zipkin :

```bash
docker compose -f docker-compose.yml -f docker-compose.leger.yml up -d --build
```

Avec la surveillance Prometheus + Grafana (Grafana : admin / admin, [valeur ajoutée](Documentation/valeur-ajoutee.md)) :

```bash
docker compose -f docker-compose.yml -f docker-compose.monitoring.yml up -d --build
```

Puis : application <http://localhost:4200> · Eureka <http://localhost:8761> · Swagger unifié <http://localhost:8085/swagger-ui.html> ·
Keycloak <http://localhost:8099> (admin / admin) · RabbitMQ <http://localhost:15672> (guest / guest) ·
Zipkin <http://localhost:9411> (traces).

Plusieurs instances du service : `docker compose up -d --scale medecins-service=2`. Publication sur Docker Hub :
`DOCKERHUB_USER=<compte> docker compose build`, puis `docker compose push` ; exécution sur KillerCoda avec
`docker-compose.hub.yml` (aucun build).

Comptes du realm `medibook` (mot de passe `password`) : `admin1` (ADMIN), `dr.bensalah` et `dr.trabelsi` (MEDECIN),
`patient1` et `patient2` (PATIENT) ; client à compte de service `rendezvous-service` (rôle SERVICE, secret
`medibook-rendezvous-secret`). Des médecins et créneaux de démonstration sont créés au premier démarrage.

Un patient peut aussi créer son compte : `POST http://localhost:8085/api/auth/inscription`.
Si Keycloak tournait déjà avant l'ajout de `utilisateurs-service`, le recréer pour relire le realm :
`docker compose up -d --force-recreate keycloak`.

Obtenir un jeton puis appeler l'API :

```bash
TOKEN=$(curl -s -d grant_type=password -d client_id=medibook-frontend -d username=patient1 -d password=password \
  http://localhost:8099/realms/medibook/protocol/openid-connect/token | jq -r .access_token)
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8085/api/medecins?specialiteId=2"
```

La collection [Documentation/Postman](Documentation/Postman/MediBook-medecins-service.postman_collection.json)
déroule le scénario complet (jetons, recherche, créneaux, réservation, double réservation 409…).
Celle des [Utilisateurs](Documentation/Postman/MediBook-utilisateurs-service.postman_collection.json) couvre l'inscription,
la connexion, les droits et l'administration des comptes, puis supprime les comptes qu'elle a créés.

### Sans Docker (développement du microservice)

Java 17+ et Maven 3.9 :

```bash
cd Backend/eureka-server   && mvn spring-boot:run      # optionnel
cd Backend/config-server   && mvn spring-boot:run      # optionnel
cd Backend/medecins-service && mvn spring-boot:run -Dspring-boot.run.profiles=local
cd Backend/api-gateway     && mvn spring-boot:run      # optionnel
```

Le profil `local` utilise H2 en mode PostgreSQL et désactive la consommation RabbitMQ. Les jetons sont attendus
d'un Keycloak sur `localhost:8099` (realm `medibook`).

### Tests

```bash
cd Backend/medecins-service && mvn test   # 28 tests : PostgreSQL et broker AMQP embarqués, WireMock
cd Backend/dossiers-patients-service && mvn test   # 47 tests : H2, faux serveur HTTP, sécurité, messages
cd Backend/api-gateway      && mvn test   # 20 tests : sécurité, repli, rate limiting
cd Backend/rendezvous-service && mvn test   # 6 tests
cd Backend/analytique-service && mvn test   # 5 tests
cd Backend/utilisateurs-service && mvn test   # 10 tests : règles métier, droits, contrat JSON, Swagger
cd Frontend                 && npm test -- --watch=false   # 37 tests
```

### Intégration continue

À chaque push sur `main` ou sur la branche d'un membre, et à chaque pull request, [GitHub Actions](.github/workflows/ci.yml) lance les
tests de tous les modules, puis démarre la pile Docker et contrôle les échanges entre services, une panne, les codes 200, 401 et 403, Prometheus et Grafana.

## Choix techniques principaux

- **Une base par service** ; pour Médecins : PostgreSQL (contraintes d'unicité, transactions ACID contre la double
  réservation, recherches multicritères), schéma versionné par Flyway.
- **Synchrone (OpenFeign)** quand l'appelant a besoin de la réponse pour continuer (Rendez-vous vérifie et réserve un
  créneau ; Médecins vérifie un compte) avec timeout, retry et circuit breaker.
- **Asynchrone (RabbitMQ)** pour annoncer un fait (`rendezvous.cree`, `disponibilite.annulee`…), avec consommation
  idempotente et dead-letter queue.
- **Sécurité en deux niveaux** : la Gateway valide le JWT Keycloak et filtre par rôle ; chaque service revalide et
  applique des règles fines (propriété des ressources).
- **Erreurs normalisées** (Problem Details, RFC 9457), documentation OpenAPI générée, identifiant de corrélation
  propagé de bout en bout.
