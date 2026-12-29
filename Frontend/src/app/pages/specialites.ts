import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiService } from '../core/api';
import { messageErreur } from '../core/erreurs';
import { Specialite } from '../core/modeles';
import { Modale } from '../shared/modale';

@Component({
  selector: 'app-specialites',
  imports: [ReactiveFormsModule, Modale],
  template: `
    <div class="entete">
      <h1>Spécialités</h1>
      <button type="button" (click)="editer(null)">Ajouter une spécialité</button>
    </div>
    @if (info(); as i) { <p class="succes" role="status">{{ i }}</p> }
    @if (erreur() && !fenetre()) { <p class="alerte" role="alert">{{ erreur() }}</p> }
    <ul class="liste specialites">
      @for (s of liste(); track s.id) {
        <li>
          <div><h2>{{ s.libelle }}</h2><p>{{ s.description }}</p></div>
          <div class="actions">
            <button type="button" class="secondaire" [attr.aria-label]="'Modifier ' + s.libelle" (click)="editer(s)">Modifier</button>
            <button type="button" class="danger" [attr.aria-label]="'Supprimer ' + s.libelle" (click)="demander(s)">Supprimer</button>
          </div>
        </li>
      }
    </ul>
    @if (fenetre() === 'edition') {
      <app-modale [titre]="choisie() ? 'Modifier la spécialité' : 'Ajouter une spécialité'" (fermer)="fenetre.set(null)">
        <form [formGroup]="form" (ngSubmit)="enregistrer()">
          <label>Libellé <input id="s-libelle" formControlName="libelle" /></label>
          <label>Description (facultatif) <textarea id="s-description" rows="3" formControlName="description"></textarea></label>
          @if (form.invalid && form.touched) { <p class="alerte" role="alert">Le libellé est obligatoire (100 caractères au plus).</p> }
          @if (erreur(); as e) { <p class="alerte" role="alert">{{ e }}</p> }
          <div class="actions"><button type="submit">Enregistrer</button></div>
        </form>
      </app-modale>
    }
    @if (fenetre() === 'suppression') {
      <app-modale titre="Supprimer cette spécialité ?" (fermer)="fenetre.set(null)">
        <p>« {{ choisie()!.libelle }} » sera supprimée. C'est impossible si des médecins y sont rattachés.</p>
        @if (erreur(); as e) { <p class="alerte" role="alert">{{ e }}</p> }
        <div class="actions"><button type="button" class="danger" (click)="supprimer()">Supprimer</button></div>
      </app-modale>
    }
  `,
})
export class Specialites {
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
