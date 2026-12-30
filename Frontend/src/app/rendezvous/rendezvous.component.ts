import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { EMPTY, Subject, catchError, switchMap } from 'rxjs';
import { AuthService } from '../core/auth';
import { heure, isoLocal, plusJours } from '../core/dates';
import { messageErreur } from '../core/erreurs';
import { Page } from '../core/modeles';
import { MedecinsNomsService } from '../dossiers/medecins-noms.service';
import { ChargementComponent } from '../shared/chargement.component';
import { ConfirmationService } from '../shared/confirmation.service';
import { NotificationService } from '../shared/notification.service';
import { LIBELLES_STATUTS, RendezVous, RendezVousApiService, StatutRendezVous } from './rendezvous-api.service';

interface Action {
  statut: StatutRendezVous;
  libelle: string;
  style: string;
  fait: string;
  /** Question posée avant une action qui ne se défait pas. */
  question?: string;
}

const CONFIRMER: Action = { statut: 'CONFIRME', libelle: 'Confirmer', style: 'btn-primary', fait: 'Rendez-vous confirmé.' };
const REFUSER: Action = { statut: 'REFUSE', libelle: 'Refuser', style: 'btn-outline-danger', fait: 'Demande refusée. Le créneau est de nouveau libre.', question: 'Le créneau redeviendra libre pour un autre patient.' };
const ANNULER: Action = { statut: 'ANNULE', libelle: 'Annuler', style: 'btn-outline-danger', fait: 'Rendez-vous annulé. Le créneau est de nouveau libre.', question: 'Le créneau redeviendra libre pour un autre patient.' };
const TERMINER: Action = { statut: 'TERMINE', libelle: 'Terminer', style: 'btn-primary', fait: 'Rendez-vous terminé. Il est à documenter dans le dossier du patient.' };

const COULEURS: Record<StatutRendezVous, string> = {
  EN_ATTENTE: 'text-bg-warning', CONFIRME: 'text-bg-primary', TERMINE: 'text-bg-success', ANNULE: 'text-bg-secondary', REFUSE: 'text-bg-danger',
};

