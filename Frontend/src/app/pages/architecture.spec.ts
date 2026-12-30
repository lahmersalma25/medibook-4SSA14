import { TestBed } from '@angular/core/testing';
import { ThemeService } from '../core/theme.service';
import { ArchitectureComponent } from './architecture.component';

describe('ArchitectureComponent', () => {
  it('avance dans un scénario et revient au début quand on en change', async () => {
    const fixture = TestBed.createComponent(ArchitectureComponent);
    const c = fixture.componentInstance;
    await fixture.whenStable();
    const texte = () => (fixture.nativeElement as HTMLElement).textContent;
    expect(texte()).toContain('Étape 1 sur 4');

    c.etape.set(1);
    await fixture.whenStable();
    expect(texte()).toContain("2. Vérifier le compte et le créneau");

    c.choisir(1);
    await fixture.whenStable();
    expect(texte()).toContain('Étape 1 sur 5');
  });
});

describe('ThemeService', () => {
  afterEach(() => {
    localStorage.removeItem('medibook-theme');
    document.documentElement.removeAttribute('data-bs-theme');
  });

  it('bascule le thème et mémorise le choix', () => {
    localStorage.removeItem('medibook-theme');
    const s = TestBed.inject(ThemeService);
    expect(document.documentElement.getAttribute('data-bs-theme')).toBe('light');
    s.basculer();
    expect(document.documentElement.getAttribute('data-bs-theme')).toBe('dark');
    expect(localStorage.getItem('medibook-theme')).toBe('dark');
  });
});
