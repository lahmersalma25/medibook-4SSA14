# Séquences des scénarios de la démonstration

## 1. Un patient réserve un créneau

![Séquence de la réservation](sequence-1-reservation.png)

OpenFeign pour vérifier, PostgreSQL pour départager deux patients, RabbitMQ pour prévenir les autres services.

```mermaid
sequenceDiagram
    autonumber
    actor P as Patient (Angular)
    participant GW as API Gateway
    participant RDV as rendezvous-service
    participant USR as utilisateurs-service
    participant MED as medecins-service
    participant MQ as RabbitMQ
    participant ANA as analytique-service

    P->>GW: POST /api/rendezvous {disponibiliteId, motif} + JWT
    GW->>GW: vérifie le jeton (clés publiques Keycloak)
    GW->>RDV: lb://rendezvous-service (instance trouvée dans Eureka)
    RDV->>USR: OpenFeign : compte actif, rôle PATIENT ?
    USR-->>RDV: 200
    RDV->>MED: OpenFeign : GET /api/disponibilites/{id}/verification
    MED-->>RDV: 200, créneau libre et horaires
    RDV->>RDV: enregistre EN_ATTENTE
    alt le créneau a déjà un rendez-vous actif
        RDV-->>P: 409 Conflict (index unique)
    else premier arrivé
        RDV->>MED: OpenFeign : PATCH statut RESERVEE (jeton de service)
        MED-->>RDV: 200
        RDV->>RDV: enregistre l'événement à envoyer (outbox)
        RDV-->>P: 201 Created
        RDV--)MQ: rendezvous.cree
        MQ--)MED: déjà réservé, rien à refaire
        MQ--)ANA: une demande de plus dans les statistiques
    end
```

## 2. Le médecin répond, puis termine la consultation

![Séquence de fin de consultation](sequence-2-fin-de-consultation.png)

```mermaid
sequenceDiagram
    autonumber
    actor M as Médecin (Angular)
    participant GW as API Gateway
    participant RDV as rendezvous-service
    participant MQ as RabbitMQ
    participant DOS as dossiers-patients-service
    participant ANA as analytique-service

    M->>GW: PATCH /api/rendezvous/{id}/statut {CONFIRME}
    GW->>RDV: rôle MEDECIN
    RDV->>RDV: ce rendez-vous est-il le sien ?
    RDV-->>M: 200
    RDV--)MQ: rendezvous.confirme
    Note over M,RDV: après le début du rendez-vous
    M->>GW: PATCH statut {TERMINE}
    GW->>RDV: rôle MEDECIN
    RDV-->>M: 200
    RDV--)MQ: rendezvous.termine
    MQ--)DOS: prépare le suivi dans le dossier du patient
    MQ--)ANA: rendez-vous terminé
    M->>GW: POST consultation dans le dossier
    GW->>DOS: rôle MEDECIN
    DOS-->>M: 201
    DOS--)MQ: consultation.ajoutee (sans donnée médicale)
    MQ--)ANA: consultation enregistrée
```

## 3. Le tableau de bord (GraphQL)

```mermaid
sequenceDiagram
    autonumber
    actor A as Administrateur (Angular)
    participant GW as API Gateway
    participant ANA as analytique-service
    participant DB as analytique_db
    participant MED as medecins-service

    A->>GW: POST /api/analytique/graphql {champs voulus}
    alt patient
        GW-->>A: 403 Forbidden
    else ADMIN ou MEDECIN
        GW->>ANA: jeton transmis
        ANA->>DB: une requête par bloc demandé
        ANA->>MED: OpenFeign : noms des praticiens, un seul appel
        ANA-->>A: 200, seulement les champs demandés
    end
```

## 4. Contrôle d'accès

![Séquence des accès refusés](sequence-4-acces-refuses.png)

```mermaid
sequenceDiagram
    actor C as Client
    participant GW as API Gateway
    participant S as Microservice
    C->>GW: sans jeton
    GW-->>C: 401 Unauthorized
    C->>GW: jeton PATIENT vers /api/utilisateurs
    GW-->>C: 403 Forbidden
    C->>GW: jeton PATIENT vers le rendez-vous d'un autre
    GW->>S: rôle accepté
    S-->>C: 403 : la ressource ne lui appartient pas
```

## 5. Panne de medecins-service

![Séquence de panne](sequence-5-panne-medecins.png)

```mermaid
sequenceDiagram
    actor P as Patient
    participant GW as API Gateway
    participant RDV as rendezvous-service
    participant MED as medecins-service (arrêté)

    P->>GW: POST /api/rendezvous
    GW->>RDV: route
    loop essais limités (Resilience4j)
        RDV-xMED: OpenFeign : pas de réponse
    end
    RDV-->>P: 503 : service Médecins indisponible, rien n'est enregistré
    P->>GW: GET /api/rendezvous
    GW->>RDV: route
    RDV-->>P: 200 : la liste reste lisible
    Note over RDV,MED: après plusieurs échecs, le disjoncteur s'ouvre :<br/>refus immédiat, puis nouvel essai automatique
```
