import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { AuthService } from '../core/auth';
import { messageErreur } from '../core/erreurs';
import { ChargementComponent } from '../shared/chargement.component';
import { ConfirmationService } from '../shared/confirmation.service';
import { ModaleComponent } from '../shared/modale.component';
import { NotificationService } from '../shared/notification.service';
import { ConsultationsListeComponent } from './consultations-liste.component';
import { DossiersApiService } from './dossiers-api.service';
import { MedecinsNomsService } from './medecins-noms.service';
import { Consultation, ConsultationRequete, Dossier, GROUPES_SANGUINS, SuiviRendezVous } from './dossier.models';

type Onglet = 'infos' | 'consultations' | 'rdv';

/** Vue MEDECIN : détail d'un dossier, consultations et rendez-vous terminés reçus par RabbitMQ. */
@Component({
  selector: 'app-dossier-detail',
  imports: [ReactiveFormsModule, RouterLink, DatePipe, ConsultationsListeComponent, ModaleComponent, ChargementComponent],
  template: `
    <nav aria-label="fil d'Ariane">
      <ol class="breadcrumb">
        <li class="breadcrumb-item"><a routerLink="/medecin/dossiers"><i class="bi bi-folder2-open me-1"></i>Dossiers</a></li>
        <li class="breadcrumb-item active">Dossier n° {{ id() }}</li>
      </ol>
    </nav>

    @if (chargement() && !dossier()) {
      <app-chargement texte="Chargement du dossier…" />
    } @else if (erreurChargement()) {
      <div class="alert alert-danger"><i class="bi bi-exclamation-octagon me-2"></i>{{ erreurChargement() }}</div>
      <a routerLink="/medecin/dossiers" class="btn btn-outline-primary"><i class="bi bi-arrow-left me-1"></i>Retour à la liste</a>
    } @else if (dossier(); as d) {
      <div class="card border-0 shadow-sm mb-4">
        <div class="card-body d-flex flex-wrap align-items-center gap-3">
          <div class="rounded-circle bg-primary-subtle text-primary d-flex align-items-center justify-content-center" style="width:3.5rem;height:3.5rem">
            <i class="bi bi-person-vcard fs-3"></i>
          </div>
          <div class="flex-grow-1">
            <h2 class="h4 mb-1">Patient {{ d.patientId }}
              @if (d.groupeSanguin) { <span class="badge text-bg-danger ms-2 align-middle"><i class="bi bi-droplet-fill me-1"></i>{{ d.groupeSanguin }}</span> }
            </h2>
            <div class="small text-secondary">
              Dossier n° {{ d.id }} · créé le {{ d.dateCreation | date: 'dd/MM/yyyy' }} · mis à jour le {{ d.dateModification | date: 'dd/MM/yyyy à HH:mm' }}
            </div>
          </div>
          <div class="d-flex gap-2">
            <button type="button" class="btn btn-outline-secondary" (click)="charger()" title="Actualiser" aria-label="Actualiser"><i class="bi bi-arrow-clockwise"></i></button>
            <button type="button" class="btn btn-primary" (click)="nouvelleConsultation()"><i class="bi bi-plus-lg me-1"></i>Consultation</button>
          </div>
        </div>
        @if (d.allergies) {
          <div class="alert alert-warning rounded-0 rounded-bottom mb-0 py-2 small">
            <i class="bi bi-exclamation-triangle-fill me-1"></i><strong>Allergies :</strong> {{ d.allergies }}
          </div>
        }
      </div>

      <div class="row g-3 mb-4">
        @for (r of resume(); track r.libelle) {
          <div class="col-md-4">
            <button type="button" class="card carte-active border-0 shadow-sm w-100 h-100 text-start" (click)="onglet.set(r.onglet)">
              <span class="card-body d-flex align-items-center gap-3">
                <i class="bi {{ r.icone }} fs-3 text-{{ r.couleur }}"></i>
                <span><span class="d-block fw-bold fs-5 lh-sm">{{ r.valeur }}</span><span class="small text-secondary">{{ r.libelle }}</span></span>
              </span>
            </button>
          </div>
        }
      </div>

      <ul class="nav nav-tabs mb-3">
        <li class="nav-item">
          <button class="nav-link" [class.active]="onglet() === 'infos'" (click)="onglet.set('infos')">
            <i class="bi bi-clipboard2-heart me-1"></i>Informations
            @if (infos.dirty) { <span class="badge text-bg-warning ms-1">non enregistré</span> }
          </button>
        </li>
        <li class="nav-item">
          <button class="nav-link" [class.active]="onglet() === 'consultations'" (click)="onglet.set('consultations')">
            <i class="bi bi-journal-medical me-1"></i>Consultations <span class="badge rounded-pill text-bg-secondary">{{ consultations().length }}</span>
          </button>
        </li>
        <li class="nav-item">
          <button class="nav-link" [class.active]="onglet() === 'rdv'" (click)="onglet.set('rdv')">
            <i class="bi bi-calendar-check me-1"></i>Rendez-vous
            @if (aDocumenter() > 0) { <span class="badge rounded-pill text-bg-warning">{{ aDocumenter() }} à documenter</span> }
          </button>
        </li>
      </ul>

      @switch (onglet()) {
        @case ('infos') {
          <div class="card border-0 shadow-sm">
            <div class="card-body">
              <form [formGroup]="infos" (ngSubmit)="enregistrerInfos()">
                <div class="row g-3">
                  <div class="col-md-4">
                    <label class="form-label">Groupe sanguin</label>
                    <select class="form-select" formControlName="groupeSanguin">
                      <option [ngValue]="null">Non renseigné</option>
                      @for (g of groupes; track g) { <option [ngValue]="g">{{ g }}</option> }
                    </select>
                  </div>
                  <div class="col-md-8">
                    <label class="form-label">Allergies</label>
                    <textarea class="form-control" rows="2" formControlName="allergies" maxlength="1000"></textarea>
                    <div class="form-text text-end">{{ (infos.value.allergies ?? '').length }}/1000</div>
                  </div>
                  <div class="col-12">
                    <label class="form-label">Antécédents médicaux</label>
                    <textarea class="form-control" rows="4" formControlName="antecedentsMedicaux" maxlength="2000"></textarea>
                    <div class="form-text text-end">{{ (infos.value.antecedentsMedicaux ?? '').length }}/2000</div>
                  </div>
                </div>
                <div class="d-flex justify-content-end gap-2 mt-2">
                  <button type="button" class="btn btn-outline-secondary" [disabled]="!infos.dirty" (click)="annulerInfos()">
                    <i class="bi bi-arrow-counterclockwise me-1"></i>Annuler les modifications
                  </button>
                  <button type="submit" class="btn btn-primary" [disabled]="!infos.dirty || enCours()">
                    @if (enCours()) { <span class="spinner-border spinner-border-sm me-1"></span> }
                    <i class="bi bi-save me-1"></i>Enregistrer
                  </button>
                </div>
              </form>
            </div>
          </div>
        }
        @case ('consultations') {
          <app-consultations-liste [consultations]="consultations()" [modifiable]="true" (modifier)="editer($event)" />
        }
        @case ('rdv') {
          <div class="card border-0 shadow-sm">
            <div class="list-group list-group-flush">
              @for (s of suivis(); track s.id) {
                <div class="list-group-item d-flex flex-wrap align-items-center gap-3 py-3">
                  <i class="bi fs-4" [class]="s.statut === 'DOCUMENTE' ? 'bi-check-circle-fill text-success' : 'bi-hourglass-split text-warning'"></i>
                  <div class="flex-grow-1">
                    <div class="fw-semibold">Rendez-vous n° {{ s.rendezVousId }}</div>
                    <div class="small text-secondary">{{ s.dateRendezVous | date: 'dd/MM/yyyy à HH:mm' }} · {{ noms.nom(s.medecinId) }} · reçu le {{ s.dateReception | date: 'dd/MM/yyyy HH:mm' }}</div>
                  </div>
                  <span class="badge" [class]="s.statut === 'DOCUMENTE' ? 'text-bg-success' : 'text-bg-warning'">
                    {{ s.statut === 'DOCUMENTE' ? 'Documenté' : 'À documenter' }}
                  </span>
                  @if (s.statut === 'A_DOCUMENTER') {
                    <button type="button" class="btn btn-sm btn-primary" (click)="documenter(s)"><i class="bi bi-pencil-square me-1"></i>Documenter</button>
                  }
                </div>
              } @empty {
                <div class="list-group-item text-center text-secondary py-5">
                  <i class="bi bi-calendar-x fs-2 d-block mb-2"></i>Aucun rendez-vous terminé reçu (RabbitMQ).
                </div>
              }
            </div>
          </div>
        }
      }
    }

    <app-modale [ouverte]="modaleOuverte()" [large]="true" icone="bi-journal-medical" (fermer)="fermerModale()"
                [titre]="consultationEnEdition() ? 'Modifier la consultation n° ' + consultationEnEdition() : 'Nouvelle consultation'">
      <form [formGroup]="consultation" (ngSubmit)="enregistrerConsultation()" novalidate>
        <div class="row g-3">
          <div class="col-md-4">
            <label class="form-label" for="c-medecin">Médecin <span class="text-danger">*</span></label>
            @if (noms.medecins().length) {
              <select id="c-medecin" class="form-select" formControlName="medecinId" [class.is-invalid]="invalide('medecinId')">
                <option [ngValue]="null">Choisir…</option>
                @for (m of noms.medecins(); track m.id) { <option [ngValue]="m.id">Dr {{ m.prenom }} {{ m.nom }}</option> }
                @if (medecinHorsListe(); as id) { <option [ngValue]="id">{{ noms.nom(id) }}</option> }
              </select>
              <div class="form-text">Liste fournie par medecins-service.</div>
            } @else {
              <input id="c-medecin" type="number" class="form-control" formControlName="medecinId" min="1" [class.is-invalid]="invalide('medecinId')" />
              <div class="form-text">Liste indisponible : saisissez l'identifiant.</div>
            }
            <div class="invalid-feedback">Médecin obligatoire.</div>
          </div>
          <div class="col-md-4">
            <label class="form-label">Rendez-vous (id)</label>
            <input type="number" class="form-control" formControlName="rendezVousId" min="1" [class.is-invalid]="invalide('rendezVousId')" />
            <div class="form-text">Optionnel, vérifié auprès de rendezvous-service.</div>
          </div>
          <div class="col-md-4">
            <label class="form-label">Date <span class="text-danger">*</span></label>
            <input type="datetime-local" class="form-control" formControlName="dateConsultation" [class.is-invalid]="invalide('dateConsultation')" />
            <div class="invalid-feedback">Date obligatoire.</div>
          </div>
          <div class="col-12">
            <label class="form-label">Motif</label>
            <input class="form-control" formControlName="motif" maxlength="255" placeholder="Ex. contrôle annuel" />
          </div>
          <div class="col-md-6">
            <label class="form-label">Diagnostic</label>
            <textarea class="form-control" rows="3" formControlName="diagnostic" maxlength="2000"></textarea>
          </div>
          <div class="col-md-6">
            <label class="form-label">Traitement</label>
            <textarea class="form-control" rows="3" formControlName="traitement" maxlength="2000"></textarea>
          </div>
          <div class="col-12">
            <label class="form-label">Observations</label>
            <textarea class="form-control" rows="2" formControlName="observations" maxlength="2000"></textarea>
          </div>
        </div>
        <div class="d-flex justify-content-end gap-2 mt-4">
          <button type="button" class="btn btn-outline-secondary" (click)="fermerModale()">Annuler</button>
          <button type="submit" class="btn btn-primary" [disabled]="enCours()">
            @if (enCours()) { <span class="spinner-border spinner-border-sm me-1"></span> }
            <i class="bi bi-check-lg me-1"></i>Enregistrer
          </button>
        </div>
      </form>
    </app-modale>
  `,
})
export class DossierDetailComponent implements OnInit {
  /** Paramètre de route :id (withComponentInputBinding). */
  readonly id = input.required<string>();

