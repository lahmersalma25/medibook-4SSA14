import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth';
import { ThemeService } from './core/theme.service';
import { ConfirmationComponent } from './shared/confirmation.component';
import { ConfirmationService } from './shared/confirmation.service';
import { NotificationsComponent } from './shared/notifications.component';

/** Cadre commun : navigation, thème et notifications autour des pages Praticiens et Dossiers patients. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, NotificationsComponent, ConfirmationComponent],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);
  private readonly confirmation = inject(ConfirmationService);
  protected readonly menuOuvert = signal(false);
  protected readonly menuUtilisateur = signal(false);
  protected readonly libelles: Record<string, string> = {
    ADMIN: 'Administrateur', MEDECIN: 'Médecin', PATIENT: 'Patient',
  };
  protected readonly initiales = computed(() =>
    this.auth.nom().split(/\s+/).map((mot) => mot[0] ?? '').join('').slice(0, 2).toUpperCase());

  protected async deconnexion(): Promise<void> {
    this.menuUtilisateur.set(false);
    const ok = await this.confirmation.demander({
      titre: 'Déconnexion', message: 'Voulez-vous fermer votre session MediBook ?', libelleOk: 'Se déconnecter',
    });
    if (ok) await this.auth.deconnexion();
  }
}
