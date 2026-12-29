import { Component, input } from '@angular/core';

/** Attente : lignes grisées (placeholders Bootstrap) et texte lu par les lecteurs d'écran. */
@Component({
  selector: 'app-chargement',
  template: `
    <div class="py-3" role="status">
      <div class="small text-secondary mb-3"><span class="spinner-border spinner-border-sm text-primary me-2"></span>{{ texte() }}</div>
      <div class="placeholder-glow" aria-hidden="true">
        @for (l of largeurs; track $index) {
          <span class="placeholder rounded d-block mb-3 col-{{ l }}" style="height: 1.1rem"></span>
        }
      </div>
    </div>
  `,
})
export class ChargementComponent {
  readonly texte = input('Chargement…');
  readonly largeurs = [12, 10, 11, 8];
}
