# Équivalents de Spring Boot Actuator sous Node.js et Python

Activité du chapitre 4 (Service Discovery et observabilité) — MediBook, AWD 2026-2027.
Recherche documentaire uniquement : aucun microservice Node.js ou Python n'a été créé.

## Référence : Spring Boot Actuator (utilisé dans dossiers-patients-service)

| Endpoint | Informations |
|---|---|
| `/actuator/health` | État global + composants (base de données, disque, Eureka) |
| `/actuator/info` | Nom, description, version (build-info), version Java |
| `/actuator/metrics` | Liste des métriques Micrometer (JVM, CPU, HTTP, pool Hikari…) |
| `/actuator/metrics/{nom}` | Valeur d'une métrique (ex. `jvm.memory.used`, `process.cpu.usage`) |

Exposition choisie : `health,info,metrics` seulement (`env`, `beans`, `configprops` non exposés → 404).

## Node.js

| Bibliothèque | Endpoints | Informations exposées |
|---|---|---|
| **express-actuator** (Express) | `/health`, `/info`, `/metrics` (préfixe configurable) | Statut UP, infos `package.json` + git, mémoire et uptime du process |
| **@godaddy/terminus** | `/health` (+ arrêt propre) | Résultat de vérifications personnalisées (BD, cache…) |
| **prom-client** | `/metrics` (format Prometheus) | Heap V8, event loop lag, GC, CPU, compteurs HTTP personnalisés |
| **@nestjs/terminus** (NestJS) | `/health` | Indicateurs prêts à l'emploi : TypeORM/Mongoose, disque, mémoire, HTTP |
| **eureka-js-client** | — (client) | Enregistrement d'un service Node.js dans Eureka |

## Python

| Bibliothèque | Endpoints | Informations exposées |
|---|---|---|
| **py-healthcheck** (Flask) | `/healthcheck`, `/environment` | Résultat de vérifications personnalisées, variables d'environnement |
| **fastapi-health** (FastAPI) | `/health` | Résultat de fonctions de vérification (BD, services externes) |
| **prometheus-client** / **prometheus-fastapi-instrumentator** | `/metrics` | CPU, mémoire, GC Python, latence et nombre de requêtes HTTP |
| **django-health-check** (Django) | `/ht/` | BD, cache, stockage, Celery |
| **py-eureka-client** | — (client) | Enregistrement d'un service Python dans Eureka |

## Différences avec Spring Boot Actuator

| Critère | Spring Boot Actuator | Node.js / Python |
|---|---|---|
| Intégration | Un seul starter, auto-configuration | Plusieurs bibliothèques à assembler |
| Indicateurs de santé | Automatiques (BD, disque, Eureka, RabbitMQ…) | Écrits à la main ou via plugins du framework |
| Métriques | Micrometer intégré, nombreuses métriques par défaut | prom-client / prometheus-client, à configurer |
| Info applicative | `info`, build-info, git, Java | Souvent limité à `package.json` / version |
| Sécurité de l'exposition | Liste blanche `management.endpoints.web.exposure.include` | À gérer soi-même (routes, middleware) |
| Endpoints avancés | `env`, `beans`, `loggers`, `threaddump`, `heapdump` | Rarement disponibles |
| Service Discovery | Spring Cloud Netflix Eureka natif | Clients tiers (eureka-js-client, py-eureka-client) |

**Conclusion :** Node.js et Python couvrent `health` et `metrics`, mais en assemblant plusieurs bibliothèques. Actuator offre une solution unifiée, auto-configurée et sécurisable par configuration, adaptée à l'écosystème Spring Cloud du projet.
