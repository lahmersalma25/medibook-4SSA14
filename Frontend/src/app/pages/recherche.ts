import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { EMPTY, catchError, of, switchMap } from 'rxjs';
import { ApiService } from '../core/api';
import { AuthService } from '../core/auth';
import { isoLocal } from '../core/dates';
import { messageErreur } from '../core/erreurs';
import { Medecin, Page } from '../core/modeles';

/** Les filtres vivent dans l'URL : recherche partageable, bouton Retour du navigateur fonctionnel. */
@Component({
  selector: 'app-recherche',
  imports: [ReactiveFormsModule, RouterLink, DecimalPipe],
  template: `
    <div class="entete">
      <h1>Praticiens</h1>
      @if (auth.admin()) { <a class="bouton" routerLink="/medecins/nouveau">Ajouter un médecin</a> }
    </div>
    <form class="filtres" [formGroup]="form" (ngSubmit)="chercher()" role="search">
      <label>Nom <input id="f-nom" formControlName="nom" autocomplete="off" /></label>
      <label>Spécialité
        <select id="f-specialite" formControlName="specialiteId">
          <option value="">Toutes</option>
          @for (s of specialites(); track s.id) { <option [value]="s.id">{{ s.libelle }}</option> }
        </select>
      </label>
      <label>Ville <input id="f-ville" formControlName="ville" autocomplete="off" /></label>
      <label>Libre le <input id="f-date" type="date" formControlName="disponibleLe" [min]="aujourdhui" /></label>
      <div class="actions">
        <button type="submit">Rechercher</button>
        <button type="button" class="lien" (click)="effacer()">Effacer</button>
      </div>
      @if (auth.admin()) {
        <label class="case"><input id="f-inactifs" type="checkbox" formControlName="inclureInactifs" /> Afficher aussi les médecins désactivés</label>
      }
    </form>

    @if (erreur(); as e) { <p class="alerte" role="alert">{{ e }}</p> }
    @if (page(); as p) {
      <p class="compte-rendu" role="status">
        {{ p.page.totalElements }} {{ p.page.totalElements > 1 ? 'praticiens trouvés' : 'praticien trouvé' }}
      </p>
      <ul class="liste">
        @for (m of p.content; track m.id) {
          <li [class.inactif]="!m.actif">
            <div class="initiales" aria-hidden="true">{{ m.prenom[0] }}{{ m.nom[0] }}</div>
            <div>
              <h2><a [routerLink]="['/medecins', m.id]">Dr {{ m.prenom }} {{ m.nom }}</a></h2>
              <p>{{ m.specialite.libelle }}, {{ m.ville }}@if (!m.actif) { <strong> (désactivé)</strong> }</p>
            </div>
            <p class="tarif">
              @if (m.tarifConsultation !== null) { <strong>{{ m.tarifConsultation | number: '1.0-2' }} DT</strong> }
              <span>{{ m.dureeConsultationMinutes }} min</span>
            </p>
            <a class="bouton secondaire" [routerLink]="['/medecins', m.id]"
              [attr.aria-label]="'Voir les créneaux de Dr ' + m.prenom + ' ' + m.nom">Voir les créneaux</a>
          </li>
        } @empty {
          <li class="vide">Aucun praticien ne correspond. Retirez un filtre ou choisissez une autre date.</li>
        }
      </ul>
      @if (p.page.totalPages > 1) {
        <nav class="pages" aria-label="Pagination">
          <button type="button" class="secondaire" [disabled]="p.page.number === 0" (click)="aller(p.page.number - 1)">Précédent</button>
          <span>Page {{ p.page.number + 1 }} sur {{ p.page.totalPages }}</span>
          <button type="button" class="secondaire" [disabled]="p.page.number + 1 >= p.page.totalPages" (click)="aller(p.page.number + 1)">Suivant</button>
        </nav>
      }
    } @else if (!erreur()) { <p role="status">Chargement…</p> }
  `,
})
export class Recherche {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly aujourdhui = isoLocal(new Date());
  protected readonly page = signal<Page<Medecin> | null>(null);
  protected readonly erreur = signal('');
  protected readonly specialites = toSignal(this.api.specialites().pipe(catchError(() => of([]))), { initialValue: [] });
  protected readonly form = inject(FormBuilder).nonNullable.group({
    nom: '', specialiteId: '', ville: '', disponibleLe: '', inclureInactifs: false,
  });

  constructor() {
    this.route.queryParamMap.pipe(
      switchMap((q) => {
        const filtre = {
          nom: q.get('nom') ?? '', specialiteId: q.get('specialiteId') ?? '', ville: q.get('ville') ?? '',
          disponibleLe: q.get('disponibleLe') ?? '', inclureInactifs: this.auth.admin() && q.get('inclureInactifs') === 'true',
        };
        this.form.setValue(filtre);
        this.erreur.set('');
        return this.api.medecins({ ...filtre, page: Number(q.get('page') ?? 0), size: 10 }).pipe(
          catchError((e: HttpErrorResponse) => {
            this.page.set(null);
            this.erreur.set(messageErreur(e));
            return EMPTY;
          }),
        );
      }),
      takeUntilDestroyed(),
    ).subscribe((p) => this.page.set(p));
  }

  protected chercher(): void {
    const v = this.form.getRawValue();
    this.router.navigate([], {
      queryParams: Object.fromEntries(Object.entries(v).filter(([, x]) => x).map(([k, x]) => [k, typeof x === 'string' ? x.trim() : x])),
      onSameUrlNavigation: 'reload',
    });
  }
  protected effacer(): void {
    this.form.reset();
    this.chercher();
  }
  protected aller(page: number): void {
    this.router.navigate([], { queryParams: { page }, queryParamsHandling: 'merge' });
  }
}
