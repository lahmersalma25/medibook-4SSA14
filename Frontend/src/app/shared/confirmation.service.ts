import { Injectable, signal } from '@angular/core';

export interface DemandeConfirmation {
  titre: string;
  message: string;
  libelleOk?: string;
  variante?: 'primary' | 'danger' | 'warning';
}

/** Boîte de confirmation : const ok = await confirmation.demander({...}). */
@Injectable({ providedIn: 'root' })
export class ConfirmationService {
  readonly demande = signal<DemandeConfirmation | null>(null);
  private resoudre?: (ok: boolean) => void;

  demander(d: DemandeConfirmation): Promise<boolean> {
    this.resoudre?.(false);
    this.demande.set(d);
    return new Promise((r) => (this.resoudre = r));
  }

  repondre(ok: boolean): void {
    this.demande.set(null);
    this.resoudre?.(ok);
    this.resoudre = undefined;
  }
}
