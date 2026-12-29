import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

/** Cadre des pages Médecins et Disponibilités : leur feuille de style (praticiens.css) ne s'applique qu'ici. */
@Component({
  selector: 'app-espace-praticiens',
  imports: [RouterOutlet],
  template: `<div class="praticiens" data-bs-theme="light"><router-outlet /></div>`,
})
export class EspacePraticiens {}