  private readonly api = inject(DossiersApiService);
  private readonly fb = inject(FormBuilder);
  private readonly notif = inject(NotificationService);
  private readonly confirmation = inject(ConfirmationService);

  protected readonly noms = inject(MedecinsNomsService);
  private readonly auth = inject(AuthService);

  readonly groupes = GROUPES_SANGUINS;
  readonly dossier = signal<Dossier | null>(null);
  readonly consultations = signal<Consultation[]>([]);
  readonly suivis = signal<SuiviRendezVous[]>([]);
  readonly onglet = signal<Onglet>('infos');
  readonly chargement = signal(false);
  readonly erreurChargement = signal('');
  readonly enCours = signal(false);
  readonly modaleOuverte = signal(false);
  protected readonly medecinHorsListe = signal<number | null>(null);
  readonly consultationEnEdition = signal<number | null>(null);
  readonly aDocumenter = computed(() => this.suivis().filter((s) => s.statut === 'A_DOCUMENTER').length);

  /** Trois repères en haut du dossier ; un clic ouvre l'onglet correspondant. */
  readonly resume = computed<{ libelle: string; valeur: string; icone: string; couleur: string; onglet: Onglet }[]>(() => {
    const dates = this.consultations().map((c) => c.dateConsultation).sort();
    const derniere = dates.length ? new Date(dates[dates.length - 1]).toLocaleDateString('fr-FR') : 'Aucune';
    return [
      { libelle: 'Consultations', valeur: String(this.consultations().length), icone: 'bi-journal-medical', couleur: 'primary', onglet: 'consultations' },
      { libelle: 'Dernière consultation', valeur: derniere, icone: 'bi-calendar3', couleur: 'success', onglet: 'consultations' },
      { libelle: 'Rendez-vous à documenter', valeur: String(this.aDocumenter()), icone: 'bi-hourglass-split', couleur: 'warning', onglet: 'rdv' },
    ];
  });

