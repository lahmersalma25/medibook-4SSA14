import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../core/auth';
import { heure } from '../core/dates';
import { messageErreur } from '../core/erreurs';
import { MedecinsNomsService } from '../dossiers/medecins-noms.service';
import { ChargementComponent } from '../shared/chargement.component';
import { ConfirmationService } from '../shared/confirmation.service';
import { ModaleComponent } from '../shared/modale.component';
import { NotificationService } from '../shared/notification.service';
import { RendezVousApiService } from './rendezvous-api.service';
import { ActionRdv, RendezVous, STATUTS, StatutRdv, actionsPossibles, debut, estActif } from './rendezvous.models';

/** Rendez-vous du patient ou du médecin connecté ; tous les rendez-vous pour l'administrateur. */
@Component({
  selector: 'app-liste-rendezvous',
  imports: [DatePipe, FormsModule, RouterLink, ChargementComponent, ModaleComponent],
  template: `
    <div class="bandeau d-flex flex-wrap align-items-center justify-content-between gap-3 mb-4">
      <div>
        <h1 class="h3 mb-1"><i class="bi bi-calendar-check me-2"></i>{{ titre }}</h1>
        <div class="sous-titre">{{ sousTitre }}</div>
      </div>
      <div class="d-flex gap-2">
        <button type="button" class="btn btn-outline-light" (click)="charger()" aria-label="Actualiser" title="Actualiser"><i class="bi bi-arrow-clockwise"></i></button>
        @if (role === 'PATIENT') {
          <a class="btn btn-light" routerLink="/rendezvous/nouveau"><i class="bi bi-plus-lg me-1"></i>Prendre rendez-vous</a>
        }
      </div>
    </div>

    <div class="card border-0 shadow-sm">
      <div class="card-header bg-transparent border-0 pt-3 d-flex flex-wrap gap-2 align-items-center">
        <ul class="nav nav-pills">
          @for (o of onglets(); track o.cle) {
            <li class="nav-item">
              <button type="button" class="nav-link" [class.active]="onglet() === o.cle" [attr.aria-pressed]="onglet() === o.cle"
                      (click)="onglet.set(o.cle)">{{ o.libelle }} ({{ o.nombre }})</button>
            </li>
          }
        </ul>
        <select class="form-select ms-md-auto" style="width: auto" aria-label="Filtrer par statut" [ngModel]="statut()" (ngModelChange)="statut.set($event)">
          <option value="">Tous les statuts</option>
          @for (s of listeStatuts; track s) { <option [value]="s">{{ statuts[s].libelle }}</option> }
        </select>
      </div>
      <div class="card-body pt-2">
        @if (erreur(); as e) {
          <div class="alert alert-danger d-flex flex-wrap justify-content-between align-items-center gap-2 mb-0" role="alert">
            {{ e }} <button type="button" class="btn btn-sm btn-outline-danger" (click)="charger()">Réessayer</button>
          </div>
        } @else if (rdv()) {
          <div class="table-responsive">
            <table class="table table-hover align-middle mb-0">
              <thead><tr><th>Date</th>@if (role !== 'PATIENT') { <th>Patient</th> }@if (role !== 'MEDECIN') { <th>Médecin</th> }<th>Motif</th><th>Statut</th><th class="text-end">Actions</th></tr></thead>
              <tbody>
                @for (r of visibles(); track r.id) {
                  <tr [class.opacity-75]="occupe() === r.id">
                    <td class="text-nowrap"><div class="fw-semibold">{{ r.date | date: 'dd/MM/yyyy' }}</div><div class="small text-secondary">{{ heure(r.heureDebut) }} – {{ heure(r.heureFin) }}</div></td>
                    @if (role !== 'PATIENT') { <td class="text-nowrap">Patient {{ r.patientId }}</td> }
                    @if (role !== 'MEDECIN') { <td>{{ noms.nom(r.medecinId) }}</td> }
                    <td class="texte-long">{{ r.motif }}</td>
                    <td><span class="badge" [class]="statuts[r.statut].classe">{{ statuts[r.statut].libelle }}</span></td>
                    <td class="text-end text-nowrap">
                      @for (a of actions(r); track a.statut) {
                        <button type="button" class="btn btn-sm ms-1 {{ a.classe }}" [disabled]="occupe() !== null" (click)="changer(r, a)"><i class="bi {{ a.icone }} me-1"></i>{{ a.libelle }}</button>
                      }
                      @if (role === 'ADMIN') {
                        @if (actif(r)) {
                          <button type="button" class="btn btn-sm btn-outline-secondary ms-1" title="Modifier le motif" [attr.aria-label]="'Modifier le motif du rendez-vous ' + r.id" [disabled]="occupe() !== null" (click)="editer(r)"><i class="bi bi-pencil"></i></button>
                        } @else {
                          <button type="button" class="btn btn-sm btn-outline-danger ms-1" title="Supprimer" [attr.aria-label]="'Supprimer le rendez-vous ' + r.id" [disabled]="occupe() !== null" (click)="supprimer(r)"><i class="bi bi-trash"></i></button>
                        }
                      }
                    </td>
                  </tr>
                } @empty {
                  <tr><td colspan="6" class="text-center text-secondary py-5"><i class="bi bi-calendar-x fs-2 d-block mb-2"></i>Aucun rendez-vous ici.</td></tr>
                }
              </tbody>
            </table>
          </div>
        } @else { <app-chargement texte="Chargement des rendez-vous…" /> }
      </div>
    </div>

    <app-modale [ouverte]="edition() !== null" titre="Modifier le motif" (fermer)="edition.set(null)">
      <form (ngSubmit)="enregistrerMotif()">
        <label class="form-label" for="r-motif">Motif <span class="text-danger">*</span></label>
        <textarea id="r-motif" name="motif" class="form-control" rows="3" maxlength="500" [ngModel]="motif()" (ngModelChange)="motif.set($event)"></textarea>
        <div class="d-flex justify-content-end gap-2 mt-3">
          <button type="button" class="btn btn-outline-secondary" (click)="edition.set(null)">Fermer</button>
          <button type="submit" class="btn btn-primary" [disabled]="!motif().trim() || occupe() !== null">Enregistrer</button>
        </div>
      </form>
    </app-modale>
  `,
})
export class ListeRendezVousComponent {
  private readonly api = inject(RendezVousApiService);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notif = inject(NotificationService);
  protected readonly noms = inject(MedecinsNomsService);
  protected readonly role = inject(AuthService).role();

