import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { messageErreur } from '../core/erreurs';
import { ChargementComponent } from '../shared/chargement.component';
import { ModaleComponent } from '../shared/modale.component';
import { NotificationService } from '../shared/notification.service';
import { DossiersApiService } from './dossiers-api.service';
import { Dossier, GROUPES_SANGUINS } from './dossier.models';

type Tri = 'id' | 'patientId' | 'groupeSanguin' | 'dateModification';
const PAR_PAGE = 8;

/** Vue MEDECIN : statistiques, recherche, tri, pagination et création de dossier. */
@Component({
  selector: 'app-liste-dossiers',
  imports: [ReactiveFormsModule, FormsModule, DatePipe, ChargementComponent, ModaleComponent],
  template: `
    <div class="bandeau d-flex flex-wrap align-items-center justify-content-between gap-3 mb-4">
      <div>
        <h2 class="h3 mb-1"><i class="bi bi-folder2-open me-2"></i>Dossiers patients</h2>
        <div class="sous-titre">Dossiers médicaux et historique des consultations</div>
      </div>
      <div class="d-flex gap-2">
        <button type="button" class="btn btn-outline-light" (click)="charger()" [disabled]="chargement()" title="Actualiser" aria-label="Actualiser">
          <i class="bi bi-arrow-clockwise" [class.spin]="chargement()"></i>
        </button>
        <button type="button" class="btn btn-light" (click)="ouvrirCreation()">
          <i class="bi bi-plus-lg me-1"></i>Nouveau dossier
        </button>
      </div>
    </div>

    <div class="row g-3 mb-4">
      @for (s of stats(); track s.libelle) {
        <div class="col-6 col-lg-3">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body d-flex flex-column flex-sm-row align-items-start align-items-sm-center gap-2 gap-sm-3">
              <div class="rounded-3 px-3 py-2 bg-{{ s.couleur }}-subtle text-{{ s.couleur }}"><i class="bi {{ s.icone }} fs-4"></i></div>
              <div>
                <div class="fs-4 fw-bold lh-1">{{ s.valeur }}</div>
                <div class="small text-secondary">{{ s.libelle }}</div>
              </div>
            </div>
          </div>
        </div>
      }
    </div>

    @if (repartition().length > 0) {
      <div class="card border-0 shadow-sm mb-4">
        <div class="card-body">
          <h3 class="h6 mb-3"><i class="bi bi-droplet-half text-danger me-2"></i>Groupes sanguins
            <span class="fw-normal text-secondary">· cliquer pour filtrer</span></h3>
          <div class="row g-2">
            @for (r of repartition(); track r.groupe) {
              <div class="col-md-6">
                <button type="button" class="btn w-100 d-flex align-items-center gap-3 text-start groupe-ligne" [class.active]="filtreGroupe() === r.cle"
                        [attr.aria-pressed]="filtreGroupe() === r.cle" (click)="basculerGroupe(r.cle)">
                  <span class="fw-semibold text-nowrap" style="width: 6.5rem">{{ r.groupe }}</span>
                  <span class="progress flex-grow-1" style="height: .6rem"><span class="progress-bar" [class.bg-danger]="r.cle !== '-'" [class.bg-secondary]="r.cle === '-'" [style.width.%]="r.pourcent"></span></span>
                  <span class="small text-secondary text-nowrap">{{ r.nombre }} ({{ r.pourcent }} %)</span>
                </button>
              </div>
            }
          </div>
        </div>
      </div>
    }

    <div class="card border-0 shadow-sm">
      <div class="card-header bg-transparent border-0 pt-3">
        <div class="row g-2 align-items-center">
          <div class="col-md-5">
            <div class="input-group">
              <span class="input-group-text"><i class="bi bi-search"></i></span>
              <input class="form-control" aria-label="Filtrer les dossiers" placeholder="Filtrer : n° dossier, patient, allergie…"
                     [ngModel]="filtre()" (ngModelChange)="filtre.set($event); page.set(1)" />
            </div>
          </div>
          <div class="col-md-3">
            <select class="form-select" aria-label="Groupe sanguin" [ngModel]="filtreGroupe()" (ngModelChange)="filtreGroupe.set($event); page.set(1)">
              <option value="">Tous les groupes</option>
              @for (g of groupes; track g) { <option [value]="g">{{ g }}</option> }
              <option value="-">Non renseigné</option>
            </select>
          </div>
          <div class="col-md-4">
            <form class="input-group" [formGroup]="recherche" (ngSubmit)="rechercher()">
              <input type="number" class="form-control" formControlName="patientId" placeholder="ID patient" min="1" />
              <button type="submit" class="btn btn-outline-primary" [disabled]="recherche.invalid">
                <i class="bi bi-box-arrow-in-right me-1"></i>Ouvrir
              </button>
            </form>
          </div>
        </div>
      </div>

      <div class="card-body pt-2">
        @if (chargement() && dossiers().length === 0) {
          <app-chargement texte="Chargement des dossiers…" />
        } @else {
          <div class="table-responsive">
            <table class="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  @for (c of colonnes; track c.cle) {
                    <th class="cursor-pointer user-select-none text-nowrap" (click)="trier(c.cle)">
                      {{ c.libelle }}
                      <i class="bi small" [class]="icoTri(c.cle)"></i>
                    </th>
                  }
                  <th>Allergies</th>
                  <th class="text-end">Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (d of pageCourante(); track d.id) {
                  <tr class="cursor-pointer" (click)="ouvrir(d)">
                    <td class="fw-semibold">#{{ d.id }}</td>
                    <td><i class="bi bi-person text-secondary me-1"></i>Patient {{ d.patientId }}</td>
                    <td>
                      @if (d.groupeSanguin) { <span class="badge text-bg-danger badge-sang">{{ d.groupeSanguin }}</span> }
                      @else { <span class="text-secondary">—</span> }
                    </td>
                    <td class="text-nowrap">{{ d.dateModification | date: 'dd/MM/yyyy HH:mm' }}</td>
                    <td class="text-truncate" style="max-width: 220px">{{ d.allergies || '—' }}</td>
                    <td class="text-end">
                      <button type="button" class="btn btn-sm btn-outline-primary" (click)="ouvrir(d); $event.stopPropagation()">
                        <i class="bi bi-eye me-1"></i>Ouvrir
                      </button>
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td colspan="6" class="text-center text-secondary py-5">
                      <i class="bi bi-inbox fs-2 d-block mb-2"></i>
                      {{ dossiers().length === 0 ? 'Aucun dossier pour le moment.' : 'Aucun dossier ne correspond au filtre.' }}
                      @if (dossiers().length > 0) {
                        <div class="mt-3"><button type="button" class="btn btn-sm btn-outline-primary" (click)="effacerFiltres()">Effacer les filtres</button></div>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          @if (nbPages() > 1) {
            <div class="d-flex justify-content-between align-items-center mt-3">
              <span class="small text-secondary">{{ filtres().length }} dossier(s) · page {{ page() }}/{{ nbPages() }}</span>
              <ul class="pagination pagination-sm mb-0">
                <li class="page-item" [class.disabled]="page() === 1">
                  <button class="page-link" (click)="page.set(page() - 1)"><i class="bi bi-chevron-left"></i></button>
                </li>
                @for (p of pages(); track p) {
                  <li class="page-item" [class.active]="p === page()"><button class="page-link" (click)="page.set(p)">{{ p }}</button></li>
                }
                <li class="page-item" [class.disabled]="page() === nbPages()">
                  <button class="page-link" (click)="page.set(page() + 1)"><i class="bi bi-chevron-right"></i></button>
                </li>
              </ul>
            </div>
          }
        }
      </div>
    </div>

    <app-modale [ouverte]="creationOuverte()" titre="Nouveau dossier médical" icone="bi-folder-plus" (fermer)="creationOuverte.set(false)">
      <form [formGroup]="creation" (ngSubmit)="creer()" novalidate>
        <div class="alert alert-info small py-2">
          <i class="bi bi-info-circle me-1"></i>Le patient est vérifié auprès d'utilisateurs-service avant la création.
        </div>
        <div class="row g-3">
          <div class="col-md-6">
            <label class="form-label">Identifiant patient <span class="text-danger">*</span></label>
            <input type="number" class="form-control" formControlName="patientId" min="1" [class.is-invalid]="invalide('patientId')" />
            <div class="invalid-feedback">Identifiant positif obligatoire.</div>
          </div>
          <div class="col-md-6">
            <label class="form-label">Groupe sanguin</label>
            <select class="form-select" formControlName="groupeSanguin">
              <option [ngValue]="null">Non renseigné</option>
              @for (g of groupes; track g) { <option [ngValue]="g">{{ g }}</option> }
            </select>
          </div>
          <div class="col-12">
            <label class="form-label">Allergies</label>
            <textarea class="form-control" rows="2" formControlName="allergies" maxlength="1000"></textarea>
          </div>
          <div class="col-12">
            <label class="form-label">Antécédents médicaux</label>
            <textarea class="form-control" rows="3" formControlName="antecedentsMedicaux" maxlength="2000"></textarea>
          </div>
        </div>
        <div class="d-flex justify-content-end gap-2 mt-4">
          <button type="button" class="btn btn-outline-secondary" (click)="creationOuverte.set(false)">Annuler</button>
          <button type="submit" class="btn btn-primary" [disabled]="enCours()">
            @if (enCours()) { <span class="spinner-border spinner-border-sm me-1"></span> }
            <i class="bi bi-check-lg me-1"></i>Créer le dossier
          </button>
        </div>
      </form>
    </app-modale>
  `,
  styles: [`.groupe-ligne:hover, .groupe-ligne.active { background: var(--bs-tertiary-bg); border-color: var(--bs-border-color); } .spin { display: inline-block; animation: tourne 1s linear infinite; } @keyframes tourne { to { transform: rotate(360deg); } }`],
})
export class ListeDossiersComponent implements OnInit {
  private readonly api = inject(DossiersApiService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder);
  private readonly notif = inject(NotificationService);

