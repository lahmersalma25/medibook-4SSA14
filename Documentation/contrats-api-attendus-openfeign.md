# Contrats API attendus par dossiers-patients-service (OpenFeign)

Le contrat de medecins-service est vérifié sur le vrai service (voir `tests-integration/`). Les deux autres restent à valider avec leur responsable. Si un contrat réel diffère (nom Eureka, chemin, champs, statuts), seule l'interface Feign et le DTO correspondant sont à adapter.

Les DTO ignorent les champs inconnus : chaque service peut renvoyer plus de données.

| Service (nom Eureka) | Responsable | Endpoint appelé | Champs lus | Usage |
|---|---|---|---|---|
| `utilisateurs-service` | Khalil Ben Othmen | `GET /api/utilisateurs/{id}` | `id`, `role` (optionnel : `PATIENT`/`MEDECIN`/`ADMIN`) | Avant la création d'un dossier : le patient existe et a le rôle PATIENT |
| `medecins-service` | Salma Lahmer | `GET /api/medecins/{id}` | `id`, `nom`, `prenom`, `specialite` (objet `id`, `libelle`) | Avant l'ajout ou la modification d'une consultation : le médecin existe |
| `rendezvous-service` | Fatma Ben Tarjem | `GET /api/rendezvous/{id}` | `id`, `patientId`, `medecinId`, `statut` | Si `rendezVousId` est fourni : le RDV existe, appartient au patient du dossier, concerne le même médecin, et son statut est autorisé |

Les chemins `/api/medecins` et `/api/rendezvous` sont ceux de la présentation MediBook (diapo « Conception des API REST »). Le chemin `/api/utilisateurs/{id}` n'y figure pas : il est à confirmer avec Khalil.

## Comportement attendu des services distants
- **404** si la ressource n'existe pas : mon service renvoie 404 avec un message clair.
- **200** avec le JSON ci-dessus si la ressource existe.

## Règle métier à confirmer avec Fatma
Statuts de rendez-vous autorisant une consultation : **`CONFIRME`, `TERMINE`**.
- Ils sont configurables dans `config-server/.../config/dossiers-patients-service.yml`, propriété `medibook.consultation.statuts-rendez-vous-autorises`.
- Tout autre statut (ex. `ANNULE`, `EN_ATTENTE`) donne 409.

## Codes renvoyés par dossiers-patients-service

| Cas | Code |
|---|---|
| Patient / médecin / RDV inexistant | 404 |
| Utilisateur qui n'est pas PATIENT, RDV d'un autre patient, médecin différent de celui du RDV | 400 |
| Dossier déjà existant, RDV déjà utilisé, statut de RDV non autorisé | 409 |
| Service distant absent d'Eureka, injoignable ou en erreur 5xx | 503 |
| Service distant trop lent (lecture > 3 s, connexion > 2 s) | 504 |
