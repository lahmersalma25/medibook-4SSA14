import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from '../core/auth';
import { StatistiquesComponent } from './statistiques.component';

const URL = 'http://localhost:8085/api/analytique/graphql';
const TABLEAU = {
  totaux: { rendezVous: 5, enAttente: 1, termines: 2, consultations: 1, tauxAnnulation: 0.4 },
  parJour: [{ jour: '2026-12-28', maintenus: 3, perdus: 2 }, { jour: '2026-12-29', maintenus: 0, perdus: 0 }],
  parMedecin: [{ praticien: { id: '1', nom: 'Dr Amira Ben Salah', specialite: 'Cardiologie' }, rendezVous: 5, termines: 2, perdus: 2, tauxAnnulation: 0.4 }],
  affluence: [{ jourSemaine: 1, heure: 9, demandes: 5 }],
  recommandations: [{ priorite: 'HAUTE', constat: '2 rendez-vous sur 5 annulés ou refusés', conseil: 'Rappeler les patients', praticien: { nom: 'Dr Amira Ben Salah' } }],
};

function ouvrir(admin: boolean) {
  TestBed.configureTestingModule({
    providers: [provideHttpClient(), provideHttpClientTesting(), { provide: AuthService, useValue: { admin: () => admin } }],
  });
  const fixture = TestBed.createComponent(StatistiquesComponent);
  const ctrl = TestBed.inject(HttpTestingController);
  return { ctrl, requete: ctrl.expectOne(URL), texte: async () => { await fixture.whenStable(); return (fixture.nativeElement as HTMLElement).textContent!; }, racine: fixture.nativeElement as HTMLElement };
}

describe('StatistiquesComponent', () => {
  it("affiche les indicateurs et les actions conseillées de l'administrateur", async () => {
    const { requete, texte, racine } = ouvrir(true);
    expect(requete.request.body.variables).toMatchObject({ admin: true, medecinId: null });
    requete.flush({ data: { tableauDeBord: TABLEAU } });
    const t = await texte();
    expect(t).toContain('2 rendez-vous sur 5 annulés ou refusés');
    expect(t).toContain('40');
    expect(racine.querySelectorAll('.colonne')).toHaveLength(2);
    expect(racine.querySelector('.niveau-5')?.textContent).toBe('5');
  });

  it('ne demande pas la répartition par praticien pour un médecin', async () => {
    const { ctrl, requete, texte } = ouvrir(false);
    expect(requete.request.body.variables.admin).toBe(false);
    requete.flush({ data: { tableauDeBord: { ...TABLEAU, parMedecin: undefined } } });
    expect(await texte()).not.toContain('Rendez-vous par praticien');
    ctrl.expectNone('http://localhost:8085/api/medecins?size=100');
  });

  it("montre l'erreur GraphQL reçue avec un code 200", async () => {
    const { requete, texte } = ouvrir(false);
    requete.flush({ data: null, errors: [{ message: 'medecins-service est indisponible' }] });
    expect(await texte()).toContain('medecins-service est indisponible');
  });
});
