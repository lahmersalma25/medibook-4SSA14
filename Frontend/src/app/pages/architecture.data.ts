/** Textes de la page « Comment ça marche ». À garder d'accord avec le code des microservices. */
export interface Etape {
  ou: string;
  icone: string;
  titre: string;
  detail: string;
  pourquoi: string;
  asynchrone?: boolean;
}

export interface Scenario {
  titre: string;
  icone: string;
  resume: string;
  etapes: Etape[];
}

export const SCENARIOS: Scenario[] = [
  {
    titre: 'Réserver un créneau',
    icone: 'bi-calendar-plus',
    resume: 'Un patient choisit un créneau libre. Trois microservices répondent avant la confirmation, puis RabbitMQ prévient les autres.',
    etapes: [
      {
        ou: 'Gateway', icone: 'bi-signpost-split', titre: 'La demande arrive',
        detail: "Angular envoie le numéro du créneau et le motif. La Gateway vérifie le jeton et transmet à rendezvous-service.",
        pourquoi: "Le numéro du patient vient du jeton : personne ne peut réserver au nom d'un autre.",
      },
      {
        ou: 'OpenFeign', icone: 'bi-telephone', titre: 'Vérifier le compte et le créneau',
        detail: "rendezvous-service demande à utilisateurs-service si le compte est actif, puis à medecins-service si le créneau est libre.",
        pourquoi: "Il faut les deux réponses pour accepter. Si un service ne répond pas, la demande est refusée avec un message clair (503).",
      },
      {
        ou: 'PostgreSQL', icone: 'bi-database', titre: 'Une seule réservation gagne',
        detail: "Un index unique interdit deux rendez-vous actifs sur le même créneau. La deuxième demande reçoit 409.",
        pourquoi: "Deux patients peuvent cliquer au même instant : seule la base peut les départager à coup sûr.",
      },
      {
        ou: 'RabbitMQ', icone: 'bi-envelope-paper', titre: 'Annoncer « rendez-vous créé »', asynchrone: true,
        detail: "Le message est d'abord enregistré avec le rendez-vous, puis envoyé dans medibook.rendezvous.exchange.",
        pourquoi: "Si RabbitMQ est arrêté, le message reste dans la base et part à son retour : rien n'est perdu.",
      },
    ],
  },
  {
    titre: 'Lire un dossier',
    icone: 'bi-eye',
    resume: 'Un patient ouvre « Mon dossier ». La réponse doit arriver tout de suite : tout est synchrone.',
    etapes: [
      {
        ou: 'Keycloak', icone: 'bi-key', titre: 'Connexion',
        detail: "Le patient se connecte sur la page Keycloak et reçoit un jeton JWT signé, avec son rôle et son identifiant.",
        pourquoi: "Le mot de passe reste chez Keycloak. Aucun microservice ne le voit ni ne le stocke.",
      },
      {
        ou: 'Gateway', icone: 'bi-signpost-split', titre: "Porte d'entrée unique",
        detail: "Angular envoie la demande avec le jeton. La Gateway vérifie le jeton : absent ou faux, elle répond 401.",
        pourquoi: "Le navigateur ne connaît qu'une adresse, et une demande sans jeton n'atteint jamais le service.",
      },
      {
        ou: 'Eureka', icone: 'bi-broadcast', titre: "Trouver l'adresse du service",
        detail: "La Gateway cherche « dossiers-patients-service » dans la liste reçue d'Eureka, puis lui transmet la demande.",
        pourquoi: "L'adresse d'un conteneur peut changer. On utilise un nom, jamais une adresse écrite en dur.",
      },
      {
        ou: 'Dossiers patients', icone: 'bi-folder2-open', titre: 'Vérifier le droit de lecture',
        detail: "Le service revérifie le jeton et compare l'identifiant du patient avec celui du dossier. Le dossier d'un autre patient donne 403.",
        pourquoi: "Seul ce service sait à qui appartient un dossier. La Gateway ne peut pas décider à sa place.",
      },
      {
        ou: 'MySQL', icone: 'bi-database', titre: 'Lire les données',
        detail: "Le service lit le dossier dans sa propre base et renvoie du JSON, affiché par Angular.",
        pourquoi: "Chaque microservice a sa base : personne d'autre ne modifie ces données directement.",
      },
    ],
  },
  {
    titre: 'Ajouter une consultation',
    icone: 'bi-journal-plus',
    resume: "Le médecin enregistre une consultation. Le service interroge d'abord les autres microservices, puis prévient l'analytique sans l'attendre.",
    etapes: [
      {
        ou: 'Gateway', icone: 'bi-signpost-split', titre: 'La demande arrive',
        detail: "La Gateway vérifie le jeton, puis le service contrôle que l'utilisateur a le rôle MEDECIN.",
        pourquoi: "Un patient peut lire son dossier, mais il ne doit pas écrire dedans.",
      },
      {
        ou: 'OpenFeign', icone: 'bi-telephone', titre: 'Vérifier auprès des autres services',
        detail: "Le service demande à medecins-service si le médecin existe et, s'il y a un rendez-vous, à rendezvous-service s'il correspond bien au patient et au médecin.",
        pourquoi: "Il faut la réponse avant d'enregistrer, donc on attend. Si un service est arrêté, l'erreur 503 est claire et rien n'est enregistré.",
      },
      {
        ou: 'MySQL', icone: 'bi-database', titre: 'Enregistrer',
        detail: "La consultation est enregistrée et le rendez-vous lié passe à « documenté », dans la même transaction.",
        pourquoi: "Soit tout est enregistré, soit rien : pas de données à moitié écrites.",
      },
      {
        ou: 'RabbitMQ', icone: 'bi-envelope-paper', titre: "Publier « consultation ajoutée »", asynchrone: true,
        detail: "Après l'enregistrement, un message part dans l'exchange medibook.dossiers.exchange. Il ne contient ni diagnostic, ni traitement, ni identifiant du patient.",
        pourquoi: "Le médecin n'a pas à attendre les statistiques. Si RabbitMQ est arrêté, la consultation reste enregistrée, mais ce message est perdu.",
      },
      {
        ou: 'Analytique', icone: 'bi-bar-chart', titre: 'Compter', asynchrone: true,
        detail: "analytique-service lit le message dans sa file et met à jour sa propre base. La page Statistiques interroge ensuite cette base avec GraphQL.",
        pourquoi: "Un nouveau service peut écouter ces messages sans changer une ligne du service dossiers.",
      },
    ],
  },
  {
    titre: 'Rendez-vous terminé',
    icone: 'bi-calendar-check',
    resume: "rendezvous-service annonce la fin d'un rendez-vous. Le dossier affiche alors « à documenter », même si le service dossiers était arrêté à ce moment-là.",
    etapes: [
      {
        ou: 'Rendez-vous', icone: 'bi-calendar-check', titre: "Publier l'événement",
        detail: "rendezvous-service publie un message avec la clé « rendezvous.termine » dans medibook.rendezvous.exchange.",
        pourquoi: "Il annonce un fait. Il n'a pas besoin de savoir qui écoute.",
      },
      {
        ou: 'File RabbitMQ', icone: 'bi-inbox', titre: 'Garder le message', asynchrone: true,
        detail: "RabbitMQ range le message dans la file dossiers-patients.rendezvous-termine.queue.",
        pourquoi: "Si le service dossiers est arrêté, le message attend dans la file et sera lu au redémarrage.",
      },
      {
        ou: 'Dossiers patients', icone: 'bi-folder2-open', titre: 'Traiter une seule fois', asynchrone: true,
        detail: "Le service lit le message et crée un suivi « à documenter ». Si le même rendez-vous arrive deux fois, le doublon est ignoré.",
        pourquoi: "RabbitMQ peut livrer un message deux fois : le résultat doit rester le même.",
      },
      {
        ou: 'File DLQ', icone: 'bi-exclamation-triangle', titre: "En cas d'erreur seulement", asynchrone: true,
        detail: "Après 3 essais ratés, le message est mis de côté dans dossiers-patients.dlq.",
        pourquoi: "Un mauvais message ne bloque pas les autres, et on peut l'examiner au lieu de le perdre.",
      },
    ],
  },
];

