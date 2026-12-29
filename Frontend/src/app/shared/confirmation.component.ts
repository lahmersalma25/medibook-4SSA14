import { Component, HostListener, inject } from '@angular/core';
import { ConfirmationService } from './confirmation.service';

@Component({
  selector: 'app-confirmation',
  template: `
    @if (service.demande(); as d) {
      <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true">
        <div class="modal-dialog modal-dialog-centered">
          <div class="modal-content shadow">
            <div class="modal-header">
              <h5 class="modal-title"><i class="bi bi-question-circle me-2"></i>{{ d.titre }}</h5>
              <button type="button" class="btn-close" aria-label="Fermer" (click)="service.repondre(false)"></button>
            </div>
            <div class="modal-body">{{ d.message }}</div>
            <div class="modal-footer">
              <button type="button" class="btn btn-outline-secondary" (click)="service.repondre(false)">Annuler</button>
              <button type="button" class="btn btn-{{ d.variante ?? 'primary' }}" (click)="service.repondre(true)">
                {{ d.libelleOk ?? 'Confirmer' }}
              </button>
            </div>
          </div>
        </div>
      </div>
      <div class="modal-backdrop show"></div>
    }
  `,
})
export class ConfirmationComponent {
  readonly service = inject(ConfirmationService);

  @HostListener('document:keydown.escape')
  echap(): void {
    if (this.service.demande()) this.service.repondre(false);
  }
}