  readonly groupes = GROUPES_SANGUINS;
  readonly colonnes: { cle: Tri; libelle: string }[] = [
    { cle: 'id', libelle: 'N°' }, { cle: 'patientId', libelle: 'Patient' },
    { cle: 'groupeSanguin', libelle: 'Groupe' }, { cle: 'dateModification', libelle: 'Mis à jour' },
  ];

  readonly dossiers = signal<Dossier[]>([]);
  readonly chargement = signal(false);
  readonly enCours = signal(false);
  readonly creationOuverte = signal(false);
  readonly filtre = signal('');
  readonly filtreGroupe = signal('');
  readonly tri = signal<{ cle: Tri; asc: boolean }>({ cle: 'dateModification', asc: false });
  readonly page = signal(1);

  readonly recherche = this.fb.group({ patientId: [null as number | null, [Validators.required, Validators.min(1)]] });
  readonly creation = this.fb.group({
    patientId: [null as number | null, [Validators.required, Validators.min(1)]],
    groupeSanguin: [null as string | null],
    allergies: [''],
    antecedentsMedicaux: [''],
  });

  readonly stats = computed(() => {
    const d = this.dossiers();
    const semaine = Date.now() - 7 * 86400000;
    return [
      { libelle: 'Dossiers', valeur: d.length, icone: 'bi-folder2', couleur: 'primary' },
      { libelle: 'Modifiés (7 jours)', valeur: d.filter((x) => new Date(x.dateModification).getTime() > semaine).length, icone: 'bi-clock-history', couleur: 'success' },
      { libelle: 'Avec allergies', valeur: d.filter((x) => !!x.allergies?.trim()).length, icone: 'bi-exclamation-triangle', couleur: 'warning' },
      { libelle: 'Groupe non renseigné', valeur: d.filter((x) => !x.groupeSanguin).length, icone: 'bi-droplet-half', couleur: 'danger' },
    ];
  });

