import { Injectable, signal } from '@angular/core';

export type Theme = 'light' | 'dark';
const CLE = 'medibook-theme';

/** Thème clair ou sombre de Bootstrap (attribut data-bs-theme), mémorisé dans le navigateur. */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  readonly theme = signal<Theme>(localStorage.getItem(CLE) === 'dark' ? 'dark' : 'light');

  constructor() {
    this.appliquer();
  }

  basculer(): void {
    this.theme.set(this.theme() === 'dark' ? 'light' : 'dark');
    localStorage.setItem(CLE, this.theme());
    this.appliquer();
  }

  private appliquer(): void {
    document.documentElement.setAttribute('data-bs-theme', this.theme());
  }
}
