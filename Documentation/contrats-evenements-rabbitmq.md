# Contrats d'événements RabbitMQ — dossiers-patients-service

Les messages sont en JSON (`content_type: application/json`) et les exchanges sont `topic` et durables.
Les champs inconnus sont ignorés à la réception.

## 1. Événement consommé : rendez-vous terminé (publié par rendezvous-service — Fatma)

| Élément | Valeur |
|---|---|
| Exchange | `medibook.rendezvous.exchange` (topic, durable) — **à confirmer avec Fatma** |
| Routing key | `rendezvous.termine` |
| Queue (déclarée par mon service) | `dossiers-patients.rendezvous-termine.queue` (durable, DLX `dossiers-patients.dlx`) |
| Queue des messages en échec | `dossiers-patients.dlq` |

```json
{
  "eventId": "6f1c2c1e-0b7a-4d1e-9a51-1b2a3c4d5e6f",
  "rendezVousId": 5001,
  "patientId": 101,
  "medecinId": 205,
  "dateRendezVous": "2026-12-10T10:00:00",
  "statut": "TERMINE",
  "occurredAt": "2026-12-10T10:45:00"
}
```

Traitement :
- Un suivi est créé dans `suivis_rendez_vous`. Il est consultable via `GET /api/dossiers-patients/{id}/suivis-rendez-vous`.
- Statut du suivi :
  - `A_DOCUMENTER` : le patient a un dossier ;
  - `DOSSIER_ABSENT` : pas encore de dossier ; le suivi est rattaché automatiquement à la création du dossier ;
  - `DOCUMENTE` : une consultation est (ou sera) enregistrée pour ce rendez-vous.
- **Idempotence :** `rendezVousId` est unique, donc un événement reçu deux fois n'est traité qu'une fois.
- Un statut différent de `TERMINE` est ignoré.
- Un message incomplet (sans `rendezVousId` ou `patientId`) part en DLQ sans boucle de retraitement.
- En cas d'erreur technique, il y a 3 tentatives, puis passage en DLQ.

## 2. Événement publié : consultation ajoutée (pour analytique-service — équipe)

| Élément | Valeur |
|---|---|
| Exchange (déclaré par mon service) | `medibook.dossiers.exchange` (topic, durable) |
| Routing key | `consultation.ajoutee` |
| Queue | à déclarer et lier par **analytique-service** (ex. `analytique.consultation-ajoutee.queue`) |
| `message_id` | `eventId`, pour la déduplication côté consommateur |

```json
{
  "eventId": "a4e1d1b0-2f43-4c55-8a0e-9a0d2b1c3e4f",
  "type": "CONSULTATION_AJOUTEE",
  "consultationId": 42,
  "medecinId": 205,
  "avecRendezVous": true,
  "dateConsultation": "2026-12-10T10:30:00",
  "occurredAt": "2026-12-10T10:31:02"
}
```

**Aucune donnée médicale sensible** : pas de diagnostic, traitement, observations, motif ni `patientId`. Un test automatisé le vérifie.

L'événement est publié **après le commit** en base. Si RabbitMQ est indisponible, la consultation reste enregistrée et l'échec est journalisé (pas de pattern outbox, hors programme).

## 3. Test manuel avec RabbitMQ Management (http://localhost:15672, guest/guest en local)

1. **Consumer :**
   - Exchanges → `medibook.rendezvous.exchange` → *Publish message*.
   - Routing key `rendezvous.termine`, propriété `content_type = application/json`, payload JSON ci-dessus (avec un `patientId` qui a un dossier).
   - Puis `GET http://localhost:8085/api/dossiers-patients/{id}/suivis-rendez-vous` doit afficher le suivi `A_DOCUMENTER`.
   - Publier **le même message** une 2e fois : toujours un seul suivi (idempotence).
2. **DLQ :** publier `{"eventId":"x"}`. Le message doit apparaître dans `dossiers-patients.dlq`.
3. **Producer :**
   - Queues → *Add queue* `test.analytique`.
   - La lier à `medibook.dossiers.exchange` avec la clé `consultation.ajoutee`.
   - Ajouter une consultation, puis *Get messages* sur `test.analytique`.
   - Le JSON ne doit contenir aucune donnée médicale.

## Test réel sur Docker
Voir [tests-integration](tests-integration/README.md). L'événement « rendez-vous terminé » y est publié par l'API Management : rendezvous-service n'est pas encore dans le dépôt.

medecins-service écoute le même exchange avec d'autres clés (`rendezvous.cree`, `rendezvous.annule`) : chaque service a sa propre file.