  readonly infos = this.fb.group({
    groupeSanguin: [null as string | null],
    allergies: [null as string | null, Validators.maxLength(1000)],
    antecedentsMedicaux: [null as string | null, Validators.maxLength(2000)],
  });

  readonly consultation = this.fb.group({
    medecinId: [null as number | null, [Validators.required, Validators.min(1)]],
    rendezVousId: [null as number | null, [Validators.min(1)]],
    dateConsultation: ['', Validators.required],
    motif: [null as string | null],
    diagnostic: [null as string | null],
    traitement: [null as string | null],
    observations: [null as string | null],
  });

  private get dossierId(): number {
    return Number(this.id());
  }

  ngOnInit(): void {
    this.noms.charger();
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    forkJoin({
      dossier: this.api.parId(this.dossierId),
      consultations: this.api.consultationsDuDossier(this.dossierId),
      suivis: this.api.suivisRendezVous(this.dossierId),
    }).subscribe({
      next: ({ dossier, consultations, suivis }) => {
        this.dossier.set(dossier);
        this.consultations.set(consultations);
        this.suivis.set(suivis);
        this.infos.reset({
          groupeSanguin: dossier.groupeSanguin, allergies: dossier.allergies, antecedentsMedicaux: dossier.antecedentsMedicaux,
        });
        this.erreurChargement.set('');
        this.chargement.set(false);
      },
      error: (e) => {
        this.erreurChargement.set(messageErreur(e));
        this.chargement.set(false);
      },
    });
  }