export const BRIQUES: { nom: string; port: string; icone: string; role: string; sans: string }[] = [
  { nom: 'dossiers-patients-service', port: '8084 (interne)', icone: 'bi-folder2-open', role: 'Gère les dossiers médicaux, les consultations et le suivi des rendez-vous.', sans: 'plus de dossier médical ; les autres services continuent.' },
  { nom: 'utilisateurs-service', port: '8086 (interne)', icone: 'bi-people', role: 'Gère les comptes et leurs rôles, avec Keycloak pour les mots de passe.', sans: "plus d'inscription, et les réservations sont refusées car le compte du patient n'est plus vérifiable." },
  { nom: 'rendezvous-service', port: '8087 (interne)', icone: 'bi-calendar-check', role: 'Gère les demandes de rendez-vous, de la réservation à la fin de la consultation.', sans: 'plus de réservation ; la recherche de praticien et les dossiers continuent.' },
  { nom: 'analytique-service', port: '8088 (interne)', icone: 'bi-bar-chart', role: 'Calcule les statistiques et les actions conseillées. Répond en GraphQL.', sans: 'plus de statistiques ; aucun autre service ne le remarque, et les messages attendent son retour.' },
  { nom: 'medecins-service', port: '8081', icone: 'bi-person-badge', role: 'Gère les praticiens, les spécialités et les créneaux, dans sa base PostgreSQL.', sans: "plus de recherche de praticien, et aucune consultation ne peut être ajoutée (503)." },
  { nom: 'api-gateway', port: '8085', icone: 'bi-signpost-split', role: "Porte d'entrée unique des API : vérifie le jeton et dirige vers le bon service.", sans: "l'application ne peut plus appeler aucune API." },
  { nom: 'eureka-server', port: '8761', icone: 'bi-broadcast', role: 'Annuaire : chaque service y inscrit son nom et son adresse.', sans: 'il faudrait écrire les adresses en dur et les corriger à chaque changement.' },
  { nom: 'config-server', port: '8888', icone: 'bi-sliders', role: 'Donne au service sa configuration au démarrage. Aucun mot de passe dedans.', sans: 'le service dossiers refuse de démarrer.' },
  { nom: 'Keycloak', port: '8099', icone: 'bi-key', role: 'Gère les comptes, les rôles et les jetons JWT.', sans: 'chaque service devrait gérer lui-même les mots de passe.' },
  { nom: 'RabbitMQ', port: '5672 / 15672', icone: 'bi-envelope-paper', role: 'Transporte et garde les messages entre les services.', sans: 'les services devraient tous être allumés en même temps pour se prévenir.' },
  { nom: 'MySQL', port: '3307', icone: 'bi-database', role: 'Base propre au service dossiers patients. Les quatre autres services ont chacun leur base PostgreSQL.', sans: 'rien ne serait conservé.' },
  { nom: 'Frontend (Angular + Nginx)', port: '4200', icone: 'bi-window', role: "Affiche l'interface. Elle n'appelle que la Gateway et Keycloak.", sans: 'on ne pourrait utiliser les API que par Swagger ou Postman.' },
];
