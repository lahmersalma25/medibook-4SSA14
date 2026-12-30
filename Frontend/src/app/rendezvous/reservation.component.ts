import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Subject, catchError, of, switchMap } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ApiService } from '../core/api';
import { heure, isoLocal, plusJours } from '../core/dates';
import { messageErreur } from '../core/erreurs';
import { Creneau } from '../core/modeles';
import { MedecinsNomsService } from '../dossiers/medecins-noms.service';
import { ChargementComponent } from '../shared/chargement.component';
import { NotificationService } from '../shared/notification.service';
import { RendezVousApiService } from './rendezvous-api.service';
import { debut } from './rendezvous.models';

/** Le patient choisit un médecin, un créneau libre et un motif. */
@Component({
  selector: 'app-reservation',
  imports: [DatePipe, FormsModule, RouterLink, ChargementComponent],
  template: `
    <div class="bandeau mb-4">
      <a class="link-light small" routerLink="/rendezvous"><i class="bi bi-arrow-left me-1"></i>Mes rendez-vous</a>
      <h1 class="h3 mt-2 mb-1"><i class="bi bi-calendar-plus me-2"></i>Prendre rendez-vous</h1>
      <div class="sous-titre">Le médecin confirme ensuite votre demande</div>
    </div>

    <div class="card border-0 shadow-sm mb-4"><div class="card-body">
      <label class="form-label fw-semibold" for="r-medecin">1. Médecin</label>
      <select id="r-medecin" class="form-select" [ngModel]="medecinId()" (ngModelChange)="choisirMedecin($event)">
        <option [ngValue]="null">Choisir un médecin</option>
        @for (m of medecins(); track m.id) { <option [ngValue]="m.id">Dr {{ m.prenom }} {{ m.nom }} – {{ m.specialite.libelle }}, {{ m.ville }}</option> }
      </select>
    </div></div>

    @if (medecinId() !== null) {
      <div class="card border-0 shadow-sm mb-4"><div class="card-body">
        <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
          <h2 class="h6 mb-0">2. Créneau du {{ du() | date: 'dd/MM' }} au {{ au() | date: 'dd/MM/yyyy' }}</h2>
          <div class="btn-group btn-group-sm">
            <button type="button" class="btn btn-outline-primary" [disabled]="du() <= aujourdhui" (click)="decaler(-7)"><i class="bi bi-chevron-left"></i> Avant</button>
            <button type="button" class="btn btn-outline-primary" (click)="decaler(7)">Après <i class="bi bi-chevron-right"></i></button>
          </div>
        </div>
        @if (erreur(); as e) {
          <div class="alert alert-danger mb-0" role="alert">{{ e }} <button type="button" class="btn btn-sm btn-outline-danger ms-2" (click)="charger()">Réessayer</button></div>
        } @else if (creneaux()) {
          @for (j of parJour(); track j.date) {
            <div class="mb-3">
              <div class="fw-semibold mb-2">{{ j.date | date: 'dd/MM/yyyy' }}</div>
              <div class="d-flex flex-wrap gap-2">
                @for (c of j.creneaux; track c.id) {
                  <button type="button" class="btn btn-sm" [class]="choisi()?.id === c.id ? 'btn-primary' : 'btn-outline-primary'"
                          [attr.aria-pressed]="choisi()?.id === c.id" (click)="choisi.set(c)">{{ heure(c.heureDebut) }}</button>
                }
              </div>
            </div>
          } @empty { <p class="text-secondary mb-0">Aucun créneau libre cette semaine. Regardez la semaine suivante.</p> }
        } @else { <app-chargement texte="Chargement des créneaux…" /> }
      </div></div>
    }

    @if (choisi(); as c) {
      <form class="card border-0 shadow-sm" (ngSubmit)="reserver()"><div class="card-body">
        <label class="form-label fw-semibold" for="r-motif">3. Motif</label>
        <textarea id="r-motif" name="motif" class="form-control" rows="3" maxlength="500" placeholder="Exemple : contrôle annuel" [ngModel]="motif()" (ngModelChange)="motif.set($event)"></textarea>
        <div class="d-flex flex-wrap align-items-center justify-content-between gap-3 mt-3">
          <span>{{ c.date | date: 'dd/MM/yyyy' }} de {{ heure(c.heureDebut) }} à {{ heure(c.heureFin) }}</span>
          <button type="submit" class="btn btn-primary" [disabled]="enCours() || !motif().trim()">{{ enCours() ? 'Réservation…' : 'Réserver ce créneau' }}</button>
        </div>
      </div></form>
    }
  `,
})
export class ReservationComponent {
  /** Paramètre d'adresse facultatif : /rendezvous/nouveau?medecin=1 */
  readonly medecin = input<string>();

