import { Component, computed, signal } from '@angular/core';
import { BRIQUES, SCENARIOS } from './architecture.data';

/** Page pédagogique : rôle de chaque microservice et trajet d'une demande, étape par étape. Contenu fixe, sans appel API. */
@Component({
  selector: 'app-architecture',
  template: `
    <div class="bandeau mb-4">
      <h2 class="h3 mb-1"><i class="bi bi-diagram-3 me-2"></i>Comment ça marche</h2>
      <div class="sous-titre">Le trajet d'une demande dans MediBook, et le rôle de chaque brique</div>
    </div>

    <div class="card border-0 shadow-sm mb-4">
      <div class="card-body p-4">
        <ul class="nav nav-pills flex-column flex-md-row gap-2 mb-3">
          @for (s of scenarios; track s.titre; let i = $index) {
            <li class="nav-item">
              <button type="button" class="nav-link text-start" [class.active]="i === scenario()" (click)="choisir(i)">
                <i class="bi {{ s.icone }} me-1"></i>{{ s.titre }}
              </button>
            </li>
          }
        </ul>
        <p class="text-secondary">{{ courant().resume }}</p>

        <div class="trajet mb-4" aria-hidden="true">
          @for (n of courant().etapes; track $index; let i = $index) {
            @if (i > 0) { <i class="bi" [class]="n.asynchrone ? 'bi-three-dots' : 'bi-arrow-right'" [class.text-primary]="i <= etape()" [class.opacity-25]="i > etape()"></i> }
            <div class="noeud" [class.actif]="i === etape()" [class.passe]="i < etape()">
              <i class="bi {{ n.icone }} fs-5"></i><span>{{ n.ou }}</span>
            </div>
          }
        </div>

        @let e = courant().etapes[etape()];
        <div class="bg-body-tertiary rounded-3 p-3 p-md-4" aria-live="polite">
          <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
            <span class="fw-semibold fs-5">{{ etape() + 1 }}. {{ e.titre }}</span>
            @if (e.asynchrone) { <span class="badge text-bg-warning">Asynchrone : personne n'attend</span> }
          </div>
          <p class="mb-2">{{ e.detail }}</p>
          <p class="mb-0 text-secondary"><i class="bi bi-lightbulb me-1"></i><strong>Pourquoi ?</strong> {{ e.pourquoi }}</p>
        </div>

        <div class="d-flex justify-content-between align-items-center mt-3">
          <button type="button" class="btn btn-outline-primary" [disabled]="etape() === 0" (click)="etape.set(etape() - 1)">
            <i class="bi bi-chevron-left me-1"></i>Précédent
          </button>
          <span class="small text-secondary">Étape {{ etape() + 1 }} sur {{ courant().etapes.length }}</span>
          <button type="button" class="btn btn-primary" [disabled]="etape() === courant().etapes.length - 1" (click)="etape.set(etape() + 1)">
            Suivant<i class="bi bi-chevron-right ms-1"></i>
          </button>
        </div>
      </div>
    </div>

    <h3 class="h5 mb-3">Les briques du projet</h3>
    <div class="row g-3">
      @for (b of briques; track b.nom) {
        <div class="col-md-6 col-xl-4">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <div class="d-flex align-items-center gap-2 mb-2">
                <i class="bi {{ b.icone }} fs-4 text-primary"></i>
                <span class="fw-semibold flex-grow-1">{{ b.nom }}</span>
                <span class="badge bg-body-tertiary text-body border">{{ b.port }}</span>
              </div>
              <p class="mb-2">{{ b.role }}</p>
              <p class="small text-secondary mb-0"><strong>Sans elle :</strong> {{ b.sans }}</p>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .trajet { display: flex; flex-wrap: wrap; align-items: center; gap: .5rem; }
    .noeud { display: flex; align-items: center; gap: .5rem; padding: .5rem .8rem; border-radius: .6rem;
      border: 1px solid var(--bs-border-color); color: var(--bs-secondary-color); font-size: .875rem; transition: background-color .2s, color .2s; }
    .noeud.passe { border-color: var(--mb-accent); color: var(--bs-body-color); }
    .noeud.actif { background: var(--mb-marque); border-color: var(--mb-marque); color: #fff; font-weight: 600; }
  `],
})
export class ArchitectureComponent {
  readonly scenarios = SCENARIOS;
  readonly briques = BRIQUES;
  readonly scenario = signal(0);
  readonly etape = signal(0);
  readonly courant = computed(() => this.scenarios[this.scenario()]);

  choisir(i: number): void {
    this.scenario.set(i);
    this.etape.set(0);
  }
}
