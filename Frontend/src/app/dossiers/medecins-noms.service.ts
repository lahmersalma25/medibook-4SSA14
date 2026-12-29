import { Injectable, computed, inject, signal } from '@angular/core';
import { ApiService } from '../core/api';
import { Medecin } from '../core/modeles';

/**
 * Praticiens lus dans medecins-service, pour afficher un nom à la place d'un identifiant.
 * Rien n'est copié côté dossiers : si medecins-service est arrêté, l'identifiant reste affiché.
 */
@Injectable({ providedIn: 'root' })
export class MedecinsNomsService {
  private readonly api = inject(ApiService);
  private demande = false;

  readonly medecins = signal<Medecin[]>([]);
  private readonly noms = computed(() => new Map(this.medecins().map((m) => [m.id, `Dr ${m.prenom} ${m.nom} (${m.specialite.libelle})`])));

  charger(): void {
    if (this.demande) return;
    this.demande = true;
    this.api.medecins({ size: 100 }).subscribe({
      next: (p) => this.medecins.set(p.content),
      error: () => (this.demande = false),
    });
  }

  nom(id: number): string {
    return this.noms().get(id) ?? `Médecin n° ${id}`;
  }
}
