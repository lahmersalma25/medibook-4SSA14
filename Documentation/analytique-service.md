# Analytique et aide à la décision — microservice partagé

Service conçu par l'équipe. Il répond à une question que les quatre autres ne peuvent pas traiter seuls :
**que faut-il corriger dans l'organisation du cabinet ?**

## Besoin

| Qui | Ce qu'il voit |
|---|---|
| Administrateur | L'activité de tous les médecins, ou d'un seul |
| Médecin | Uniquement ses propres chiffres |
| Patient | Rien (403) |

Le tableau de bord donne les totaux, les rendez-vous par jour, l'activité par praticien, les heures les plus demandées
et des **actions conseillées** : répondre aux demandes en attente, réduire les annulations, enregistrer les
consultations manquantes, ouvrir des créneaux aux heures chargées.

## Technologie avancée : GraphQL, alimenté par RabbitMQ

| Choix | Pourquoi |
|---|---|
| **GraphQL** (Spring for GraphQL) | L'administrateur, le médecin et le filtre par praticien n'affichent pas les mêmes blocs. Le client demande seulement les champs utiles, en **un seul appel** au lieu de cinq appels REST. Un champ non demandé n'est pas calculé. |
| **Projections RabbitMQ** | Le service tient sa propre copie, réduite, des rendez-vous. Il n'interroge pas les autres bases et ne ralentit pas une réservation. |
| **`@BatchMapping`** | Les noms des praticiens sont lus une seule fois pour toute la liste, et non une fois par ligne (problème N+1). |

## Données

Base PostgreSQL 16 dédiée `analytique_db` (port local 5436), schéma géré par Flyway.

| Table | Contenu | Alimentée par |
|---|---|---|
| `rendez_vous` | numéro, médecin, date, heure, statut, date du dernier événement | `rendezvous.*` |
| `consultation` | numéro, médecin, date, liée ou non à un rendez-vous | `consultation.ajoutee` |

**Aucune donnée sur les patients n'est conservée**, ni nom, ni numéro, ni motif.

## API

Une seule adresse, via la Gateway : `POST http://localhost:8085/api/analytique/graphql`.

```graphql
{
  tableauDeBord(du: "2026-12-01", au: "2026-12-31") {
    totaux { rendezVous termines tauxAnnulation }
    parMedecin(limite: 3) { praticien { nom specialite } rendezVous }
    recommandations { priorite constat conseil }
  }
}
```

| Opération | Rôle | Effet |
|---|---|---|
| `tableauDeBord(du, au, medecinId)` | ADMIN, MEDECIN | Indicateurs de la période (par défaut 30 jours avant et après aujourd'hui) |
| `reprendreHistorique` (mutation) | ADMIN | Relit les rendez-vous créés avant l'arrivée du service |

Le schéma complet est lisible sur `/api/analytique/graphql/schema`. GraphQL répond 200 même pour une erreur de
requête : le détail est dans `errors`. Les erreurs 401 et 403 de la Gateway restent des codes HTTP.

## Interactions

| Sens | Service | Mode | Données |
|---|---|---|---|
| Consomme | rendezvous-service | RabbitMQ, `medibook.rendezvous.exchange`, clé `rendezvous.*` → `analytique.rendezvous.queue` | Création, confirmation, refus, annulation, fin |
| Consomme | dossiers-patients-service | RabbitMQ, `medibook.dossiers.exchange`, clé `consultation.ajoutee` → `analytique.consultation-ajoutee.queue` | Médecin et date |
| Appelle | medecins-service | OpenFeign | Noms et spécialités ; médecin du compte connecté |
| Appelle | rendezvous-service | OpenFeign | Reprise de l'historique |
| Utilisé par | Front Angular | GraphQL via la Gateway | Page **Statistiques** |

## Aide à la décision

Les règles sont dans `AideDecision.java`. Leurs seuils se changent sans toucher au code, dans le Config Server
(`config/analytique-service.yml`), puis en redémarrant le service.

| Règle | Seuil par défaut |
|---|---|
| Trop d'annulations ou de refus | 30 % des rendez-vous, avec au moins 5 rendez-vous |
| Tranche horaire surchargée | 20 % des demandes |
| Demandes sans réponse pour les deux prochains jours | dès la première |
| Rendez-vous terminés sans consultation enregistrée | dès le premier |

Ce sont des règles simples et explicables, pas une prédiction : on peut justifier chaque conseil par un chiffre affiché.

## Cas de panne

| Panne | Comportement |
|---|---|
| analytique-service arrêté | Les autres services continuent. RabbitMQ garde les messages, traités au redémarrage |
| medecins-service arrêté | Les chiffres s'affichent avec les derniers noms connus. Un médecin qui n'a pas encore été identifié reçoit une erreur claire |
| Message reçu deux fois ou en retard | Un événement plus ancien que l'état connu est ignoré : le résultat reste le même |
| Message illisible | Rangé dans `analytique.dlq` après les essais, sans bloquer la file |

## Tests

```bash
cd Backend/analytique-service && mvn test                 # 9 tests : règles, droits, événements, GraphQL
node Documentation/tests-integration/analytique.mjs       # 11 contrôles sur la pile réelle
```
