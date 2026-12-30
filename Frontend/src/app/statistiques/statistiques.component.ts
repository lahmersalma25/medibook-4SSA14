import { DatePipe, PercentPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { EMPTY, Subject, catchError, switchMap } from 'rxjs';
import { AuthService } from '../core/auth';
import { isoLocal, plusJours } from '../core/dates';
import { messageErreur } from '../core/erreurs';
import { MedecinsNomsService } from '../dossiers/medecins-noms.service';
import { ChargementComponent } from '../shared/chargement.component';
import { NotificationService } from '../shared/notification.service';
import { StatistiquesApiService, TableauDeBord } from './statistiques-api.service';

const PERIODES = {
  autour: { libelle: '30 jours avant et après', avant: 30, apres: 30 },
  passe: { libelle: '30 derniers jours', avant: 30, apres: 0 },
  avenir: { libelle: '7 prochains jours', avant: 0, apres: 7 },
} as const;
type Periode = keyof typeof PERIODES;

const JOURS = ['Lundi', 'Mardi', 'Mercredi', 'Jeudi', 'Vendredi', 'Samedi', 'Dimanche'];
const PRIORITES = {
  HAUTE: { libelle: 'À traiter', icone: 'bi-exclamation-triangle-fill', classe: 'text-danger' },
  MOYENNE: { libelle: 'À prévoir', icone: 'bi-clock-history', classe: 'text-warning-emphasis' },
  INFORMATION: { libelle: 'À savoir', icone: 'bi-info-circle', classe: 'text-secondary' },
};

/** Tableau de bord du microservice Analytique : tous les médecins pour l'administrateur, ses chiffres pour un médecin. */
@Component({
  selector: 'app-statistiques',
  imports: [DatePipe, PercentPipe, FormsModule, ChargementComponent],
  templateUrl: './statistiques.html',
  styleUrl: './statistiques.css',
})
export class StatistiquesComponent {
  private readonly api = inject(StatistiquesApiService);
  private readonly notifications = inject(NotificationService);
  protected readonly auth = inject(AuthService);
  protected readonly noms = inject(MedecinsNomsService);

  protected readonly periodes = Object.entries(PERIODES).map(([cle, p]) => ({ cle, libelle: p.libelle }));
  protected readonly priorites = PRIORITES;
  protected readonly aujourdhui = isoLocal(new Date());

  protected readonly periode = signal<Periode>('autour');
  protected readonly medecinId = signal('');
  protected readonly tableau = signal<TableauDeBord | null>(null);
  protected readonly erreur = signal('');
  protected readonly enTableau = signal(false);
  protected readonly occupe = signal(false);
  protected readonly survol = signal<number | null>(null);
  private readonly demandes = new Subject<void>();

  protected readonly jours = computed(() => this.tableau()?.parJour ?? []);
  /** Graduation entière la plus proche au-dessus du plus grand jour. */
  protected readonly maximum = computed(() => {
    const max = Math.max(1, ...this.jours().map((j) => j.maintenus + j.perdus));
    return [2, 4, 6, 8, 10, 20, 40, 60, 80, 100, 200, 500, 1000].find((n) => n >= max) ?? max;
  });
  protected readonly graduations = computed(() => [this.maximum(), this.maximum() / 2, 0]);
  protected readonly reperes = computed(() => {
    const n = this.jours().length;
    return n < 2 ? [] : [0, 0.25, 0.5, 0.75, 1].map((p) => Math.round(p * (n - 1))).map((i) => ({ i, jour: this.jours()[i].jour }));
  });
  protected readonly bulle = computed(() => {
    const i = this.survol();
    return i === null || !this.jours()[i] ? null : { ...this.jours()[i], gauche: ((i + 0.5) / this.jours().length) * 100 };
  });
  protected readonly plusActif = computed(() => Math.max(1, ...(this.tableau()?.parMedecin ?? []).map((m) => m.rendezVous)));

  /** Grille jour × heure, limitée aux jours et aux heures utilisés. */
  protected readonly affluence = computed(() => {
    const cellules = this.tableau()?.affluence ?? [];
    if (!cellules.length) return null;
    const heuresUtiles = cellules.map((c) => c.heure);
    const debut = Math.min(...heuresUtiles);
    const heures = Array.from({ length: Math.max(...heuresUtiles) - debut + 1 }, (_, i) => debut + i);
    const max = Math.max(...cellules.map((c) => c.demandes));
    const semaine = Math.max(5, ...cellules.map((c) => c.jourSemaine));
    return {
      heures,
      lignes: JOURS.slice(0, semaine).map((nom, i) => ({
        nom,
        cases: heures.map((h) => {
          const n = cellules.find((c) => c.jourSemaine === i + 1 && c.heure === h)?.demandes ?? 0;
          return { heure: h, n, niveau: n === 0 ? 0 : Math.ceil((n / max) * 5) };
        }),
      })),
    };
  });

  constructor() {
    if (this.auth.admin()) this.noms.charger();
    this.demandes.pipe(
      switchMap(() => {
        const p = PERIODES[this.periode()];
        return this.api.tableauDeBord({
          du: plusJours(this.aujourdhui, -p.avant), au: plusJours(this.aujourdhui, p.apres),
          medecinId: this.medecinId() || null, admin: this.auth.admin(),
        }).pipe(catchError((e) => { this.erreur.set(this.message(e)); return EMPTY; }));
      }),
      takeUntilDestroyed(),
    ).subscribe((t) => this.tableau.set(t));
    this.charger();
  }

  charger(): void {
    this.erreur.set('');
    this.survol.set(null);
    this.demandes.next();
  }
  protected choisirPeriode(p: Periode): void {
    this.periode.set(p);
    this.charger();
  }
  protected choisirMedecin(id: string): void {
    this.medecinId.set(id);
    this.charger();
  }

  protected reprendre(): void {
    this.occupe.set(true);
    this.api.reprendreHistorique().subscribe({
      next: (n) => { this.occupe.set(false); this.notifications.succes(`${n} rendez-vous relus.`); this.charger(); },
      error: (e) => { this.occupe.set(false); this.notifications.erreur(this.message(e)); },
    });
  }

  private message(e: unknown): string {
    return e instanceof Error && !(e instanceof HttpErrorResponse) ? e.message : messageErreur(e);
  }
}
