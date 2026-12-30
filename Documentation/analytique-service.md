# Analytique et aide à la décision — microservice partagé

## Besoin

L'administrateur supervise la plateforme sans accès aux données médicales. Ce service lui donne des chiffres
agrégés (rendez-vous, annulations, consultations, jours et heures chargés) et des conseils expliqués.

## Fonctionnement

1. `rendezvous-service` et `dossiers-patients-service` publient déjà leurs événements dans RabbitMQ.
2. `analytique-service` les reçoit dans sa file `analytique.evenements.queue`, sans que les autres services changent.
3. Il enregistre dans sa base `analytique_db` : type, numéro, médecin et dates. **Jamais** le patient ni le motif.
4. Il calcule les indicateurs et les conseils à la demande.

- `eventId` est la clé primaire : un message reçu deux fois n'est compté qu'une fois.
- Un message invalide part directement dans `analytique.dlq`. Une panne technique est réessayée 3 fois avant.
- Si le service est arrêté, les messages attendent dans la file.
- Les événements publiés avant sa première installation ne sont pas connus : les chiffres commencent à cette date.

## API (rôle ADMIN)

| Méthode et chemin | Réponse |
|---|---|
| GET `/api/analytique/indicateurs?jours=30` | Totaux, taux d'annulation, détail par médecin, par jour et par heure |
| GET `/api/analytique/recommandations?jours=30` | Conseils avec les chiffres qui les expliquent |

`jours` va de 1 à 365. Codes : 200, 400, 401 (sans jeton), 403 (autre rôle), 503 (service arrêté, repli de la Gateway).

## Règles des conseils

Ce sont des seuils simples, pas de l'intelligence artificielle. Aucun conseil n'est donné sous 5 rendez-vous.

| Condition | Conseil |
|---|---|
| Au moins 30 % d'annulations pour un médecin | Vérifier son planning |
| Un médecin reçoit au moins 50 % des rendez-vous maintenus | Ouvrir des créneaux ou orienter vers un confrère |
| Un jour reçoit au moins 35 % des rendez-vous maintenus | Ouvrir plus de créneaux ce jour-là |

## Tests

- `mvn test` : 5 tests, avec des messages simulés et H2.
- `node Documentation/tests-integration/analytique.mjs` : test réel sur Docker, de la réservation au tableau de bord.
