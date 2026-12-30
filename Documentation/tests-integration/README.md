# Test d'intégration des quatre microservices

Tout est réel : les quatre microservices, la Gateway, Eureka, Keycloak, RabbitMQ, PostgreSQL et MySQL. Rien n'est simulé.

Node.js 22 ou plus, depuis la racine du projet :

```bash
docker compose up -d --build
node Documentation/tests-integration/rendezvous.mjs --suivi
node Documentation/tests-integration/analytique.mjs     # RabbitMQ → analytique-service → tableau de bord
node Documentation/tests-integration/donnees-demo.mjs   # données fictives pour la démonstration (relançable)
node Documentation/tests-integration/integration.mjs --panne
```

Si la pile a été lancée avec `docker compose -p <nom>`, définir aussi `COMPOSE_PROJECT_NAME=<nom>` pour `--panne`.

| Domaine | Ce qui est vérifié |
|---|---|
| Sécurité | Un seul jeton pour les deux services, 401 sans jeton, ADMIN refusé sur les données médicales |
| OpenFeign | Médecin existant 201, inconnu 404, désactivé 404, aucun enregistrement en cas de refus |
| RabbitMQ | `rendezvous.cree` réserve le créneau, `rendezvous.termine` crée le suivi, `rendezvous.annule` libère le créneau |
| Panne | medecins-service arrêté : refus propre, dossiers toujours lisibles, reprise automatique |

Sur une pile de démonstration isolée, prévoir trois créneaux libres futurs et un créneau libre dans les deux prochaines minutes (heure UTC des conteneurs).
Le mode `--suivi` réserve un créneau proche, attend son début, termine le rendez-vous et affiche son identifiant.
Pour tester la consultation liée, définir `RDV_TERMINE` avec cet identifiant avant de lancer `integration.mjs`.
Le mode `--fermeture` de `rendezvous.mjs` désactive puis réactive le patient de démonstration 502.
Le mode `--panne` de `rendezvous.mjs` attend que Médecins soit déjà arrêté et vérifie la réponse 503.