  protected readonly titre = this.role === 'ADMIN' ? 'Rendez-vous' : 'Mes rendez-vous';
  protected readonly sousTitre = this.role === 'PATIENT' ? 'Suivez vos demandes et annulez si besoin'
    : this.role === 'MEDECIN' ? 'Confirmez, refusez ou terminez les demandes de vos patients' : 'Tous les rendez-vous de la plateforme';
  protected readonly statuts = STATUTS;
  protected readonly listeStatuts = Object.keys(STATUTS) as StatutRdv[];
  protected readonly heure = heure;
  protected readonly actif = estActif;

  protected readonly rdv = signal<RendezVous[] | null>(null);
  protected readonly erreur = signal('');
  protected readonly occupe = signal<number | null>(null);
  protected readonly onglet = signal<'actifs' | 'historique'>('actifs');
  protected readonly statut = signal<StatutRdv | ''>('');
  protected readonly edition = signal<RendezVous | null>(null);
  protected readonly motif = signal('');

  /** Les prochains d'abord pour les actifs, les plus récents d'abord pour l'historique. */
  private readonly parOnglet = computed(() => {
    const tries = [...(this.rdv() ?? [])].sort((a, b) => debut(a).getTime() - debut(b).getTime());
    return { actifs: tries.filter(estActif), historique: tries.filter((r) => !estActif(r)).reverse() };
  });
  protected readonly onglets = computed(() => [
    { cle: 'actifs' as const, libelle: 'En cours', nombre: this.parOnglet().actifs.length },
    { cle: 'historique' as const, libelle: 'Historique', nombre: this.parOnglet().historique.length },
  ]);
  protected readonly visibles = computed(() =>
    this.parOnglet()[this.onglet()].filter((r) => !this.statut() || r.statut === this.statut()));

  constructor() {
    if (this.role !== 'MEDECIN') this.noms.charger();
    this.charger();
  }

  charger(): void {
    this.erreur.set('');
    this.api.lister().subscribe({ next: (l) => this.rdv.set(l), error: (e) => this.erreur.set(messageErreur(e)) });
  }

  protected actions(r: RendezVous): ActionRdv[] {
    return actionsPossibles(r, this.role);
  }

  protected async changer(r: RendezVous, a: ActionRdv): Promise<void> {
    const libere = a.statut === 'ANNULE' || a.statut === 'REFUSE';
    const ok = !libere || await this.confirmation.demander({
      titre: `${a.libelle} ce rendez-vous ?`, libelleOk: a.libelle, variante: 'danger',
      message: 'Le créneau redeviendra libre pour les autres patients.',
    });
    if (!ok) return;
    this.occupe.set(r.id);
    this.api.changerStatut(r.id, a.statut).subscribe({
      next: (n) => this.remplacer(n, `Rendez-vous ${STATUTS[n.statut].libelle.toLowerCase()}.`),
      error: (e) => this.echec(e),
    });
  }

  protected editer(r: RendezVous): void {
    this.motif.set(r.motif);
    this.edition.set(r);
  }

  protected enregistrerMotif(): void {
    const r = this.edition();
    if (!r || !this.motif().trim()) return;
    this.occupe.set(r.id);
    this.api.modifierMotif(r, this.motif().trim()).subscribe({
      next: (n) => { this.edition.set(null); this.remplacer(n, 'Motif modifié.'); },
      error: (e) => { this.edition.set(null); this.echec(e); },
    });
  }

  protected async supprimer(r: RendezVous): Promise<void> {
    const ok = await this.confirmation.demander({
      titre: 'Supprimer ce rendez-vous ?', libelleOk: 'Supprimer', variante: 'danger',
      message: `Le rendez-vous n° ${r.id} sera retiré de l'historique.`,
    });
    if (!ok) return;
    this.occupe.set(r.id);
    this.api.supprimer(r.id).subscribe({
      next: () => {
        this.occupe.set(null);
        this.rdv.update((l) => l!.filter((x) => x.id !== r.id));
        this.notif.succes('Rendez-vous supprimé.');
      },
      error: (e) => this.echec(e),
    });
  }

  private remplacer(n: RendezVous, message: string): void {
    this.occupe.set(null);
    this.rdv.update((l) => l!.map((x) => (x.id === n.id ? n : x)));
    this.notif.succes(message);
  }

  /** Souvent, quelqu'un d'autre a déjà changé le rendez-vous : on relit la liste. */
  private echec(e: unknown): void {
    this.occupe.set(null);
    this.notif.erreur(messageErreur(e));
    this.charger();
  }
}
