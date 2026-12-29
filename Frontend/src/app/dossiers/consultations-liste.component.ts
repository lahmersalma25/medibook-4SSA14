import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Consultation } from './dossier.models';
import { MedecinsNomsService } from './medecins-noms.service';

/** Historique des consultations (frise chronologique), partagé entre la vue médecin et la vue patient. */
@Component({
  selector: 'app-consultations-liste',
  imports: [DatePipe, FormsModule],
  template: `
    @if (consultations().length === 0) {
      <div class="text-center text-secondary py-5">
        <i class="bi bi-clipboard2-x fs-2 d-block mb-2"></i>Aucune consultation enregistrée.
      </div>
    } @else {
      <div class="d-flex justify-content-end mb-2 d-print-none">
        <button type="button" class="btn btn-sm btn-link text-decoration-none" (click)="toutBasculer()">
          <i class="bi me-1" [class]="toutOuvert() ? 'bi-arrows-collapse' : 'bi-arrows-expand'"></i>{{ toutOuvert() ? 'Tout replier' : 'Tout déplier' }}
        </button>
      </div>
      @if (consultations().length > 3) {
        <div class="input-group input-group-sm mb-3 d-print-none" style="max-width: 360px">
          <span class="input-group-text"><i class="bi bi-search"></i></span>
          <input class="form-control" placeholder="Rechercher (motif, diagnostic…)" [ngModel]="filtre()" (ngModelChange)="filtre.set($event)" />
        </div>
      }
      <div class="frise">
        @for (c of filtrees(); track c.id) {
          <div class="frise-element">
            <div class="frise-point"></div>
            <div class="card border-0 shadow-sm mb-3">
              <div class="card-body">
                <div class="d-flex flex-wrap justify-content-between align-items-start gap-2">
                  <div>
                    <div class="fw-semibold">{{ c.motif || 'Consultation' }}</div>
                    <div class="small text-secondary">
                      <i class="bi bi-calendar3 me-1"></i>{{ c.dateConsultation | date: 'EEEE dd/MM/yyyy à HH:mm' }}
                      · <i class="bi bi-person-badge ms-1 me-1"></i>{{ noms.nom(c.medecinId) }}
                      @if (c.rendezVousId) { · <span class="badge bg-body-tertiary text-body border ms-1"><i class="bi bi-calendar-check me-1"></i>RDV {{ c.rendezVousId }}</span> }
                    </div>
                  </div>
                  <div class="d-flex gap-1 d-print-none">
                    <button type="button" class="btn btn-sm btn-outline-secondary" (click)="basculer(c.id)">
                      <i class="bi" [class.bi-chevron-down]="!ouvert(c.id)" [class.bi-chevron-up]="ouvert(c.id)"></i>
                      {{ ouvert(c.id) ? 'Masquer' : 'Détails' }}
                    </button>
                    @if (modifiable()) {
                      <button type="button" class="btn btn-sm btn-outline-primary" (click)="modifier.emit(c)">
                        <i class="bi bi-pencil me-1"></i>Modifier
                      </button>
                    }
                  </div>
                </div>
                @if (ouvert(c.id)) {
                  <div class="row g-3 mt-1">
                    @for (b of blocs; track b.cle) {
                      <div class="col-md-4">
                        <div class="bg-body-tertiary rounded-3 p-2 h-100">
                          <div class="small fw-semibold text-secondary"><i class="bi {{ b.icone }} me-1"></i>{{ b.libelle }}</div>
                          <div class="texte-long">{{ c[b.cle] || '—' }}</div>
                        </div>
                      </div>
                    }
                  </div>
                }
              </div>
            </div>
          </div>
        } @empty {
          <p class="text-secondary">Aucune consultation ne correspond à la recherche.</p>
        }
      </div>
    }
  `,
  styles: [`
    .frise { position: relative; padding-left: 1.75rem; }
    .frise::before { content: ''; position: absolute; left: .45rem; top: .5rem; bottom: .5rem; width: 2px; background: var(--bs-border-color); }
    .frise-element { position: relative; }
    .frise-point { position: absolute; left: -1.62rem; top: 1.2rem; width: .9rem; height: .9rem; border-radius: 50%;
      background: var(--mb-accent); border: 3px solid var(--bs-body-bg); box-shadow: 0 0 0 1px var(--mb-accent); }
  `],
})
export class ConsultationsListeComponent implements OnInit {
  protected readonly noms = inject(MedecinsNomsService);
  readonly consultations = input.required<Consultation[]>();
  readonly modifiable = input(false);
  readonly modifier = output<Consultation>();

  readonly filtre = signal('');
  private readonly ouvertes = signal<Set<number>>(new Set());

  readonly blocs: { cle: 'diagnostic' | 'traitement' | 'observations'; libelle: string; icone: string }[] = [
    { cle: 'diagnostic', libelle: 'Diagnostic', icone: 'bi-clipboard2-pulse' },
    { cle: 'traitement', libelle: 'Traitement', icone: 'bi-capsule' },
    { cle: 'observations', libelle: 'Observations', icone: 'bi-chat-left-text' },
  ];

  readonly filtrees = computed(() => {
    const f = this.filtre().trim().toLowerCase();
    return this.consultations().filter((c) => !f ||
      [c.motif, c.diagnostic, c.traitement, c.observations].some((v) => (v ?? '').toLowerCase().includes(f)));
  });

  ngOnInit(): void {
    this.noms.charger();
  }

  ouvert(id: number): boolean {
    return this.ouvertes().has(id);
  }

  readonly toutOuvert = computed(() => this.consultations().length > 0 && this.consultations().every((c) => this.ouvertes().has(c.id)));

  toutDeplier(): void {
    this.ouvertes.set(new Set(this.consultations().map((c) => c.id)));
  }

  toutBasculer(): void {
    if (this.toutOuvert()) this.ouvertes.set(new Set());
    else this.toutDeplier();
  }

  basculer(id: number): void {
    const s = new Set(this.ouvertes());
    s.has(id) ? s.delete(id) : s.add(id);
    this.ouvertes.set(s);
  }
}
