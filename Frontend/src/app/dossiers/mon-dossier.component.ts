import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal, viewChild } from '@angular/core';
import { AuthService } from '../core/auth';
import { messageErreur } from '../core/erreurs';
import { ChargementComponent } from '../shared/chargement.component';
import { ConsultationsListeComponent } from './consultations-liste.component';
import { DossiersApiService } from './dossiers-api.service';
import { Consultation, Dossier } from './dossier.models';

/** Vue PATIENT : lecture seule de son propre dossier (le service refuse tout autre dossier). */
@Component({
  selector: 'app-mon-dossier',
  imports: [ConsultationsListeComponent, ChargementComponent, DatePipe],
  template: `
    <div class="bandeau d-flex flex-wrap align-items-center justify-content-between gap-3 mb-4">
      <div>
        <h2 class="h3 mb-1"><i class="bi bi-person-vcard me-2"></i>Mon dossier médical</h2>
        <div class="sous-titre"><i class="bi bi-lock-fill me-1"></i>Confidentiel · lecture seule · {{ auth.nom() }}</div>
      </div>
      @if (dossier()) {
        <button type="button" class="btn btn-light d-print-none" (click)="imprimer()"><i class="bi bi-printer me-1"></i>Imprimer</button>
      }
    </div>

    @if (erreur()) {
      <div class="alert alert-warning"><i class="bi bi-exclamation-triangle me-2"></i>{{ erreur() }}</div>
    } @else if (!dossier()) {
      <app-chargement texte="Chargement de votre dossier…" />
    } @else {
      @let d = dossier()!;
      <div class="row g-3 mb-4">
        <div class="col-md-4">
          <div class="card border-0 shadow-sm h-100 text-center">
            <div class="card-body">
              <i class="bi bi-droplet-fill text-danger fs-2"></i>
              <div class="small text-secondary mt-1">Groupe sanguin</div>
              <div class="fs-3 fw-bold">{{ d.groupeSanguin ?? '—' }}</div>
            </div>
          </div>
        </div>
        <div class="col-md-4">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <div class="small text-secondary"><i class="bi bi-exclamation-triangle text-warning me-1"></i>Allergies</div>
              <div class="texte-long mt-1">{{ d.allergies || 'Aucune renseignée' }}</div>
            </div>
          </div>
        </div>
        <div class="col-md-4">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <div class="small text-secondary"><i class="bi bi-clipboard2-heart text-primary me-1"></i>Antécédents</div>
              <div class="texte-long mt-1">{{ d.antecedentsMedicaux || 'Aucun renseigné' }}</div>
            </div>
          </div>
        </div>
      </div>

      <div class="d-flex align-items-baseline justify-content-between mb-2">
        <h3 class="h5 mb-0"><i class="bi bi-journal-medical me-2"></i>Mes consultations ({{ consultations().length }})</h3>
        <span class="small text-secondary">Dossier mis à jour le {{ d.dateModification | date: 'dd/MM/yyyy' }}</span>
      </div>
      <app-consultations-liste [consultations]="consultations()" />
    }
  `,
})
export class MonDossierComponent implements OnInit {
  private readonly api = inject(DossiersApiService);
  readonly auth = inject(AuthService);

  readonly dossier = signal<Dossier | null>(null);
  readonly consultations = signal<Consultation[]>([]);
  readonly erreur = signal('');

  private readonly liste = viewChild(ConsultationsListeComponent);

  /** Déplie toutes les consultations, puis ouvre la fenêtre d'impression du navigateur. */
  imprimer(): void {
    this.liste()?.toutDeplier();
    setTimeout(() => window.print(), 100);
  }

  ngOnInit(): void {
    const patientId = this.auth.utilisateurId();
    if (patientId == null) {
      this.erreur.set("Votre compte n'est pas encore relié à un identifiant patient.");
      return;
    }
    this.api.parPatient(patientId).subscribe({
      next: (d) => {
        this.api.consultationsDuDossier(d.id).subscribe({
          next: (c) => { this.consultations.set(c); this.dossier.set(d); },
          error: (e) => this.erreur.set(messageErreur(e)),
        });
      },
      error: (e) => this.erreur.set(
        (e as { status?: number }).status === 404 ? "Aucun dossier médical n'a encore été créé pour vous." : messageErreur(e)),
    });
  }
}
