import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { EMPTY, Subject, catchError, forkJoin, switchMap } from 'rxjs';
import { CONFIG } from '../core/config';
import { messageErreur } from '../core/erreurs';
import { MedecinsNomsService } from '../dossiers/medecins-noms.service';
import { ChargementComponent } from '../shared/chargement.component';

interface Repartition { libelle: string; nombre: number }
interface Indicateurs {
  jours: number; rendezVous: number; annules: number; termines: number; consultations: number; tauxAnnulation: number;
  medecins: { medecinId: number; rendezVous: number; annules: number; termines: number; consultations: number; tauxAnnulation: number }[];
  jourSemaine: Repartition[]; heures: Repartition[];
}
interface Recommandation { niveau: 'ALERTE' | 'CONSEIL' | 'INFO'; titre: string; explication: string; medecinId: number | null }

/** Vue ADMIN du microservice partagé : chiffres agrégés et conseils, sans donnée de patient. */
@Component({
  selector: 'app-tableau-de-bord',
  imports: [DecimalPipe, FormsModule, ChargementComponent],
  template: `
    <div class="bandeau d-flex flex-wrap align-items-center justify-content-between gap-3 mb-4">
      <div>
        <h1 class="h3 mb-1"><i class="bi bi-bar-chart me-2"></i>Tableau de bord</h1>
        <div class="sous-titre">Activité de la plateforme et aide à la décision, sans donnée de patient</div>
      </div>
      <div class="d-flex gap-2">
        <select class="form-select" aria-label="Période" [ngModel]="jours()" (ngModelChange)="jours.set($event); charger()">
          @for (j of periodes; track j) { <option [ngValue]="j">{{ j }} derniers jours</option> }
        </select>
        <button type="button" class="btn btn-outline-light" (click)="charger()" aria-label="Actualiser" title="Actualiser"><i class="bi bi-arrow-clockwise"></i></button>
      </div>
    </div>

    @if (erreur(); as e) {
      <div class="alert alert-danger" role="alert">{{ e }} <button type="button" class="btn btn-sm btn-outline-danger ms-2" (click)="charger()">Réessayer</button></div>
    } @else if (donnees(); as d) {
      <div class="row g-3 mb-4">
        @for (c of cartes(); track c.libelle) {
          <div class="col-6 col-lg-3"><div class="card border-0 shadow-sm h-100"><div class="card-body">
            <div class="fs-3 fw-bold">{{ c.valeur | number: '1.0-1' }}{{ c.unite }}</div><div class="small text-secondary">{{ c.libelle }}</div>
          </div></div></div>
        }
      </div>

      <section class="card border-0 shadow-sm mb-4"><div class="card-body">
        <h2 class="h5 mb-3"><i class="bi bi-lightbulb me-2 text-primary"></i>Conseils</h2>
        @for (r of conseils(); track $index) {
          <div class="alert mb-2 {{ styles[r.niveau] }}">
            <div class="fw-semibold">{{ r.titre }}@if (r.medecinId !== null) { : {{ noms.nom(r.medecinId) }} }</div>
            <div class="small">{{ r.explication }}</div>
          </div>
        }
      </div></section>

      <div class="row g-4 mb-4">
        @for (g of graphiques(); track g.titre) {
          <div class="col-lg-6"><section class="card border-0 shadow-sm h-100"><div class="card-body">
            <h2 class="h5 mb-3">{{ g.titre }}</h2>
            @for (b of g.barres; track b.libelle) {
              <div class="d-flex align-items-center gap-2 mb-2">
                <span class="small" style="width: 5rem">{{ b.libelle }}</span>
                <div class="progress flex-grow-1" style="height: .75rem" aria-hidden="true"><div class="progress-bar bg-primary" [style.width.%]="b.largeur"></div></div>
                <span class="small fw-semibold text-end" style="width: 2rem">{{ b.nombre }}</span>
              </div>
            } @empty { <p class="text-secondary mb-0">Aucun rendez-vous sur la période.</p> }
          </div></section></div>
        }
      </div>

      <section class="card border-0 shadow-sm"><div class="card-body">
        <h2 class="h5 mb-3">Par médecin</h2>
        <div class="table-responsive"><table class="table align-middle mb-0">
          <thead><tr><th>Médecin</th><th class="text-end">Rendez-vous</th><th class="text-end">Terminés</th><th class="text-end">Annulés</th><th class="text-end">Taux</th><th class="text-end">Consultations</th></tr></thead>
          <tbody>
            @for (m of d.medecins; track m.medecinId) {
              <tr><td>{{ noms.nom(m.medecinId) }}</td><td class="text-end">{{ m.rendezVous }}</td><td class="text-end">{{ m.termines }}</td><td class="text-end">{{ m.annules }}</td><td class="text-end">{{ m.tauxAnnulation | number: '1.0-1' }} %</td><td class="text-end">{{ m.consultations }}</td></tr>
            } @empty { <tr><td colspan="6" class="text-center text-secondary py-4">Aucune activité sur la période.</td></tr> }
          </tbody>
        </table></div>
      </div></section>
    } @else { <app-chargement texte="Calcul des indicateurs…" /> }
  `,
})
export class TableauDeBordComponent {
  private readonly http = inject(HttpClient);
  protected readonly noms = inject(MedecinsNomsService);
  protected readonly periodes = [7, 30, 90, 365];
  protected readonly styles = { ALERTE: 'alert-danger', CONSEIL: 'alert-warning', INFO: 'alert-info' };
  protected readonly jours = signal(30);
  protected readonly donnees = signal<Indicateurs | null>(null);
  protected readonly conseils = signal<Recommandation[]>([]);
  protected readonly erreur = signal('');
  private readonly demandes = new Subject<void>();

  protected readonly cartes = computed(() => {
    const d = this.donnees()!;
    return [
      { libelle: 'Rendez-vous', valeur: d.rendezVous, unite: '' },
      { libelle: 'Terminés', valeur: d.termines, unite: '' },
      { libelle: 'Annulés ou refusés', valeur: d.tauxAnnulation, unite: ' %' },
      { libelle: 'Consultations', valeur: d.consultations, unite: '' },
    ];
  });
  protected readonly graphiques = computed(() => {
    const barres = (l: Repartition[]) => {
      const max = Math.max(1, ...l.map((x) => x.nombre));
      return l.map((x) => ({ ...x, largeur: (100 * x.nombre) / max }));
    };
    const d = this.donnees()!;
    return [
      { titre: 'Rendez-vous par jour', barres: barres(d.jourSemaine) },
      { titre: 'Rendez-vous par heure', barres: barres(d.heures) },
    ];
  });

  constructor() {
    this.noms.charger();
    this.demandes.pipe(
      switchMap(() => {
        const lire = <T>(chemin: string) => this.http.get<T>(`${CONFIG.gatewayUrl}/api/analytique/${chemin}`, { params: { jours: this.jours() } });
        return forkJoin([lire<Indicateurs>('indicateurs'), lire<Recommandation[]>('recommandations')]).pipe(
          catchError((e) => { this.erreur.set(messageErreur(e)); return EMPTY; }));
      }),
      takeUntilDestroyed(),
    ).subscribe(([indicateurs, conseils]) => { this.conseils.set(conseils); this.donnees.set(indicateurs); });
    this.charger();
  }

  protected charger(): void {
    this.erreur.set('');
    this.demandes.next();
  }
}
