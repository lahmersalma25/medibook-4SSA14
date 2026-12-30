# MediBook — plateforme de réservation médicale

Mini-projet du module **Architecture Web Distribuée (MT-41)** — ESPRIT, 4e année, 4SSA14, 2026-2027.

Un patient cherche un praticien et demande un créneau. Le médecin confirme, puis complète le dossier. L'administrateur
gère les comptes et suit l'activité. Chaque domaine métier a son microservice et sa propre base de données.

## Équipe et répartition

| Membre | Microservice | Conception |
|---|---|---|
| Khalil Ben Othmen | `utilisateurs-service` : comptes, rôles, inscription | [Fiche](Documentation/utilisateurs-service.md) |
| Salma Lahmer | `medecins-service` : praticiens, spécialités, créneaux | [Fiche](Documentation/medecins-service.md) |
| Fatma Ben Tarjem | `rendezvous-service` : demande, confirmation, annulation, fin | [Fiche](Documentation/rendezvous-service.md) |
| Hiba Ghrandi | `dossiers-patients-service` : dossiers et consultations | [Fiche](Documentation/dossiers-patients-service.md) |
| Toute l'équipe | `analytique-service` : statistiques et actions conseillées (GraphQL) | [Fiche](Documentation/analytique-service.md) |

## Lancement

Il faut Docker ; la version allégée utilise environ 3,6 Go de mémoire. Depuis la racine du dépôt ou depuis `Backend/` :

```bash
docker compose up -d --build --wait
```

Le premier démarrage construit les images. Les suivants : `docker compose up -d --wait`.
Pour arrêter : `docker compose down` (les données restent ; ajouter `-v` pour repartir de zéro).

Variantes, à lancer depuis `Backend/` :

| Besoin | Fichiers à ajouter à `docker compose` |
|---|---|
| Surveillance Prometheus et Grafana | `-f docker-compose.yml -f docker-compose.monitoring.yml` |
| PC avec peu de mémoire (sans Zipkin, JVM limitées) | `-f docker-compose.yml -f docker-compose.leger.yml` |
| Images déjà publiées, sans compilation (KillerCoda) | `-f docker-compose.hub.yml` |

Si le port 3000 est déjà pris, choisir un autre port pour Grafana : variable `GRAFANA_PORT`.
Si Keycloak existait déjà avec une ancienne version du realm : `docker compose up -d --force-recreate keycloak`.

### Adresses