  private readonly medecinsApi = inject(ApiService);
  private readonly api = inject(RendezVousApiService);
  private readonly noms = inject(MedecinsNomsService);
  private readonly notif = inject(NotificationService);
  private readonly router = inject(Router);

  protected readonly heure = heure;
  protected readonly aujourdhui = isoLocal(new Date());
  protected readonly medecins = computed(() => this.noms.medecins().filter((m) => m.actif));
  protected readonly medecinId = signal<number | null>(null);
  protected readonly du = signal(this.aujourdhui);
  protected readonly au = computed(() => plusJours(this.du(), 6));
  protected readonly creneaux = signal<Creneau[] | null>(null);
  protected readonly choisi = signal<Creneau | null>(null);
  protected readonly motif = signal('');
  protected readonly erreur = signal('');
  protected readonly enCours = signal(false);
  private readonly demandes = new Subject<void>();

  protected readonly parJour = computed(() => {
    const jours = new Map<string, Creneau[]>();
    for (const c of this.creneaux() ?? []) {
      if (c.statut === 'LIBRE' && debut(c) > new Date()) jours.set(c.date, [...(jours.get(c.date) ?? []), c]);
    }
    return [...jours].sort(([a], [b]) => a.localeCompare(b)).map(([date, l]) =>
      ({ date, creneaux: l.sort((a, b) => a.heureDebut.localeCompare(b.heureDebut)) }));
  });

  constructor() {
    this.noms.charger();
    // switchMap : si le patient change vite de médecin, seule la dernière réponse compte
    this.demandes.pipe(
      switchMap(() => this.medecinsApi.creneaux(this.medecinId()!, this.du(), this.au()).pipe(
        catchError((e) => { this.erreur.set(messageErreur(e)); return of(null); }))),
      takeUntilDestroyed(),
    ).subscribe((l) => this.creneaux.set(l));
    effect(() => {
      const id = Number(this.medecin());
      if (id) untracked(() => this.choisirMedecin(id));
    });
  }

  protected choisirMedecin(id: number | null): void {
    this.medecinId.set(id);
    this.du.set(this.aujourdhui);
    this.charger();
  }

  protected decaler(jours: number): void {
    const cible = plusJours(this.du(), jours);
    this.du.set(cible < this.aujourdhui ? this.aujourdhui : cible);
    this.charger();
  }

  protected charger(): void {
    this.choisi.set(null);
    this.creneaux.set(null);
    this.erreur.set('');
    if (this.medecinId() !== null) this.demandes.next();
  }

  protected reserver(): void {
    const c = this.choisi();
    if (!c || !this.motif().trim() || this.enCours()) return;
    this.enCours.set(true);
    this.api.reserver(c.id, this.motif().trim()).subscribe({
      next: () => {
        this.notif.succes('Demande envoyée. Le médecin doit la confirmer.');
        this.router.navigateByUrl('/rendezvous');
      },
      error: (e) => {
        this.enCours.set(false);
        this.notif.erreur(messageErreur(e));
        if (e.status === 409) this.charger(); // créneau pris entre-temps : on relit les créneaux libres
      },
    });
  }
}
