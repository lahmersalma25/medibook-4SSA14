# Diagrammes du microservice Médecins et Disponibilités

## Modèle de données (base PostgreSQL `medecins_db`, privée au service)

```mermaid
erDiagram
    SPECIALITE ||--o{ MEDECIN : "classe"
    MEDECIN ||--o{ DISPONIBILITE : "propose"
    SPECIALITE {
        bigint id PK
        varchar libelle UK
        varchar description
    }
    MEDECIN {
        bigint id PK
        varchar utilisateur_id UK "sub Keycloak / id du compte (service Utilisateurs)"
        varchar nom
        varchar prenom
        varchar email UK
        varchar telephone
        bigint specialite_id FK
        varchar adresse_cabinet
        varchar ville
        numeric tarif_consultation
        int duree_consultation_minutes
        boolean actif
        bigint version "verrou optimiste"
    }
    DISPONIBILITE {
        bigint id PK
        bigint medecin_id FK
        date date_creneau
        time heure_debut
        time heure_fin
        varchar statut "LIBRE | RESERVEE | BLOQUEE"
        bigint rendez_vous_id "référence logique vers Rendez-vous"
        varchar motif
        bigint version "verrou optimiste"
    }
```

Contrainte d'unicité `(medecin_id, date_creneau, heure_debut)` + contrôle de chevauchement + verrou optimiste.
`utilisateur_id` et `rendez_vous_id` sont des **références logiques** : aucune clé étrangère vers une autre base.

## Cycle de vie d'un créneau

```mermaid
stateDiagram-v2
    [*] --> LIBRE : création par le médecin
    LIBRE --> RESERVEE : Rendez-vous réserve (PATCH, rôle SERVICE) / événement rendezvous.cree
    RESERVEE --> LIBRE : annulation du RDV (PATCH ou événement rendezvous.annule)
    LIBRE --> BLOQUEE : médecin indisponible
    RESERVEE --> BLOQUEE : médecin indisponible → publie disponibilite.annulee
    BLOQUEE --> LIBRE : médecin de nouveau disponible
    LIBRE --> [*] : suppression
    BLOQUEE --> [*] : suppression
```

## Séquence : réservation d'un rendez-vous (synchrone puis asynchrone)

```mermaid
sequenceDiagram
    autonumber
    actor Patient
    participant GW as API Gateway
    participant RDV as rendezvous-service
    participant MED as medecins-service
    participant MQ as RabbitMQ
    participant ANA as analytique-service

    Patient->>GW: POST /api/rendezvous (JWT patient)
    GW->>GW: valide le JWT (Keycloak JWKS)
    GW->>RDV: route lb://rendezvous-service
    RDV->>MED: GET /api/disponibilites/{id}/verification (OpenFeign, timeout)
    MED-->>RDV: 200 { reservable: true }
    RDV->>MED: PATCH /api/disponibilites/{id}/statut {RESERVEE, rendezVousId} (jeton SERVICE)
    alt créneau encore libre
        MED-->>RDV: 200 RESERVEE
        MED--)MQ: disponibilite.reservee (après commit)
        RDV-->>Patient: 201 Created
        RDV--)MQ: rendezvous.cree
        MQ--)ANA: met à jour les statistiques
        MQ--)MED: rendezvous.cree (idempotent : déjà RESERVEE)
    else pris entre-temps (double réservation)
        MED-->>RDV: 409 Conflict (Problem Details)
        RDV-->>Patient: 409 conflit de réservation
    end
```

## Séquence : panne d'un service appelé (création d'un médecin)

```mermaid
sequenceDiagram
    participant Admin
    participant MED as medecins-service
    participant USR as utilisateurs-service
    Admin->>MED: POST /api/medecins {utilisateurId}
    loop Retry (3 tentatives, back-off exponentiel)
        MED-xUSR: GET /api/utilisateurs/{id} (timeout 3 s / 5xx)
    end
    Note over MED: Circuit breaker : ouvert au-delà de 50 % d'échecs,<br/>les appels suivants échouent immédiatement (pas d'effet cascade)
    MED-->>Admin: 503 Service Unavailable (Problem Details), rien n'est enregistré
```
