import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService } from '../core/api';
import { AuthService } from '../core/auth';
import { ThemeService } from '../core/theme.service';
import { messageErreur } from '../core/erreurs';
import { Specialite } from '../core/modeles';
import { ChargementComponent } from '../shared/chargement.component';

/** Création (admin) et modification (admin ou médecin propriétaire) d'un profil. */
@Component({
  selector: 'app-profil',
  imports: [ReactiveFormsModule, RouterLink, ChargementComponent],
  host: { class: 'd-block', '[attr.data-bs-theme]': 'theme.theme()' },
  template: `
    <div class="bandeau mb-4">
      <h1 class="h3 mb-1"><i class="bi me-2" [class]="id() ? 'bi-pencil-square' : 'bi-person-plus'"></i>{{ id() ? 'Modifier le profil' : 'Nouveau médecin' }}</h1>
      <div class="sous-titre">Informations visibles par les patients</div>
    </div>
    @if (pret()) {
      <div class="card border-0 shadow-sm">
        <form class="card-body" [formGroup]="form" (ngSubmit)="enregistrer()" novalidate>
          <div class="row g-3">
            <div class="col-md-6">
              <label class="form-label" for="p-prenom">Prénom <span class="text-danger">*</span></label>
              <input id="p-prenom" class="form-control" formControlName="prenom" [class.is-invalid]="invalide('prenom')" />
            </div>
            <div class="col-md-6">
              <label class="form-label" for="p-nom">Nom <span class="text-danger">*</span></label>
              <input id="p-nom" class="form-control" formControlName="nom" [class.is-invalid]="invalide('nom')" />
            </div>
            <div class="col-md-6">
              <label class="form-label" for="p-email">E-mail <span class="text-danger">*</span></label>
              <input id="p-email" class="form-control" type="email" formControlName="email" [class.is-invalid]="invalide('email')" />
            </div>
            <div class="col-md-6">
              <label class="form-label" for="p-telephone">Téléphone</label>
              <input id="p-telephone" class="form-control" type="tel" placeholder="+216 71 000 000" formControlName="telephone" [class.is-invalid]="invalide('telephone')" />
            </div>
            <div class="col-md-6">
              <label class="form-label" for="p-specialite">Spécialité <span class="text-danger">*</span></label>
              <select id="p-specialite" class="form-select" formControlName="specialiteId" [class.is-invalid]="invalide('specialiteId')">
                <option [ngValue]="0" disabled>Choisir</option>
                @for (s of specialites(); track s.id) { <option [ngValue]="s.id">{{ s.libelle }}</option> }
              </select>
            </div>
            <div class="col-md-6">
              <label class="form-label" for="p-ville">Ville <span class="text-danger">*</span></label>
              <input id="p-ville" class="form-control" formControlName="ville" [class.is-invalid]="invalide('ville')" />
            </div>
            <div class="col-md-6">
              <label class="form-label" for="p-tarif">Tarif (dinars)</label>
              <input id="p-tarif" class="form-control" type="number" min="0" step="0.01" formControlName="tarifConsultation" [class.is-invalid]="invalide('tarifConsultation')" />
            </div>
            <div class="col-md-6">
              <label class="form-label" for="p-duree">Durée d'une consultation (minutes) <span class="text-danger">*</span></label>
              <input id="p-duree" class="form-control" type="number" min="5" max="240" formControlName="dureeConsultationMinutes" [class.is-invalid]="invalide('dureeConsultationMinutes')" />
            </div>
            <div class="col-12">
              <label class="form-label" for="p-adresse">Adresse du cabinet</label>
              <input id="p-adresse" class="form-control" formControlName="adresseCabinet" [class.is-invalid]="invalide('adresseCabinet')" />
            </div>
            <div class="col-12">
              <label class="form-label" for="p-bio">Biographie</label>
              <textarea id="p-bio" class="form-control" rows="4" formControlName="biographie" [class.is-invalid]="invalide('biographie')"></textarea>
            </div>
            @if (auth.admin()) {
            <div class="col-12">
              <label class="form-label" for="p-compte">Identifiant du compte Keycloak</label>
              <input id="p-compte" class="form-control" formControlName="utilisateurId" [class.is-invalid]="invalide('utilisateurId')" />
              <div class="form-text">Relie le profil au compte du médecin, qui pourra alors gérer son planning.</div>
            </div>
            }
          </div>
          @if (form.invalid && form.touched) { <div class="alert alert-danger py-2 mt-3 mb-0" role="alert">À corriger : {{ invalides() }}.</div> }
          @if (erreur(); as e) { <div class="alert alert-danger py-2 mt-3 mb-0" role="alert">{{ e }}</div> }
          <div class="d-flex justify-content-end gap-2 mt-4">
            <a class="btn btn-outline-secondary" [routerLink]="id() ? ['/medecins', id()] : ['/medecins']">Annuler</a>
            <button type="submit" class="btn btn-primary" [disabled]="occupe()"><i class="bi bi-save me-1"></i>Enregistrer</button>
          </div>
        </form>
      </div>
    } @else if (erreur()) { <div class="alert alert-danger" role="alert"><i class="bi bi-exclamation-octagon me-2"></i>{{ erreur() }}</div> }
    @else { <app-chargement texte="Chargement du profil…" /> }
  `,
})
export class Profil implements OnInit {
  readonly id = input<string>();
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);

  protected readonly specialites = signal<Specialite[]>([]);
  protected readonly pret = signal(false);
  protected readonly occupe = signal(false);
  protected readonly erreur = signal('');

  private readonly fb = inject(FormBuilder);
  protected readonly form = this.fb.nonNullable.group({
    prenom: ['', [Validators.required, Validators.maxLength(80)]],
    nom: ['', [Validators.required, Validators.maxLength(80)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    telephone: ['', Validators.pattern(/^[+0-9 ()-]{6,30}$/)],
    specialiteId: [0, Validators.min(1)],
    ville: ['', [Validators.required, Validators.maxLength(80)]],
    tarifConsultation: this.fb.control<number | null>(null, Validators.min(0)),
    dureeConsultationMinutes: [30, [Validators.required, Validators.min(5), Validators.max(240)]],
    adresseCabinet: ['', Validators.maxLength(255)],
    biographie: ['', Validators.maxLength(1000)],
    utilisateurId: ['', Validators.maxLength(64)],
  });
  private readonly noms: Record<string, string> = {
    prenom: 'prénom', nom: 'nom', email: 'e-mail', telephone: 'téléphone', specialiteId: 'spécialité', ville: 'ville',
    tarifConsultation: 'tarif', dureeConsultationMinutes: 'durée (5 à 240 minutes)', adresseCabinet: 'adresse',
    biographie: 'biographie (1000 caractères au plus)', utilisateurId: 'identifiant du compte',
  };

  ngOnInit(): void {
    const erreur = (e: unknown) => this.erreur.set(messageErreur(e));
    this.api.specialites().subscribe({
      next: (liste) => {
        this.specialites.set(liste);
        const id = this.id();
        if (!id) return this.pret.set(true);
        this.api.medecin(Number(id)).subscribe({
          next: (m) => {
            if (!this.auth.peutGerer(m)) {
              this.erreur.set('Vous ne pouvez modifier que votre propre profil.');
              return;
            }
            this.form.setValue({
              prenom: m.prenom, nom: m.nom, email: m.email, telephone: m.telephone ?? '', specialiteId: m.specialite.id,
              ville: m.ville, tarifConsultation: m.tarifConsultation, dureeConsultationMinutes: m.dureeConsultationMinutes,
              adresseCabinet: m.adresseCabinet ?? '', biographie: m.biographie ?? '', utilisateurId: m.utilisateurId ?? '',
            });
            this.pret.set(true);
          },
          error: erreur,
        });
      },
      error: erreur,
    });
  }

  protected invalide(champ: string): boolean {
    const c = this.form.get(champ);
    return !!c && c.invalid && c.touched;
  }

  protected invalides(): string {
    return Object.entries(this.form.controls).filter(([, c]) => c.invalid).map(([n]) => this.noms[n]).join(', ');
  }

  protected enregistrer(): void {
    if (this.form.invalid) return this.form.markAllAsTouched();
    const v = this.form.getRawValue();
    const vide = (s: string) => s.trim() || null;
    this.occupe.set(true);
    this.erreur.set('');
    this.api.enregistrerMedecin(this.id() ? Number(this.id()) : null, {
      ...v, telephone: vide(v.telephone), adresseCabinet: vide(v.adresseCabinet),
      biographie: vide(v.biographie), utilisateurId: vide(v.utilisateurId),
    }).subscribe({
      next: (m) => this.router.navigate(['/medecins', m.id]),
      error: (e) => { this.occupe.set(false); this.erreur.set(messageErreur(e)); },
    });
  }
}
