import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService } from '../core/api';
import { AuthService } from '../core/auth';
import { messageErreur } from '../core/erreurs';
import { Specialite } from '../core/modeles';

/** Création (admin) et modification (admin ou médecin propriétaire) d'un profil. */
@Component({
  selector: 'app-profil',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <h1>{{ id() ? 'Modifier le profil' : 'Nouveau médecin' }}</h1>
    @if (pret()) {
      <form class="fiche-form" [formGroup]="form" (ngSubmit)="enregistrer()">
        <div class="grille">
          <label>Prénom <input id="p-prenom" formControlName="prenom" /></label>
          <label>Nom <input id="p-nom" formControlName="nom" /></label>
          <label>E-mail <input id="p-email" type="email" formControlName="email" /></label>
          <label>Téléphone (facultatif) <input id="p-telephone" type="tel" formControlName="telephone" placeholder="+216 71 000 000" /></label>
          <label>Spécialité
            <select id="p-specialite" formControlName="specialiteId">
              <option [ngValue]="0" disabled>Choisir</option>
              @for (s of specialites(); track s.id) { <option [ngValue]="s.id">{{ s.libelle }}</option> }
            </select>
          </label>
          <label>Ville <input id="p-ville" formControlName="ville" /></label>
          <label>Tarif en dinars (facultatif) <input id="p-tarif" type="number" min="0" step="0.01" formControlName="tarifConsultation" /></label>
          <label>Durée d'une consultation (minutes) <input id="p-duree" type="number" min="5" max="240" formControlName="dureeConsultationMinutes" /></label>
        </div>
        <label>Adresse du cabinet (facultatif) <input id="p-adresse" formControlName="adresseCabinet" /></label>
        <label>Biographie (facultatif) <textarea id="p-bio" rows="4" formControlName="biographie"></textarea></label>
        @if (auth.admin()) {
          <label>Identifiant du compte Keycloak (facultatif) <input id="p-compte" formControlName="utilisateurId" />
            <small>Relie le profil au compte du médecin, qui pourra alors gérer son planning.</small></label>
        }
        @if (form.invalid && form.touched) {
          <p class="alerte" role="alert">À corriger : {{ invalides() }}.</p>
        }
        @if (erreur(); as e) { <p class="alerte" role="alert">{{ e }}</p> }
        <div class="actions">
          <button type="submit" [disabled]="occupe()">Enregistrer</button>
          <a class="bouton secondaire" [routerLink]="id() ? ['/medecins', id()] : ['/medecins']">Annuler</a>
        </div>
      </form>
    } @else if (erreur()) { <p class="alerte" role="alert">{{ erreur() }}</p> } @else { <p role="status">Chargement…</p> }
  `,
})
export class Profil implements OnInit {
  readonly id = input<string>();
  protected readonly auth = inject(AuthService);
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
