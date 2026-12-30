import { Component, ElementRef, afterNextRender, input, output, viewChild } from '@angular/core';

/** Fenêtre modale native : <dialog> gère le focus, la touche Échap et l'arrière-plan. */
@Component({
  selector: 'app-modale',
  template: `
    <dialog #d (close)="fermer.emit()" aria-labelledby="titre-modale">
      <header>
        <h2 id="titre-modale" class="h5 mb-0"><i class="bi {{ icone() }} me-2 text-primary"></i>{{ titre() }}</h2>
        <button type="button" class="btn-close" aria-label="Fermer" (click)="d.close()"></button>
      </header>
      <div class="corps"><ng-content /></div>
    </dialog>
  `,
})
export class Modale {
  readonly titre = input.required<string>();
  readonly icone = input('bi-pencil-square');
  readonly fermer = output<void>();
  private readonly d = viewChild.required<ElementRef<HTMLDialogElement>>('d');
  constructor() {
    afterNextRender(() => this.d().nativeElement.showModal());
  }
}
