# Diagramme d'architecture — MediBook

```mermaid
flowchart LR
    Angular["Front-end Angular<br/>:4200"] -->|HTTPS + JWT| GW

    subgraph Docker["Docker Compose (réseau medibook)"]
        KC["Keycloak 26<br/>realm medibook :8099"]
        EU["Eureka Server :8761"]
        CS["Config Server :8888"]
        GW["API Gateway<br/>Spring Cloud Gateway :8085"]
        MQ[("RabbitMQ :5672")]

        GW -->|lb://medecins-service| MED["medecins-service :8081<br/>Médecins et Disponibilités"]
        GW -->|lb://utilisateurs-service| USR["utilisateurs-service :8086<br/>Gestion des Utilisateurs"]
        GW -->|lb://rendezvous-service| RDV["rendezvous-service :8087"]
        GW -->|lb://dossiers-patients-service| DOS["dossiers-patients-service"]
        GW -->|lb://analytique-service| ANA["analytique-service :8088<br/>Indicateurs et conseils"]
        GW -->|lb://notifications-service| NOT["notifications-service"]

        MED --- DBM[("PostgreSQL<br/>medecins_db")]
        USR --- DBU[("PostgreSQL<br/>utilisateurs_db")]
        RDV --- DBR[("PostgreSQL<br/>rendezvous_db")]
        DOS --- DBD[("MySQL<br/>medibook_dossiers_patients")]
        ANA --- DBA[("PostgreSQL<br/>analytique_db")]
        NOT --- DBN[("base Notifications")]

        RDV -.->|OpenFeign : vérifier le compte patient| USR
        RDV -.->|OpenFeign : vérifier, réserver ou libérer un créneau| MED
        DOS -.->|OpenFeign : vérifier le médecin| MED
        DOS -.->|OpenFeign : vérifier le patient| USR
        DOS -.->|OpenFeign : vérifier le rendez-vous| RDV
        MED -.->|OpenFeign : vérifier le compte médecin| USR
        RDV ==>|rendezvous.cree / rendezvous.annule| MQ
        RDV ==>|rendezvous.termine| MQ
        MQ ==> MED
        MQ ==> DOS
        DOS ==>|consultation.ajoutee| MQ
        MED ==>|medecin.* / disponibilite.*| MQ
        USR ==>|utilisateur.ferme| MQ
        MQ ==> NOT
        MQ ==>|rendezvous.* / consultation.ajoutee| ANA
        MQ ==>|disponibilite.annulee / disponibilite.conflit / utilisateur.ferme| RDV
    end

    GW -. valide JWT (JWKS) .-> KC
    USR -. administration des comptes, JWT .-> KC
    RDV -. JWT et jeton de service .-> KC
    MED -. valide JWT (JWKS) .-> KC
    MED -. enregistrement + heartbeat .-> EU
    GW -. découverte .-> EU
    MED -. configuration .-> CS
    GW -. configuration .-> CS
```

Légende : trait plein = HTTP client → Gateway → service ; pointillé fin = appel synchrone OpenFeign
ou transverse (Eureka, Config, Keycloak) ; trait épais = événement asynchrone RabbitMQ.