  invalide(champ: string): boolean {
    const c = this.consultation.get(champ);
    return !!c && c.invalid && (c.touched || c.dirty);
  }

  annulerInfos(): void {
    const d = this.dossier();
    if (d) this.infos.reset({ groupeSanguin: d.groupeSanguin, allergies: d.allergies, antecedentsMedicaux: d.antecedentsMedicaux });
  }

  enregistrerInfos(): void {
    this.enCours.set(true);
    this.api.modifier(this.dossierId, this.infos.getRawValue()).subscribe({
      next: () => { this.enCours.set(false); this.notif.succes('Dossier mis à jour.'); this.charger(); },
      error: (e) => { this.enCours.set(false); this.notif.erreur(messageErreur(e)); },
    });
  }

  nouvelleConsultation(): void {
    this.consultationEnEdition.set(null);
    // Le médecin connecté est proposé d'office (compte Keycloak lié à son profil dans medecins-service)
    const moi = this.noms.medecins().find((m) => m.utilisateurId && m.utilisateurId === this.auth.sub());
    this.medecinHorsListe.set(null);
    this.consultation.reset({ medecinId: moi?.id ?? null, dateConsultation: maintenant() });
    this.modaleOuverte.set(true);
  }

  documenter(s: SuiviRendezVous): void {
    this.garderVisible(s.medecinId);
    this.consultationEnEdition.set(null);
    this.consultation.reset({ medecinId: s.medecinId, rendezVousId: s.rendezVousId, dateConsultation: s.dateRendezVous.slice(0, 16) });
    this.modaleOuverte.set(true);
  }