  /** Nombre de dossiers par groupe sanguin (du plus fréquent au plus rare). */
  readonly repartition = computed(() => {
    const total = this.dossiers().length;
    const compte = new Map<string, number>();
    for (const d of this.dossiers()) compte.set(d.groupeSanguin || '-', (compte.get(d.groupeSanguin || '-') ?? 0) + 1);
    return [...compte].sort((a, b) => b[1] - a[1]).map(([cle, nombre]) => ({
      cle, nombre, groupe: cle === '-' ? 'Non renseigné' : cle, pourcent: Math.round((nombre / total) * 100),
    }));
  });

  readonly filtres = computed(() => {
    const f = this.filtre().trim().toLowerCase();
    const g = this.filtreGroupe();
    const { cle, asc } = this.tri();
    return this.dossiers()
      .filter((d) => !g || (g === '-' ? !d.groupeSanguin : d.groupeSanguin === g))
      .filter((d) => !f || [d.id, d.patientId, d.groupeSanguin, d.allergies, d.antecedentsMedicaux]
        .some((v) => String(v ?? '').toLowerCase().includes(f)))
      .sort((a, b) => {
        const va = a[cle] ?? '', vb = b[cle] ?? '';
        return (va < vb ? -1 : va > vb ? 1 : 0) * (asc ? 1 : -1);
      });
  });
  readonly nbPages = computed(() => Math.max(1, Math.ceil(this.filtres().length / PAR_PAGE)));
  readonly pages = computed(() => Array.from({ length: this.nbPages() }, (_, i) => i + 1));
  readonly pageCourante = computed(() => {
    const debut = (Math.min(this.page(), this.nbPages()) - 1) * PAR_PAGE;
    return this.filtres().slice(debut, debut + PAR_PAGE);
  });

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.api.lister().subscribe({
      next: (d) => { this.dossiers.set(d); this.chargement.set(false); },
      error: (e) => { this.notif.erreur(messageErreur(e)); this.chargement.set(false); },
    });
  }

  basculerGroupe(cle: string): void {
    this.filtreGroupe.set(this.filtreGroupe() === cle ? '' : cle);
    this.page.set(1);
  }

  effacerFiltres(): void {
    this.filtre.set('');
    this.filtreGroupe.set('');
    this.page.set(1);
  }

  trier(cle: Tri): void {
    const t = this.tri();
    this.tri.set({ cle, asc: t.cle === cle ? !t.asc : true });
  }

  icoTri(cle: Tri): string {
    const t = this.tri();
    return t.cle !== cle ? 'bi-arrow-down-up text-secondary opacity-50' : t.asc ? 'bi-sort-up' : 'bi-sort-down';
  }

  ouvrir(d: Dossier): void {
    this.router.navigate(['/medecin/dossiers', d.id]);
  }

  invalide(champ: string): boolean {
    const c = this.creation.get(champ);
    return !!c && c.invalid && (c.touched || c.dirty);
  }

  rechercher(): void {
    this.api.parPatient(this.recherche.value.patientId!).subscribe({
      next: (d) => this.ouvrir(d),
      error: (e) => this.notif.erreur(messageErreur(e)),
    });
  }

  ouvrirCreation(): void {
    this.creation.reset({ patientId: null, groupeSanguin: null, allergies: '', antecedentsMedicaux: '' });
    this.creationOuverte.set(true);
  }

  creer(): void {
    if (this.creation.invalid) {
      this.creation.markAllAsTouched();
      return;
    }
    this.enCours.set(true);
    const v = this.creation.getRawValue();
    this.api.creer({ ...v, patientId: v.patientId! }).subscribe({
      next: (d) => {
        this.enCours.set(false);
        this.creationOuverte.set(false);
        this.notif.succes(`Dossier n° ${d.id} créé pour le patient ${d.patientId}.`);
        this.ouvrir(d);
      },
      error: (e) => { this.enCours.set(false); this.notif.erreur(messageErreur(e)); },
    });
  }
}
