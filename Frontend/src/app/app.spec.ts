import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AuthService } from './core/auth';

describe('App', () => {
  async function menu(role: string | null) {
    TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), { provide: AuthService, useValue: {
        connecte: () => role !== null, role: () => role, admin: () => role === 'ADMIN', nom: () => 'Amira Ben Salah',
      } }],
    });
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  it('médecin : planning et dossiers patients', async () => {
    const texte = await menu('MEDECIN');
    for (const lien of ['Praticiens', 'Mon planning', 'Dossiers patients', 'Amira Ben Salah']) expect(texte).toContain(lien);
    expect(texte).not.toContain('Mon dossier');
  });

  it('patient : son dossier seulement', async () => {
    const texte = await menu('PATIENT');
    expect(texte).toContain('Mon dossier');
    expect(texte).not.toContain('Dossiers patients');
  });

  it('administrateur : aucun accès aux dossiers médicaux', async () => {
    const texte = await menu('ADMIN');
    expect(texte).toContain('Spécialités');
    expect(texte).toContain('Comptes');
    expect(texte).not.toMatch(/Dossiers patients|Mon dossier/);
  });

  it('visiteur : connexion et inscription', async () => expect(await menu(null)).toMatch(/S'inscrire[^]*Se connecter/));
});
