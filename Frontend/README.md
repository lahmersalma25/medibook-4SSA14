# Front-end MediBook (Angular 21)

Application cliente des microservices **Médecins et Disponibilités**, **Dossiers patients** et **Utilisateurs**. Elle ne connaît que la Gateway
(`http://localhost:8085`) et Keycloak (`http://localhost:8099`, realm `medibook`, client public `medibook-frontend`,
Authorization Code + PKCE). Les adresses sont dans `src/app/core/config.ts`.

| Rôle | Écrans |
|---|---|
| Visiteur | Inscription (`/inscription`) : crée un compte patient, puis connexion par Keycloak |
| Tous | Recherche de praticiens (nom, spécialité, ville, date libre), profil et semaine de créneaux |
| PATIENT | Mon dossier médical, en lecture seule |
| MEDECIN | Dossiers patients : créer, modifier, ajouter une consultation ; Mon planning : générer, ajouter, modifier, bloquer, supprimer des créneaux ; modifier son profil |
| ADMIN | Idem pour tous les médecins ; créer, désactiver, supprimer un médecin ; gérer les spécialités ; gérer les comptes (`/comptes`) : rechercher, créer, modifier, changer le rôle, désactiver, supprimer |

La prise de rendez-vous n'est pas ici : elle appartient au microservice Rendez-vous.

## Lancer sans Docker

Node.js 22 ou plus, Java 17 ou plus, Maven, et Keycloak 26.3.1 décompressé dans `C:\keycloak-26.3.1`.
Une fenêtre de terminal par commande, dans cet ordre, depuis la racine du projet (PowerShell) :

```powershell
# 1. Keycloak (la première ligne : une seule fois, avant le premier démarrage)
New-Item -ItemType Directory -Force C:\keycloak-26.3.1\data\import; Copy-Item docker\keycloak\medibook-realm.json C:\keycloak-26.3.1\data\import\
C:\keycloak-26.3.1\bin\kc.bat start-dev --http-port=8099 --import-realm
# 2. Eureka
cd Backend\eureka-server; mvn spring-boot:run
# 3. Microservice Médecins (base H2)
cd Backend\medecins-service; mvn spring-boot:run "-Dspring-boot.run.profiles=local"
# 4. Gateway
cd Backend\api-gateway; mvn spring-boot:run
# 5. Front-end
cd Frontend; npm install; npm start
```

Ouvrir <http://localhost:4200>. Comptes (mot de passe `password`) : `patient1`, `dr.bensalah`, `admin1`.
Au démarrage, la Gateway peut répondre 503 pendant une minute, le temps que le service apparaisse dans Eureka.

Avec Docker, `docker compose up -d --build` remplace toutes ces étapes, front compris. Le service Dossiers patients et sa
base MySQL se lancent plus simplement ainsi.

## Tests et build

```bash
npm test -- --watch=false
npm run build
```
