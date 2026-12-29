import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiService } from '../core/api';
import { ThemeService } from '../core/theme.service';
import { messageErreur } from '../core/erreurs';
import { Specialite } from '../core/modeles';
import { Modale } from '../shared/modale';

@Component({
  selector: 'app-specialites',
  imports: [ReactiveFormsModule, Modale],
  host: { class: 'd-block', '[attr.data-bs-theme]': 'theme.theme()' },
  template: `
    <div class="bandeau d-flex flex-wrap align-items-center justify-content-between gap-3 mb-4">
      <div>
        <h1 class="h3 mb-1"><i class="bi bi-tags me-2"></i>Spécialités</h1>
        <div class="sous-titre">Référentiel utilisé par les profils des médecins</div>
      </div>
      <button type="button" class="btn btn-light" (click)="editer(null)"><i class="bi bi-plus-lg me-1"></i>Ajouter une spécialité</button>
    </div>
    @if (info(); as i) { <div class="alert alert-success" role="status"><i class="bi bi-check-circle me-2"></i>{{ i }}</div> }
    @if (erreur() && !fenetre()) { <div class="alert alert-danger" role="alert"><i class="bi bi-exclamation-octagon me-2"></i>{{ erreur() }}</div> }
    <div class="card border-0 shadow-sm">
      <div class="card-body table-responsive">
        <table class="table table-hover align-middle mb-0">
          <thead><tr><th>Spécialité</th><th>Description</th><th class="text-end">Actions</th></tr></thead>
          <tbody>
            @for (s of liste(); track s.id) {
              <tr>
                <td class="fw-semibold">{{ s.libelle }}</td>
                <td class="text-secondary">{{ s.description || '—' }}</td>
                <td class="text-end text-nowrap">
                  <button type="button" class="btn btn-sm btn-outline-primary me-1" [attr.aria-label]="'Modifier ' + s.libelle" (click)="editer(s)"><i class="bi bi-pencil me-1"></i>Modifier</button>
                  <button type="button" class="btn btn-sm btn-outline-danger" [attr.aria-label]="'Supprimer ' + s.libelle" (click)="demander(s)"><i class="bi bi-trash me-1"></i>Supprimer</button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (fenetre() === 'edition') {
      <app-modale [titre]="choisie() ? 'Modifier la spécialité' : 'Ajouter une spécialité'" icone="bi-tags" (fermer)="fenetre.set(null)">
        <form [formGroup]="form" (ngSubmit)="enregistrer()">
          <div class="mb-3">
            <label class="form-label" for="s-libelle">Libellé <span class="text-danger">*</span></label>
            <input id="s-libelle" class="form-control" formControlName="libelle" />
          </div>
          <label class="form-label" for="s-description">Description</label>
          <textarea id="s-description" class="form-control" rows="3" formControlName="description"></textarea>
          @if (form.invalid && form.touched) { <div class="alert alert-danger py-2 mt-3 mb-0" role="alert">Le libellé est obligatoire (100 caractères au plus).</div> }
          @if (erreur(); as e) { <div class="alert alert-danger py-2 mt-3 mb-0" role="alert">{{ e }}</div> }
          <div class="d-flex justify-content-end mt-4"><button type="submit" class="btn btn-primary"><i class="bi bi-save me-1"></i>Enregistrer</button></div>
        </form>
      </app-modale>
    }
    @if (fenetre() === 'suppression') {
      <app-modale titre="Supprimer cette spécialité ?" icone="bi-trash" (fermer)="fenetre.set(null)">
        <p>« {{ choisie()!.libelle }} » sera supprimée. C'est impossible si des médecins y sont rattachés.</p>
        @if (erreur(); as e) { <div class="alert alert-danger py-2" role="alert">{{ e }}</div> }
        <div class="d-flex justify-content-end"><button type="button" class="btn btn-danger" (click)="supprimer()">Supprimer</button></div>
      </app-modale>
    }
  `,
})
export class Specialites {
  protected readonly theme = inject(ThemeService);
  private readonly api = inject(ApiService);
  protected readonly liste = signal<Specialite[]>([]);
  protected readonly choisie = signal<Specialite | null>(null);
  protected readonly fenetre = signal<'edition' | 'suppression' | null>(null);
  protected readonly erreur = signal('');
  protected readonly info = signal('');
  protected readonly form = inject(FormBuilder).nonNullable.group({
    libelle: ['', [Validators.required, Validators.maxLength(100)]],
    description: ['', Validators.maxLength(500)],
  });

  constructor() {
    this.charger();
  }
  protected editer(s: Specialite | null): void {
    this.form.reset({ libelle: s?.libelle ?? '', description: s?.description ?? '' });
    this.ouvrir('edition', s);
  }
  protected demander(s: Specialite): void {
    this.ouvrir('suppression', s);
  }
  protected enregistrer(): void {
    if (this.form.invalid) return this.form.markAllAsTouched();
    const { libelle, description } = this.form.getRawValue();
    this.api.enregistrerSpecialite(this.choisie()?.id ?? null, { libelle, description: description.trim() || null }).subscribe({
      next: () => this.terminer('Spécialité enregistrée.'),
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }
  protected supprimer(): void {
    this.api.supprimerSpecialite(this.choisie()!.id).subscribe({
      next: () => this.terminer('Spécialité supprimée.'),
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }
  private ouvrir(f: 'edition' | 'suppression', s: Specialite | null): void {
    this.choisie.set(s);
    this.erreur.set('');
    this.info.set('');
    this.fenetre.set(f);
  }
  private terminer(message: string): void {
    this.fenetre.set(null);
    this.erreur.set('');
    this.info.set(message);
    this.charger();
  }
  private charger(): void {
    this.api.specialites().subscribe({
      next: (l) => this.liste.set(l),
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }
}
