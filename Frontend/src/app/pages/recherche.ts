import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { EMPTY, catchError, of, switchMap } from 'rxjs';
import { ApiService } from '../core/api';
import { AuthService } from '../core/auth';
import { ThemeService } from '../core/theme.service';
import { isoLocal } from '../core/dates';
import { messageErreur } from '../core/erreurs';
import { Medecin, Page } from '../core/modeles';
import { ChargementComponent } from '../shared/chargement.component';

/** Les filtres vivent dans l'URL : recherche partageable, bouton Retour du navigateur fonctionnel. */
@Component({
  selector: 'app-recherche',
  imports: [ReactiveFormsModule, RouterLink, DecimalPipe, ChargementComponent],
  host: { class: 'd-block', '[attr.data-bs-theme]': 'theme.theme()' },
  template: `
    <div class="bandeau d-flex flex-wrap align-items-center justify-content-between gap-3 mb-4">
      <div>
        <h1 class="h3 mb-1"><i class="bi bi-search-heart me-2"></i>Praticiens</h1>
        <div class="sous-titre">Médecins, spécialités et créneaux libres</div>
      </div>
      @if (auth.admin()) {
        <a class="btn btn-light" routerLink="/medecins/nouveau"><i class="bi bi-plus-lg me-1"></i>Ajouter un médecin</a>
      }
    </div>

    <div class="card border-0 shadow-sm mb-4">
      <form class="card-body row g-3 align-items-end" [formGroup]="form" (ngSubmit)="chercher()" role="search">
        <div class="col-sm-6 col-lg">
          <label class="form-label" for="f-nom">Nom</label>
          <input id="f-nom" class="form-control" formControlName="nom" autocomplete="off" />
        </div>
        <div class="col-sm-6 col-lg">
          <label class="form-label" for="f-specialite">Spécialité</label>
          <select id="f-specialite" class="form-select" formControlName="specialiteId">
            <option value="">Toutes</option>
            @for (s of specialites(); track s.id) { <option [value]="s.id">{{ s.libelle }}</option> }
          </select>
        </div>
        <div class="col-sm-6 col-lg">
          <label class="form-label" for="f-ville">Ville</label>
          <input id="f-ville" class="form-control" formControlName="ville" autocomplete="off" />
        </div>
        <div class="col-sm-6 col-lg">
          <label class="form-label" for="f-date">Libre le</label>
          <input id="f-date" class="form-control" type="date" formControlName="disponibleLe" [min]="aujourdhui" />
        </div>
        <div class="col-lg-auto d-flex gap-2">
          <button type="submit" class="btn btn-primary"><i class="bi bi-search me-1"></i>Rechercher</button>
          <button type="button" class="btn btn-outline-secondary" (click)="effacer()">Effacer</button>
        </div>
        @if (auth.admin()) {
          <div class="col-12">
            <div class="form-check">
              <input id="f-inactifs" class="form-check-input" type="checkbox" formControlName="inclureInactifs" />
              <label class="form-check-label" for="f-inactifs">Afficher aussi les médecins désactivés</label>
            </div>
          </div>
        }
      </form>
    </div>

    @if (erreur(); as e) { <div class="alert alert-danger" role="alert"><i class="bi bi-exclamation-octagon me-2"></i>{{ e }}</div> }
    @if (page(); as p) {
      <div class="card border-0 shadow-sm">
        <div class="card-body">
          <p class="small text-secondary mb-2" role="status">
            {{ p.page.totalElements }} {{ p.page.totalElements > 1 ? 'praticiens trouvés' : 'praticien trouvé' }}
          </p>
          <div class="table-responsive">
            <table class="table table-hover align-middle mb-0">
              <thead>
                <tr><th>Praticien</th><th>Spécialité</th><th>Ville</th><th>Tarif</th><th>Durée</th><th class="text-end">Actions</th></tr>
              </thead>
              <tbody>
                @for (m of p.content; track m.id) {
                  <tr class="cursor-pointer" (click)="ouvrir(m)">
                    <td>
                      <span class="d-flex align-items-center gap-2">
                        <span class="initiales" aria-hidden="true">{{ m.prenom[0] }}{{ m.nom[0] }}</span>
                        <span class="fw-semibold">Dr {{ m.prenom }} {{ m.nom }}
                          @if (!m.actif) { <span class="badge text-bg-secondary ms-1">Désactivé</span> }</span>
                      </span>
                    </td>
                    <td><span class="badge rounded-pill bg-primary-subtle text-primary">{{ m.specialite.libelle }}</span></td>
                    <td class="text-nowrap"><i class="bi bi-geo-alt text-secondary me-1"></i>{{ m.ville }}</td>
                    <td class="text-nowrap">{{ m.tarifConsultation === null ? '—' : (m.tarifConsultation | number: '1.0-2') + ' DT' }}</td>
                    <td class="text-nowrap">{{ m.dureeConsultationMinutes }} min</td>
                    <td class="text-end">
                      <a class="btn btn-sm btn-outline-primary text-nowrap" [routerLink]="['/medecins', m.id]" (click)="$event.stopPropagation()"
                        [attr.aria-label]="'Voir les créneaux de Dr ' + m.prenom + ' ' + m.nom"><i class="bi bi-calendar-week me-1"></i>Voir les créneaux</a>
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td colspan="6" class="text-center text-secondary py-5">
                      <i class="bi bi-inbox fs-2 d-block mb-2"></i>
                      Aucun praticien ne correspond. Retirez un filtre ou choisissez une autre date.
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          @if (p.page.totalPages > 1) {
            <nav class="d-flex justify-content-between align-items-center mt-3" aria-label="Pagination">
              <span class="small text-secondary">Page {{ p.page.number + 1 }} sur {{ p.page.totalPages }}</span>
              <span class="btn-group btn-group-sm">
                <button type="button" class="btn btn-outline-primary" [disabled]="p.page.number === 0" (click)="aller(p.page.number - 1)"><i class="bi bi-chevron-left"></i> Précédent</button>
                <button type="button" class="btn btn-outline-primary" [disabled]="p.page.number + 1 >= p.page.totalPages" (click)="aller(p.page.number + 1)">Suivant <i class="bi bi-chevron-right"></i></button>
              </span>
            </nav>
          }
        </div>
      </div>
    } @else if (!erreur()) { <app-chargement texte="Recherche des praticiens…" /> }
  `,
})
export class Recherche {
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);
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
  protected ouvrir(m: Medecin): void {
    this.router.navigate(['/medecins', m.id]);
  }
  protected aller(page: number): void {
    this.router.navigate([], { queryParams: { page }, queryParamsHandling: 'merge' });
  }
}