| Page | Adresse | Accès |
|---|---|---|
| Application | <http://localhost:4200> | comptes ci-dessous |
| Swagger des 4 services REST (l'Analytique est en GraphQL : [schéma](Backend/analytique-service/src/main/resources/graphql/schema.graphqls)) | <http://localhost:8085/swagger-ui.html> | jeton pour les appels protégés |
| Eureka | <http://localhost:8761> | libre |
| Keycloak | <http://localhost:8099> | admin / admin |
| RabbitMQ | <http://localhost:15672> | guest / guest |
| Zipkin (traces) | <http://localhost:9411> | libre |
| Grafana, Prometheus | <http://localhost:3000>, <http://localhost:9090> | admin / admin |

### Comptes de test

Mot de passe commun : `password`. Ces comptes sont fictifs et réservés à la démonstration.

| Compte | Rôle | Personne |
|---|---|---|
| `patient1`, `patient2` | PATIENT | Lina Mansour, Sami Jaziri |
| `dr.bensalah`, `dr.trabelsi` | MEDECIN | Dr Amira Ben Salah, Dr Karim Trabelsi |
| `admin1` | ADMIN | Administrateur |

Des créneaux sont créés au premier démarrage pour les 7 jours ouvrés suivants. Pour ajouter des patients, des dossiers
et des rendez-vous fictifs : `node Documentation/tests-integration/donnees-demo.mjs` (relançable). Un patient peut aussi s'inscrire sur
<http://localhost:4200/inscription>.

## Architecture

```
Angular ──► API Gateway ──► 5 microservices ──► une base par microservice
              │  Keycloak, Eureka, Config Server        │
              └────────────── RabbitMQ ◄────────────────┘
```

[Diagramme complet](Documentation/Diagrams/architecture.md) ·
[séquences des scénarios de la démonstration](Documentation/Diagrams/sequences-demonstration.md)

| Composant | Technologie | Port |
|---|---|---|
| api-gateway | Spring Cloud Gateway, Resilience4j, OAuth2, limite de débit | 8085 |
| eureka-server | Netflix Eureka | 8761 |
| config-server | Spring Cloud Config, fichiers dans `config/` | 8888 |
| utilisateurs-service | Spring Boot 3.5, PostgreSQL 16, API d'administration Keycloak | 8086 |
| medecins-service | Spring Boot 3.5, PostgreSQL 16 | 8081 |
| rendezvous-service | Spring Boot 3.5, PostgreSQL 16 | 8087 |
| dossiers-patients-service | Spring Boot 3.5, MySQL 8.4 | 8084 |
| analytique-service | Spring Boot 3.5, GraphQL, PostgreSQL 16 | 8088 |
| Keycloak | 26.3, realm `medibook` ([export](Documentation/Keycloak/medibook-realm.json)) | 8099 |
| RabbitMQ | 3.13 | 5672 |

## Choix techniques

- **Une base par service.** Aucun service ne lit la base d'un autre. Schémas versionnés par Flyway.
- **OpenFeign quand il faut une réponse** : avant de réserver, Rendez-vous vérifie le compte et réserve le créneau.
  Délai maximal, nouvel essai et coupe-circuit évitent de bloquer en cas de panne.
- **RabbitMQ pour annoncer un fait** : `rendezvous.cree`, `rendezvous.annule`, `rendezvous.termine`,
  `disponibilite.annulee`, `utilisateur.ferme`. Voir les [contrats](Documentation/contrats-evenements-rabbitmq.md).
- **Sécurité en deux niveaux** : la Gateway valide le jeton et le rôle, puis chaque service vérifie de nouveau.
- **Erreurs au même format** (Problem Details, RFC 9457) et identifiant de corrélation transmis entre services.

## Écarts avec la validation 1

| Prévu à la validation 1 | Réalisé | Raison |
|---|---|---|
| Slides hésitant entre « Notifications » et « Dossiers patients » | `dossiers-patients-service` | Le suivi médical apporte plus de valeur métier qu'un envoi de messages |
| « Technologie avancée » du 5ᵉ service non précisée | GraphQL, alimenté par les événements RabbitMQ | Un seul appel pour un tableau de bord dont le contenu varie selon le rôle |
| Arborescence avec `facturation-service` et `notifications-service`, sans `utilisateurs-service` | Les 5 services ci-dessus | La facturation n'est pas dans le périmètre retenu |
| RabbitMQ absent du schéma d'architecture globale | Présent, utilisé par les 5 microservices | Une panne ne bloque pas toute la chaîne |
| Moteur de base non précisé | PostgreSQL, et MySQL pour les dossiers | Chaque service choisit sa base |
| Pas de supervision prévue | Prometheus, Grafana, Zipkin | Voir une panne et suivre une requête entre services |

## Tests

| Module | Commande | Tests |
|---|---|---|
| utilisateurs-service | `mvn test` | 10 |
| medecins-service | `mvn test` (Java 17 : le broker de test ne démarre pas avec Java 25) | 29 |
| rendezvous-service | `mvn test` | 11 |
| dossiers-patients-service | `mvn test` | 47 |
| analytique-service | `mvn test` | 9 |
| api-gateway | `mvn test` | 20 |
| Frontend | `npm test -- --watch=false` | 37 |

Les scénarios sur la pile réelle sont dans [Documentation/tests-integration](Documentation/tests-integration/README.md).
Une [collection Postman](Documentation/Postman) existe pour chacun des cinq microservices.

[GitHub Actions](.github/workflows/ci.yml) lance les tests de tous les modules à chaque push sur `main` ou sur la branche
d'un membre, puis démarre la pile et vérifie les échanges entre services, une panne et la supervision.

## Valeur ajoutée

- Intégration continue, Prometheus et Grafana, images Docker Hub : [détails](Documentation/valeur-ajoutee.md)
- Kubernetes pour `utilisateurs-service` : [guide KillerCoda](Documentation/kubernetes/README.md)

## Structure du dépôt

```
├── Backend/                 8 modules Spring Boot et les fichiers docker-compose
├── Frontend/                application Angular
├── Documentation/
│   ├── Diagrams/            architecture, modèles de données, séquences
│   ├── Keycloak/            export du realm
│   ├── Postman/             une collection par microservice
│   ├── Presentation/        supports des validations 1 et 2
│   ├── kubernetes/          déploiement de utilisateurs-service
│   └── tests-integration/   scénarios sur la pile réelle
├── docker/                  configuration PostgreSQL, Prometheus et Grafana
├── docker-compose.yml       raccourci vers Backend/docker-compose.yml
└── .github/                 intégration continue
```

## Développer un service sans Docker

Java 17 et Maven 3.9. Exemple pour Médecins, avec une base H2 en mémoire :

```bash
cd Backend/medecins-service
mvn spring-boot:run -Dspring-boot.run.profiles=local
```
