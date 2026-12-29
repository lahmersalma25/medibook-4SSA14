import { Routes } from '@angular/router';
import { accesGuard } from './core/auth';
import { Accueil } from './pages/accueil';

export const routes: Routes = [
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
  { path: '**', redirectTo: '' },
];
