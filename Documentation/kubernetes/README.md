# utilisateurs-service dans Kubernetes — valeur ajoutée de Khalil Ben Othmen

[utilisateurs.yaml](utilisateurs.yaml) déploie le microservice et sa base PostgreSQL dans un cluster.
On peut le lancer gratuitement dans le navigateur sur [KillerCoda](https://killercoda.com/playgrounds/scenario/kubernetes),
sans rien installer sur le PC.

## Ce que le fichier contient

| Objet | Rôle |
|---|---|
| `Namespace` medibook | Isole le projet |
| `ConfigMap`, `Secret` | Configuration et mots de passe, séparés de l'image |
| `StatefulSet` PostgreSQL + volume | La base garde ses données si le pod est recréé |
| `Deployment` à 2 instances | Une panne d'instance ne coupe pas le service |
| `Service` | Nom fixe et répartition des requêtes entre les instances |

| Dans Docker Compose | Dans Kubernetes |
|---|---|
| Eureka | `Service` et DNS du cluster |
| Config Server | `ConfigMap` et `Secret` |
| `restart` et `healthcheck` | Sondes `startup`, `liveness` et `readiness` |
| `--scale` | `replicas` et `kubectl scale` |

Seul ce microservice est déployé, sans Keycloak ni RabbitMQ : on montre l'exploitation du service, pas une connexion.
La pile complète reste dans Docker Compose.

## 1. Publier l'image (une seule fois, sur le PC)

Il faut un compte [Docker Hub](https://hub.docker.com). Dans `Backend/`, en remplaçant `COMPTE` :

```powershell
docker login
docker tag medibook/utilisateurs-service:1.0.0 COMPTE/utilisateurs-service:1.0.0
docker push COMPTE/utilisateurs-service:1.0.0
```

L'image devient publique. Elle contient le code compilé et les valeurs de démonstration, aucun vrai mot de passe.

## 2. Déployer sur KillerCoda

Ouvrir l'environnement Kubernetes, puis créer le fichier : taper `cat > utilisateurs.yaml`, coller le contenu, valider
avec Entrée puis Ctrl+D.

```bash
sed -i 's#medibook/utilisateurs-service#COMPTE/utilisateurs-service#' utilisateurs.yaml
kubectl get storageclass          # il en faut une par défaut pour le volume de la base
kubectl apply -f utilisateurs.yaml
kubectl -n medibook rollout status deployment/utilisateurs-service --timeout=5m
kubectl -n medibook get pods -o wide
```

Tant que la base n'est pas prête, une instance peut redémarrer une ou deux fois : c'est normal, Kubernetes réessaie.

## 3. Démonstration (3 minutes)

```bash
# Le service répond, et refuse un appel sans jeton
curl -s localhost:30086/actuator/health/readiness
curl -s -o /dev/null -w '%{http_code}\n' localhost:30086/api/utilisateurs      # 401

# Reprise automatique : supprimer une instance, une autre la remplace
POD=$(kubectl -n medibook get pods -l app=utilisateurs-service -o name | head -1)
kubectl -n medibook delete $POD --wait=false
kubectl -n medibook get pods -w                                                # Ctrl+C pour arrêter

# Montée en charge
kubectl -n medibook scale deployment/utilisateurs-service --replicas=3

# Mise à jour sans coupure, puis retour en arrière
kubectl -n medibook set env deployment/utilisateurs-service TZ=UTC
kubectl -n medibook rollout status deployment/utilisateurs-service
kubectl -n medibook rollout undo deployment/utilisateurs-service

# Les données sont toujours là après la suppression de la base
kubectl -n medibook delete pod postgres-utilisateurs-0
kubectl -n medibook wait --for=condition=ready pod/postgres-utilisateurs-0 --timeout=60s
kubectl -n medibook exec postgres-utilisateurs-0 -- psql -U medibook utilisateurs_db -c 'select id, email, role from utilisateurs'
```

## Questions possibles

- **Liveness ou readiness ?** Liveness en échec : le conteneur est redémarré. Readiness en échec : il reste en vie mais
  ne reçoit plus de requêtes.
- **Pourquoi un StatefulSet pour la base ?** Son nom et son volume restent les mêmes après un redémarrage.
- **Pourquoi `maxUnavailable: 0` ?** Pendant une mise à jour, une ancienne instance n'est retirée que lorsque la nouvelle
  est prête.
- **Le Secret est-il chiffré ?** Non, il est seulement encodé en base64. En production, il ne serait pas dans Git.

## Ce qui a été vérifié

Les réglages (variables, utilisateur non root, système de fichiers en lecture seule, 512 Mo de mémoire) ont été testés
avec deux conteneurs Docker : service prêt en 20 secondes, 346 Mo utilisés, 401 sans jeton. Le déploiement dans un vrai
cluster reste à faire une fois l'image publiée.
