import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../core/auth';

@Component({
  selector: 'app-accueil',
  imports: [RouterLink],
  template: `
    <section class="accueil">
      <div>
        <h1>Trouvez un praticien et ses créneaux libres</h1>
        <p>Recherchez par spécialité, par ville ou par date. Les médecins organisent ici leur planning.</p>
        @if (auth.connecte()) {
          <div class="actions">
            <a class="bouton" routerLink="/medecins">Rechercher un praticien</a>
            @if (auth.role() === 'MEDECIN') { <a class="bouton secondaire" routerLink="/medecin/dossiers">Dossiers patients</a> }
            @if (auth.admin()) { <a class="bouton secondaire" routerLink="/statistiques">Statistiques</a> }
            @if (auth.role() === 'PATIENT') { <a class="bouton secondaire" routerLink="/rendez-vous">Mes rendez-vous</a> }
            @if (auth.role() === 'PATIENT') { <a class="bouton secondaire" routerLink="/patient/mon-dossier">Mon dossier médical</a> }
          </div>
        } @else {
          <div class="actions">
            <button type="button" (click)="auth.connexion()">Se connecter</button>
            <a class="bouton secondaire" routerLink="/inscription">Créer un compte</a>
          </div>
        }
        @if (auth.indisponible()) {
          <p class="alerte" role="alert">
            Le serveur de connexion (Keycloak) ne répond pas sur localhost:8099. Démarrez-le, puis réessayez.
          </p>
        }
      </div>
      <svg viewBox="0 0 420 360" role="img" aria-label="Agenda de consultation avec un créneau choisi">
        <path d="M60 60h300a18 18 0 0 1 18 18v244a18 18 0 0 1-18 18H60a18 18 0 0 1-18-18V78a18 18 0 0 1 18-18z" fill="#083d40" />
        <path d="M50 46h300a18 18 0 0 1 18 18v244a18 18 0 0 1-18 18H50a18 18 0 0 1-18-18V64a18 18 0 0 1 18-18z" fill="#fff" />
        <path d="M50 46h300a18 18 0 0 1 18 18v40H32V64a18 18 0 0 1 18-18z" fill="#f2664b" />
        <path d="M100 26v40M200 26v40M300 26v40" stroke="#083d40" stroke-width="12" stroke-linecap="round" />
        @for (c of cases; track $index) {
          <rect [attr.x]="52 + ($index % 5) * 61" [attr.y]="124 + ligne($index) * 48" width="52" height="36" rx="7"
            [attr.fill]="c === 'x' ? '#0e6266' : c === 'o' ? '#f2664b' : '#d9ecea'" />
        }
        <path d="M187 238l9 9 17-19" transform="translate(0 0)" fill="none" stroke="#fff" stroke-width="6" stroke-linecap="round" stroke-linejoin="round" />
      </svg>
    </section>
  `,
})
export class Accueil {
  protected readonly auth = inject(AuthService);
  protected readonly cases = [...'.x..x' + 'x..x.' + '..o..' + '.x..x'];
  protected ligne(i: number): number {
    return Math.floor(i / 5);
  }
}
