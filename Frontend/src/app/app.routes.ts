import { Routes } from '@angular/router';
import { accesGuard, visiteurGuard } from './core/auth';
import { Accueil } from './pages/accueil';
import { EspacePraticiens } from './pages/espace-praticiens';

export const routes: Routes = [
  {
    path: '', component: EspacePraticiens,
    children: [
      { path: '', component: Accueil, title: 'MediBook' },
      {
        path: 'medecins', canActivate: [accesGuard], title: 'Praticiens - MediBook',
        loadComponent: () => import('./pages/recherche').then((m) => m.Recherche),
      },
      {
        path: 'medecins/nouveau', canActivate: [accesGuard], data: { roles: ['ADMIN'] }, title: 'Nouveau médecin - MediBook',
        loadComponent: () => import('./pages/profil').then((m) => m.Profil),
      },
      {
        path: 'medecins/:id', canActivate: [accesGuard], title: 'Disponibilités - MediBook',
        loadComponent: () => import('./pages/planning').then((m) => m.Planning),
      },
      {
        path: 'medecins/:id/modifier', canActivate: [accesGuard], data: { roles: ['ADMIN', 'MEDECIN'] },
        title: 'Modifier le profil - MediBook',
        loadComponent: () => import('./pages/profil').then((m) => m.Profil),
      },
      {
        path: 'planning', canActivate: [accesGuard], data: { roles: ['MEDECIN'] }, title: 'Mon planning - MediBook',
        loadComponent: () => import('./pages/planning').then((m) => m.Planning),
      },
      {
        path: 'specialites', canActivate: [accesGuard], data: { roles: ['ADMIN'] }, title: 'Spécialités - MediBook',
        loadComponent: () => import('./pages/specialites').then((m) => m.Specialites),
      },
    ],
  },
  {
    path: 'medecin/dossiers', canActivate: [accesGuard], data: { roles: ['MEDECIN'] }, title: 'Dossiers patients - MediBook',
    loadComponent: () => import('./dossiers/liste-dossiers.component').then((m) => m.ListeDossiersComponent),
  },
  {
    path: 'medecin/dossiers/:id', canActivate: [accesGuard], data: { roles: ['MEDECIN'] }, title: 'Dossier patient - MediBook',
    loadComponent: () => import('./dossiers/dossier-detail.component').then((m) => m.DossierDetailComponent),
  },
  {
    path: 'patient/mon-dossier', canActivate: [accesGuard], data: { roles: ['PATIENT'] }, title: 'Mon dossier - MediBook',
    loadComponent: () => import('./dossiers/mon-dossier.component').then((m) => m.MonDossierComponent),
  },
  {
    path: 'inscription', canActivate: [visiteurGuard], title: 'Créer un compte - MediBook',
    loadComponent: () => import('./utilisateurs/inscription.component').then((m) => m.InscriptionComponent),
  },
  {
    path: 'comptes', canActivate: [accesGuard], data: { roles: ['ADMIN'] }, title: 'Comptes - MediBook',
    loadComponent: () => import('./utilisateurs/comptes.component').then((m) => m.ComptesComponent),
  },
  {
    path: 'rendezvous', canActivate: [accesGuard], data: { roles: ['PATIENT', 'MEDECIN', 'ADMIN'] }, title: 'Rendez-vous - MediBook',
    loadComponent: () => import('./rendezvous/liste-rendezvous.component').then((m) => m.ListeRendezVousComponent),
  },
  {
    path: 'rendezvous/nouveau', canActivate: [accesGuard], data: { roles: ['PATIENT'] }, title: 'Prendre rendez-vous - MediBook',
    loadComponent: () => import('./rendezvous/reservation.component').then((m) => m.ReservationComponent),
  },
  {
    path: 'tableau-de-bord', canActivate: [accesGuard], data: { roles: ['ADMIN'] }, title: 'Tableau de bord - MediBook',
    loadComponent: () => import('./analytique/tableau-de-bord.component').then((m) => m.TableauDeBordComponent),
  },
  {
    path: 'architecture', title: 'Comment ça marche - MediBook',
    loadComponent: () => import('./pages/architecture.component').then((m) => m.ArchitectureComponent),
  },
  { path: '**', redirectTo: '' },
];
