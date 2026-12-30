import { Component, HostListener, input, output } from '@angular/core';

/** Fenêtre modale Bootstrap pilotée par Angular (sans le JavaScript de Bootstrap). */
@Component({
  selector: 'app-modale',
  template: `
    @if (ouverte()) {
      <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true">
        <div class="modal-dialog modal-dialog-centered modal-dialog-scrollable" [class.modal-lg]="large()">
          <div class="modal-content shadow">
            <div class="modal-header">
              <h5 class="modal-title"><i class="bi {{ icone() }} me-2 text-primary"></i>{{ titre() }}</h5>
              <button type="button" class="btn-close" aria-label="Fermer" (click)="fermer.emit()"></button>
            </div>
            <div class="modal-body"><ng-content /></div>
          </div>
        </div>
      </div>
      <div class="modal-backdrop show"></div>
    }
  `,
})
export class ModaleComponent {
  readonly ouverte = input(false);
  readonly titre = input('');
  readonly icone = input('bi-pencil-square');
  readonly large = input(false);
  readonly fermer = output<void>();

  @HostListener('document:keydown.escape')
  echap(): void {
    if (this.ouverte()) this.fermer.emit();
  }
}
