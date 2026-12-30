# Diagramme d'architecture final — MediBook

Vue d'ensemble, celle de la présentation :

![Architecture finale](architecture.png)

Qui annonce et qui écoute sur RabbitMQ :

![Échanges et files RabbitMQ](rabbitmq.png)

Version détaillée, avec tous les appels :

```mermaid
flowchart LR
    Angular["Front-end Angular<br/>:4200"] -->|HTTP + JWT| GW

    subgraph Docker["Docker Compose (réseau medibook-net)"]
        KC["Keycloak 26<br/>realm medibook :8099"]
        EU["Eureka Server :8761"]
        CS["Config Server :8888"]
        GW["API Gateway<br/>Spring Cloud Gateway :8085"]
        MQ[("RabbitMQ :5672")]

        GW -->|lb://utilisateurs-service| USR["utilisateurs-service :8086<br/>Khalil"]
        GW -->|lb://medecins-service| MED["medecins-service :8081<br/>Salma"]
        GW -->|lb://rendezvous-service| RDV["rendezvous-service :8087<br/>Fatma"]
        GW -->|lb://dossiers-patients-service| DOS["dossiers-patients-service :8084<br/>Hiba"]
        GW -->|"lb://analytique-service (GraphQL)"| ANA["analytique-service :8088<br/>partagé"]

        USR --- DBU[("PostgreSQL<br/>utilisateurs_db")]
        MED --- DBM[("PostgreSQL<br/>medecins_db")]
        RDV --- DBR[("PostgreSQL<br/>rendezvous_db")]
        DOS --- DBD[("MySQL<br/>medibook_dossiers_patients")]
        ANA --- DBA[("PostgreSQL<br/>analytique_db")]

        RDV -.->|OpenFeign : compte actif ?| USR
        RDV -.->|OpenFeign : vérifier, réserver, libérer un créneau| MED
        DOS -.->|OpenFeign : médecin| MED
        DOS -.->|OpenFeign : patient| USR
        DOS -.->|OpenFeign : rendez-vous| RDV
        MED -.->|OpenFeign : compte médecin| USR
        ANA -.->|OpenFeign : noms des praticiens| MED
        ANA -.->|OpenFeign : reprise de l'historique| RDV

        RDV ==>|rendezvous.*| MQ
        MED ==>|medecin.* / disponibilite.*| MQ
        USR ==>|utilisateur.ferme| MQ
        DOS ==>|consultation.ajoutee| MQ
        MQ ==>|rendezvous.cree / annule| MED
        MQ ==>|rendezvous.termine| DOS
        MQ ==>|disponibilite.annulee / conflit, utilisateur.ferme| RDV
        MQ ==>|rendezvous.*, consultation.ajoutee| ANA
    end

    subgraph Supervision["Supervision (docker-compose.monitoring.yml)"]
        PR["Prometheus :9090"] --> GR["Grafana :3000"]
        ZK["Zipkin :9411"]
    end

    GW -. valide le JWT .-> KC
    USR -. administration des comptes .-> KC
    RDV -. jeton de service .-> KC
    GW -. découverte .-> EU
    PR -. métriques des 5 services et de RabbitMQ .-> Docker
```

Trait plein : requête du client, par la Gateway. Pointillé : appel synchrone OpenFeign ou service transverse.
Trait épais : événement asynchrone RabbitMQ.

Pour garder le schéma lisible, trois liens communs ne sont pas dessinés : chaque microservice s'enregistre dans
**Eureka**, lit sa configuration dans le **Config Server** et revérifie le **jeton Keycloak** qu'il reçoit.

## Règles suivies

- **Une base par service**, sur le réseau Docker. Aucun service ne lit la base d'un autre.
- **Un seul point d'entrée** : le front ne connaît que la Gateway.
- **Synchrone** quand la réponse est nécessaire pour continuer ; **asynchrone** pour annoncer un fait.

Les parcours détaillés sont dans [sequences-demonstration.md](sequences-demonstration.md).