  editer(c: Consultation): void {
    this.garderVisible(c.medecinId);
    this.consultationEnEdition.set(c.id);
    this.consultation.reset({ ...c, dateConsultation: c.dateConsultation.slice(0, 16) });
    this.modaleOuverte.set(true);
  }

  /** Médecin désactivé ou supprimé depuis : il reste dans la liste de choix de cette consultation. */
  private garderVisible(id: number): void {
    this.medecinHorsListe.set(this.noms.medecins().some((m) => m.id === id) ? null : id);
  }

  async fermerModale(): Promise<void> {
    if (this.consultation.dirty) {
      const ok = await this.confirmation.demander({
        titre: 'Abandonner la saisie ?', message: 'Les informations saisies ne seront pas enregistrées.',
        libelleOk: 'Abandonner', variante: 'warning',
      });
      if (!ok) return;
    }
    this.modaleOuverte.set(false);
  }

  async enregistrerConsultation(): Promise<void> {
    if (this.consultation.invalid) {
      this.consultation.markAllAsTouched();
      return;
    }
    const enEdition = this.consultationEnEdition();
    if (enEdition) {
      const ok = await this.confirmation.demander({
        titre: 'Modifier une consultation', libelleOk: 'Modifier',
        message: `Les données médicales de la consultation n° ${enEdition} vont être remplacées. Continuer ?`,
      });
      if (!ok) return;
    }
    const v = this.consultation.getRawValue();
    const requete: ConsultationRequete = { ...v, medecinId: v.medecinId!, dateConsultation: v.dateConsultation! };
    const appel = enEdition
      ? this.api.modifierConsultation(enEdition, requete)
      : this.api.ajouterConsultation(this.dossierId, requete);
    this.enCours.set(true);
    appel.subscribe({
      next: () => {
        this.enCours.set(false);
        this.modaleOuverte.set(false);
        this.notif.succes(enEdition ? 'Consultation modifiée.' : 'Consultation ajoutée au dossier.');
        this.onglet.set('consultations');
        this.charger();
      },
      error: (e) => { this.enCours.set(false); this.notif.erreur(messageErreur(e)); },
    });
  }
}

/** Date et heure locales au format attendu par <input type="datetime-local">. */
function maintenant(): string {
  const d = new Date();
  d.setMinutes(d.getMinutes() - d.getTimezoneOffset());
  return d.toISOString().slice(0, 16);
}
