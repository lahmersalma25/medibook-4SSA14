# Valeur ajoutée : CI/CD, surveillance et Kubernetes

## 1. Intégration continue (GitHub Actions)

Fichier : `.github/workflows/ci.yml`. À chaque push sur `main` ou sur la branche d'un membre, et à chaque pull request, GitHub lance :

| Étape | Ce qui est fait |
|---|---|
| Tests backend | Compilation et tests de chaque microservice, en parallèle |
| Front-end | Tests et build Angular |
| Intégration | Construit toutes les images, démarre la pile avec Docker Compose, puis lance `tests-integration/rendezvous.mjs`, `analytique.mjs`, `integration.mjs --panne`, `monitoring.mjs` et `.github/scripts/verifier-pile.sh` |

L'intégration ne démarre que si tous les tests passent. Aucun service n'y est simulé.
Il s'agit d'intégration continue (CI) : aucun déploiement automatique n'est fait.

## 2. Surveillance (Prometheus et Grafana)

```mermaid
flowchart LR
    DOS[dossiers-patients-service] -->|/actuator/prometheus| P[Prometheus]
    MED[medecins-service] -->|/actuator/prometheus| P
    USR[utilisateurs-service] -->|/actuator/prometheus| P
    RDV[rendezvous-service] -->|/actuator/prometheus| P
    ANA[analytique-service] -->|/actuator/prometheus| P
    MQ[RabbitMQ] -->|/metrics/per-object| P
    P --> G[Grafana]
```

```bash
cd Backend
docker compose -f docker-compose.yml -f docker-compose.monitoring.yml up -d --build
```

Si Docker n'a que 2 Go de mémoire, ajouter `-f docker-compose.leger.yml` après `docker-compose.yml` et fermer les autres
conteneurs ; 3 à 4 Go sont plus confortables.

| Outil | Adresse | Compte |
|---|---|---|
| Prometheus | <http://localhost:9090> | aucun |
| Grafana | <http://localhost:3000> | `admin` / `admin` (démonstration, variable `GRAFANA_PASSWORD`) |

- **Prometheus** interroge chaque service toutes les 10 secondes et garde l'historique 2 jours.
- **Grafana** affiche le tableau « MediBook - Surveillance » : état des services, trafic, erreurs, temps de réponse,
  mémoire, messages RabbitMQ en attente et traités, consultations ajoutées, rendez-vous par action.
- Le tableau « Médecins et Disponibilités » (`docker/grafana/dashboards`) et les alertes `docker/prometheus/alertes.yml`
  de medecins-service sont chargés dans la même pile.
- **Alertes** (`docker/monitoring/alertes.yml`) : service arrêté, erreurs 5xx, messages dans une DLQ. Elles sont visibles
  dans Prometheus, onglet *Alerts* ; aucun e-mail n'est envoyé.

### Indicateurs métier

`ConsultationMetrics` compte les consultations **après** l'enregistrement en base. C'est un simple total : ni patient, ni
donnée médicale. rendezvous-service compte de la même façon les créations, confirmations, annulations et fins de
rendez-vous (`medibook_rendezvous_evenements_total`). Les compteurs repartent de zéro au redémarrage du service.

### Sécurité

`/actuator/prometheus` est lisible sans jeton, comme dans medecins-service : il ne contient que des chiffres techniques.
Seul medecins-service publie un port sur le poste, et la Gateway ne route pas cette adresse. Les autres métriques Actuator
restent réservées à l'ADMIN. Prometheus et Grafana n'écoutent que sur `127.0.0.1`.

## 3. Démonstration

Vérification automatique : `node Documentation/tests-integration/monitoring.mjs`.

1. Ouvrir Grafana, puis ajouter une consultation dans l'application : le compteur augmente.
2. Depuis `Backend/`, `docker compose stop medecins-service` : l'état passe à « ARRÊTÉ », puis l'alerte se déclenche après 30 secondes.
3. `docker compose start medecins-service` : l'état redevient « EN MARCHE ».

## 4. Kubernetes (KillerCoda)

Déploiement de utilisateurs-service et de sa base dans un cluster : deux instances, sondes de santé, reprise après
suppression d'un pod et mise à jour sans coupure. Fichiers et guide : [kubernetes/README.md](kubernetes/README.md).
