# Diagrammes du microservice Dossiers patients

## Modèle de données (base MySQL `medibook_dossiers_patients`, privée au service)

```mermaid
erDiagram
    DOSSIER_PATIENT ||--o{ CONSULTATION : "contient"
    DOSSIER_PATIENT |o--o{ SUIVI_RENDEZ_VOUS : "à documenter"
    DOSSIER_PATIENT {
        bigint id PK
        bigint patient_id UK "référence logique vers Utilisateurs"
        varchar groupe_sanguin
        text allergies
        text antecedents_medicaux
        datetime date_creation
        datetime date_modification
    }
    CONSULTATION {
        bigint id PK
        bigint dossier_patient_id FK
        bigint medecin_id "référence logique vers Médecins"
        bigint rendez_vous_id UK "référence logique vers Rendez-vous"
        datetime date_consultation
        varchar motif
        text diagnostic
        text traitement
        text observations
    }
    SUIVI_RENDEZ_VOUS {
        bigint id PK
        bigint rendez_vous_id UK
        bigint patient_id
        bigint medecin_id
        varchar statut "A_DOCUMENTER | DOCUMENTE | DOSSIER_ABSENT"
    }
```

## Séquence : ajouter une consultation

```mermaid
sequenceDiagram
    actor M as Médecin (Angular)
    participant G as API Gateway
    participant D as dossiers-patients-service
    participant S as medecins-service
    participant B as MySQL
    participant Q as RabbitMQ
    M->>G: POST /api/dossiers-patients/3/consultations + JWT
    G->>G: vérifie le jeton et le rôle MEDECIN
    G->>D: lb://dossiers-patients-service
    D->>S: OpenFeign GET /api/medecins/1 (même JWT)
    alt médecin trouvé
        S-->>D: 200
        D->>B: enregistre la consultation
        D--)Q: consultation.ajoutee (après le commit)
        D-->>M: 201
    else inconnu ou désactivé
        S-->>D: 404
        D-->>M: 404, rien n'est enregistré
    else service arrêté
        D-->>M: 503, rien n'est enregistré
    end
```

## Séquence : rendez-vous terminé (asynchrone)

```mermaid
sequenceDiagram
    participant R as rendezvous-service
    participant Q as RabbitMQ
    participant D as dossiers-patients-service
    R--)Q: rendezvous.termine
    Q--)D: file dossiers-patients.rendezvous-termine.queue
    alt message complet
        D->>D: crée un seul suivi A_DOCUMENTER (doublon ignoré)
    else 3 échecs
        Q->>Q: dossiers-patients.dlq
    end
```