/** Même page pour les trois rôles : les rendez-vous du patient, l'agenda du médecin ou tous pour l'administrateur. */
@Component({
  selector: 'app-rendezvous',
  imports: [DatePipe, FormsModule, RouterLink, ChargementComponent],
  template: `
    <div class="bandeau d-flex flex-wrap align-items-center justify-content-between gap-3 mb-4">
      <div>
        <h1 class="h3 mb-1"><i class="bi bi-calendar-check me-2"></i>{{ titre() }}</h1>
        <div class="sous-titre">{{ patient() ? 'Suivez vos demandes et annulez un rendez-vous à venir' : 'Répondez aux demandes et clôturez les consultations' }}</div>
      </div>
      @if (patient()) { <a class="btn btn-light" routerLink="/medecins"><i class="bi bi-plus-lg me-1"></i>Prendre rendez-vous</a> }
    </div>

    <div class="card border-0 shadow-sm">
      <div class="card-header bg-transparent border-0 pt-3 d-flex flex-wrap gap-2">
        <div class="btn-group" role="group" aria-label="Période">
          <button type="button" class="btn btn-outline-primary" [class.active]="!passes()" [attr.aria-pressed]="!passes()" (click)="choisirPeriode(false)">Aujourd'hui et à venir</button>
          <button type="button" class="btn btn-outline-primary" [class.active]="passes()" [attr.aria-pressed]="passes()" (click)="choisirPeriode(true)">Passés</button>
        </div>
        <select class="form-select w-auto" aria-label="Filtrer par statut" [ngModel]="statut()" (ngModelChange)="choisirStatut($event)">
          <option value="">Tous les statuts</option>
          @for (s of statuts; track s) { <option [value]="s">{{ libelles[s] }}</option> }
        </select>
      </div>
      <div class="card-body pt-2">
        @if (erreur(); as e) {
          <div class="alert alert-danger d-flex flex-wrap justify-content-between align-items-center gap-2 mb-0" role="alert">
            {{ e }} <button type="button" class="btn btn-sm btn-outline-danger" (click)="charger()">Réessayer</button>
          </div>
        } @else if (page(); as p) {
          <div class="table-responsive">
            <table class="table table-hover align-middle mb-0">
              <thead><tr><th>Date</th><th>{{ medecin() ? 'Patient' : 'Praticien' }}</th><th>Motif</th><th>Statut</th><th class="text-end">Actions</th></tr></thead>
              <tbody>
                @for (r of p.content; track r.id) {
                  <tr [class.opacity-75]="occupe() === r.id">
                    <td class="text-nowrap">
                      <div class="fw-semibold">{{ r.date | date: 'EEE d MMM y' }}</div>
                      <div class="small text-secondary">{{ heure(r.heureDebut) }} à {{ heure(r.heureFin) }}</div>
                    </td>
                    <td>
                      @if (!medecin()) { <div>{{ noms.nom(r.medecinId) }}</div> }
                      @if (!patient()) { <div [class]="medecin() ? '' : 'small text-secondary'">{{ r.patientNom || 'Patient n° ' + r.patientId }}</div> }
                    </td>
                    <td class="texte-long">{{ r.motif }}</td>
                    <td><span class="badge" [class]="couleurs[r.statut]">{{ libelles[r.statut] }}</span></td>
                    <td class="text-end text-nowrap">
                      @for (a of actions(r); track a.statut) {
                        <button type="button" class="btn btn-sm ms-1" [class]="a.style" [disabled]="occupe() === r.id"
                                [attr.aria-label]="a.libelle + ' le rendez-vous du ' + r.date + ' à ' + heure(r.heureDebut)" (click)="executer(r, a)">{{ a.libelle }}</button>
                      }
                    </td>
                  </tr>
                } @empty {
                  <tr><td colspan="5" class="text-center text-secondary py-5">
                    <i class="bi bi-calendar-x fs-2 d-block mb-2"></i>Aucun rendez-vous {{ passes() ? 'passé' : 'à venir' }}{{ statut() ? ' avec ce statut' : '' }}.
                    @if (patient() && !passes() && !statut()) { <div class="mt-2"><a routerLink="/medecins">Choisir un praticien et un créneau</a></div> }
                  </td></tr>
                }
              </tbody>
            </table>
          </div>
          <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
            <span class="small text-secondary" role="status">{{ p.page.totalElements }} rendez-vous
              @if (p.page.totalPages > 1) { , page {{ p.page.number + 1 }} sur {{ p.page.totalPages }} }</span>
            @if (p.page.totalPages > 1) {
              <div class="btn-group btn-group-sm">
                <button type="button" class="btn btn-outline-primary" [disabled]="p.page.number === 0" (click)="changerPage(-1)"><i class="bi bi-chevron-left"></i> Précédent</button>
                <button type="button" class="btn btn-outline-primary" [disabled]="p.page.number + 1 >= p.page.totalPages" (click)="changerPage(1)">Suivant <i class="bi bi-chevron-right"></i></button>
              </div>
            }
          </div>
        } @else { <app-chargement texte="Chargement des rendez-vous…" /> }
      </div>
    </div>
  `,
})
export class RendezVousComponent {
  private readonly api = inject(RendezVousApiService);
  private readonly auth = inject(AuthService);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);
  protected readonly noms = inject(MedecinsNomsService);

  protected readonly heure = heure;
  protected readonly libelles = LIBELLES_STATUTS;
  protected readonly couleurs = COULEURS;
  protected readonly statuts = Object.keys(LIBELLES_STATUTS) as StatutRendezVous[];

  protected readonly patient = computed(() => this.auth.role() === 'PATIENT');
  protected readonly medecin = computed(() => this.auth.role() === 'MEDECIN');
  protected readonly titre = computed(() => (this.patient() ? 'Mes rendez-vous' : this.medecin() ? 'Mon agenda' : 'Rendez-vous'));

  protected readonly passes = signal(false);
  protected readonly statut = signal<StatutRendezVous | ''>('');
  protected readonly page = signal<Page<RendezVous> | null>(null);
  protected readonly erreur = signal('');
  protected readonly occupe = signal<number | null>(null);
  private numero = 0;
  private readonly demandes = new Subject<void>();

  constructor() {
    if (!this.medecin()) this.noms.charger();
    // switchMap : seule la réponse au dernier filtre choisi est affichée
    this.demandes.pipe(
      switchMap(() => {
        const aujourdhui = isoLocal(new Date());
        const periode = this.passes() ? { au: plusJours(aujourdhui, -1) } : { du: aujourdhui };
        return this.api.lister({ ...periode, statut: this.statut(), page: this.numero }).pipe(
          catchError((e) => { this.erreur.set(messageErreur(e)); return EMPTY; }),
        );
      }),
      takeUntilDestroyed(),
    ).subscribe((p) => this.page.set(p));
    this.charger();
  }

  charger(): void {
    this.erreur.set('');
    this.demandes.next();
  }
  protected choisirPeriode(passes: boolean): void {
    this.passes.set(passes);
    this.recommencer();
  }
  protected choisirStatut(statut: StatutRendezVous | ''): void {
    this.statut.set(statut);
    this.recommencer();
  }
  protected changerPage(n: number): void {
    this.numero += n;
    this.charger();
  }
  private recommencer(): void {
    this.numero = 0;
    this.page.set(null);
    this.charger();
  }

  /** Mêmes règles que le microservice, qui reste seul juge. */
  actions(r: RendezVous, maintenant = new Date()): Action[] {
    if (r.statut !== 'EN_ATTENTE' && r.statut !== 'CONFIRME') return [];
    const commence = new Date(`${r.date}T${r.heureDebut}`) <= maintenant;
    if (this.patient()) return commence ? [] : [ANNULER];
    if (r.statut === 'EN_ATTENTE') return commence ? [REFUSER] : [CONFIRMER, REFUSER];
    return commence ? [TERMINER, ANNULER] : [ANNULER];
  }

  async executer(r: RendezVous, a: Action): Promise<void> {
    if (a.question && !(await this.confirmation.demander({
      titre: `${a.libelle} ce rendez-vous ?`, message: a.question, libelleOk: `${a.libelle} le rendez-vous`, variante: 'danger',
    }))) return;
    this.occupe.set(r.id);
    this.api.changerStatut(r.id, a.statut).subscribe({
      next: () => { this.occupe.set(null); this.notifications.succes(a.fait); this.charger(); },
      error: (e) => { this.occupe.set(null); this.notifications.erreur(messageErreur(e)); this.charger(); },
    });
  }
}
