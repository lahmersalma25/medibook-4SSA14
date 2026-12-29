# Test d'intégration Dossiers patients ↔ Médecins

Tout est réel : les deux services, la Gateway, Eureka, Keycloak, RabbitMQ, PostgreSQL et MySQL.
Seuls **utilisateurs-service et rendezvous-service sont simulés** (`stubs-collegues.mjs`), car ils ne sont pas encore dans le dépôt.

Node.js 22 ou plus, depuis la racine du projet :

```bash
docker compose up -d --build
node Documentation/tests-integration/stubs-collegues.mjs        # à laisser ouvert, attendre environ 1 minute
node Documentation/tests-integration/integration.mjs --panne    # dans un autre terminal
```

Si la pile a été lancée avec `docker compose -p <nom>`, définir aussi `COMPOSE_PROJECT_NAME=<nom>` pour `--panne`.

| Domaine | Ce qui est vérifié |
|---|---|
| Sécurité | Un seul jeton pour les deux services, 401 sans jeton, ADMIN refusé sur les données médicales |
| OpenFeign | Médecin existant 201, inconnu 404, désactivé 404, aucun enregistrement en cas de refus |
| RabbitMQ | `rendezvous.cree` réserve le créneau, `rendezvous.termine` crée le suivi, `rendezvous.annule` libère le créneau |
| Panne | medecins-service arrêté : refus propre, dossiers toujours lisibles, reprise automatique |
