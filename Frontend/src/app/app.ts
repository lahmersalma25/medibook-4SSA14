import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth';

@Component({
  selector: 'app-root',
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <a class="evitement" href="#contenu">Aller au contenu</a>
    <nav class="barre" aria-label="Navigation principale">
      <a class="marque" routerLink="/">MediBook</a>
      @if (auth.connecte()) {
        <a routerLink="/medecins" routerLinkActive="actif">Praticiens</a>
        @if (auth.role() === 'MEDECIN') {
          <a routerLink="/planning" routerLinkActive="actif">Mon planning</a>
        }
        @if (auth.admin()) {
          <a routerLink="/specialites" routerLinkActive="actif">Spécialités</a>
        }
        <span class="compte">{{ auth.nom() }} <small>{{ auth.role() ? libelles[auth.role()!] : 'Sans rôle' }}</small></span>
        <button type="button" class="clair" (click)="auth.deconnexion()">Se déconnecter</button>
      } @else {
        <button type="button" class="clair pousse" (click)="auth.connexion()">Se connecter</button>
      }
    </nav>
    <main id="contenu"><router-outlet /></main>
  `,
})
export class App {
  protected readonly auth = inject(AuthService);
  protected readonly libelles: Record<string, string> = {
    ADMIN: 'Administrateur', MEDECIN: 'Médecin', PATIENT: 'Patient',
  };
}
