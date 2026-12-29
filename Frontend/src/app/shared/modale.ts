import { Component, ElementRef, afterNextRender, input, output, viewChild } from '@angular/core';

/** Fenêtre modale native : <dialog> gère le focus, la touche Échap et l'arrière-plan. */
@Component({
  selector: 'app-modale',
  template: `
    <dialog #d (close)="fermer.emit()" aria-labelledby="titre-modale">
      <header>
        <h2 id="titre-modale">{{ titre() }}</h2>
        <button type="button" class="lien" (click)="d.close()">Fermer</button>
      </header>
      <ng-content />
    </dialog>
  `,
})
export class Modale {
  readonly titre = input.required<string>();
  readonly fermer = output<void>();
  private readonly d = viewChild.required<ElementRef<HTMLDialogElement>>('d');
  constructor() {
    afterNextRender(() => this.d().nativeElement.showModal());
  }
}
