import { Component, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { AuthService } from '../core/auth';
import { messageErreur } from '../core/erreurs';
import { telephoneOuNull, telephoneValide } from './utilisateur.models';
import { UtilisateursApiService } from './utilisateurs-api.service';

function memeMotDePasse(form: AbstractControl): ValidationErrors | null {
  return form.get('motDePasse')?.value === form.get('confirmation')?.value ? null : { confirmation: true };
}

/** Page publique : création d'un compte patient, puis connexion par Keycloak. */
@Component({
  selector: 'app-inscription',
  imports: [ReactiveFormsModule],
  template: `
    <div class="mx-auto" style="max-width: 44rem">
      <div class="bandeau mb-4">
        <h1 class="h3 mb-1"><i class="bi bi-person-plus me-2"></i>Créer un compte patient</h1>
        <div class="sous-titre">Pour consulter les praticiens et votre dossier médical</div>
      </div>
      <div class="card border-0 shadow-sm">
        @if (cree(); as email) {
          <div class="card-body text-center py-5" role="status">
            <i class="bi bi-check-circle text-success fs-1"></i>
            <h2 class="h4 mt-2">Votre compte est créé</h2>
            <p class="text-secondary">Connectez-vous avec <strong>{{ email }}</strong> et votre mot de passe.</p>
            <button type="button" class="btn btn-primary" (click)="auth.connexion()"><i class="bi bi-box-arrow-in-right me-1"></i>Se connecter</button>
            @if (auth.indisponible()) { <div class="alert alert-danger py-2 mt-3 mb-0" role="alert">Le serveur de connexion ne répond pas. Réessayez dans un instant.</div> }
          </div>
        } @else {
          <form class="card-body" [formGroup]="form" (ngSubmit)="envoyer()" novalidate>
            <div class="row g-3">
              <div class="col-md-6">
                <label class="form-label" for="i-prenom">Prénom <span class="text-danger">*</span></label>
                <input id="i-prenom" class="form-control" autocomplete="given-name" formControlName="prenom" [class.is-invalid]="invalide('prenom')" />
                <div class="invalid-feedback">Indiquez votre prénom (80 caractères au plus).</div>
              </div>
              <div class="col-md-6">
                <label class="form-label" for="i-nom">Nom <span class="text-danger">*</span></label>
                <input id="i-nom" class="form-control" autocomplete="family-name" formControlName="nom" [class.is-invalid]="invalide('nom')" />
                <div class="invalid-feedback">Indiquez votre nom (80 caractères au plus).</div>
              </div>
              <div class="col-md-6">
                <label class="form-label" for="i-email">E-mail <span class="text-danger">*</span></label>
                <input id="i-email" class="form-control" type="email" autocomplete="email" formControlName="email" [class.is-invalid]="invalide('email')" />
                <div class="invalid-feedback">Indiquez une adresse valide, par exemple nom&#64;exemple.tn.</div>
              </div>
              <div class="col-md-6">
                <label class="form-label" for="i-telephone">Téléphone</label>
                <input id="i-telephone" class="form-control" type="tel" autocomplete="tel" placeholder="+216 98 123 456" formControlName="telephone" [class.is-invalid]="invalide('telephone')" />
                <div class="invalid-feedback">Entre 8 et 15 chiffres.</div>
              </div>
              <div class="col-md-6">
                <label class="form-label" for="i-mdp">Mot de passe <span class="text-danger">*</span></label>
                <input id="i-mdp" class="form-control" type="password" autocomplete="new-password" formControlName="motDePasse" [class.is-invalid]="invalide('motDePasse')" aria-describedby="i-mdp-aide" />
                <div id="i-mdp-aide" class="form-text">8 caractères au moins.</div>
              </div>
              <div class="col-md-6">
                <label class="form-label" for="i-confirmation">Confirmer le mot de passe <span class="text-danger">*</span></label>
                <input id="i-confirmation" class="form-control" type="password" autocomplete="new-password" formControlName="confirmation" [class.is-invalid]="confirmationInvalide()" />
                <div class="invalid-feedback">Les deux mots de passe sont différents.</div>
              </div>
            </div>
            @if (erreur(); as e) { <div class="alert alert-danger py-2 mt-3 mb-0" role="alert">{{ e }}</div> }
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-4">
              <button type="button" class="btn btn-link px-0" (click)="auth.connexion()">J'ai déjà un compte</button>
              <button type="submit" class="btn btn-primary" [disabled]="enCours()">
                @if (enCours()) { <span class="spinner-border spinner-border-sm me-1"></span> }
                Créer mon compte
              </button>
            </div>
          </form>
        }
      </div>
    </div>
  `,
})
export class InscriptionComponent {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(UtilisateursApiService);
  protected readonly cree = signal('');
  protected readonly erreur = signal('');
  protected readonly enCours = signal(false);
  readonly form = inject(FormBuilder).nonNullable.group({
    prenom: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(80)]],
    nom: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(80)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(160)]],
    telephone: ['', telephoneValide],
    motDePasse: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(100)]],
    confirmation: '',
  }, { validators: memeMotDePasse });

  protected invalide(champ: string): boolean {
    const c = this.form.get(champ)!;
    return c.invalid && c.touched;
  }

  protected confirmationInvalide(): boolean {
    return this.form.hasError('confirmation') && this.form.controls.confirmation.touched;
  }

  envoyer(): void {
    if (this.form.invalid) return this.form.markAllAsTouched();
    const { confirmation, ...v } = this.form.getRawValue();
    this.enCours.set(true);
    this.erreur.set('');
    this.api.inscrire({ ...v, nom: v.nom.trim(), prenom: v.prenom.trim(), telephone: telephoneOuNull(v.telephone) }).subscribe({
      next: (u) => { this.form.reset(); this.enCours.set(false); this.cree.set(u.email); },
      error: (e) => { this.enCours.set(false); this.erreur.set(messageErreur(e)); },
    });
  }
}
