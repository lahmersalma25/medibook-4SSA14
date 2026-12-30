import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from '../core/auth';
import { DossiersApiService } from './dossiers-api.service';
import { MonDossierComponent } from './mon-dossier.component';

const API = 'http://localhost:8085/api';

describe('DossiersApiService', () => {
  beforeEach(() =>
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] }),
  );

  it('appelle les bonnes URL de la Gateway', () => {
    const api = TestBed.inject(DossiersApiService);
    const ctrl = TestBed.inject(HttpTestingController);

    api.parPatient(501).subscribe();
    api.modifier(3, { allergies: 'Aucune (fictif)' }).subscribe();
    api.ajouterConsultation(3, { medecinId: 205, dateConsultation: '2026-12-10T10:30' }).subscribe();
    api.modifierConsultation(9, { medecinId: 205, dateConsultation: '2026-12-10T10:30' }).subscribe();

    expect(ctrl.expectOne(API + '/dossiers-patients/patient/501').request.method).toBe('GET');
    expect(ctrl.expectOne(API + '/dossiers-patients/3').request.method).toBe('PATCH');
    expect(ctrl.expectOne(API + '/dossiers-patients/3/consultations').request.method).toBe('POST');
    expect(ctrl.expectOne(API + '/consultations/9').request.method).toBe('PUT');
    ctrl.verify();
  });
});

describe('MonDossierComponent', () => {
  function creer(utilisateurId?: number) {
    TestBed.configureTestingModule({
      imports: [MonDossierComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { nom: () => 'patient1', utilisateurId: () => utilisateurId ?? null } },
      ],
    });
    const fixture = TestBed.createComponent(MonDossierComponent);
    fixture.detectChanges();
    return fixture;
  }

  it('charge uniquement le dossier du patient connecté', async () => {
    const fixture = creer(501);
    const ctrl = TestBed.inject(HttpTestingController);
    ctrl.expectOne(API + '/dossiers-patients/patient/501').flush({
      id: 7, patientId: 501, groupeSanguin: 'A+', allergies: null, antecedentsMedicaux: null,
      dateCreation: '2026-12-01T09:00:00', dateModification: '2026-12-01T09:00:00',
    });
    ctrl.expectOne(API + '/dossiers-patients/7/consultations').flush([{
      id: 1, dossierPatientId: 7, medecinId: 2, rendezVousId: null, dateConsultation: '2026-12-10T10:30:00',
      motif: 'Contrôle (fictif)', diagnostic: null, traitement: null, observations: null,
    }]);
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Médecin n° 2');
    ctrl.expectOne(API + '/medecins?size=100').flush({ content: [
      { id: 2, prenom: 'Karim', nom: 'Trabelsi', specialite: { id: 1, libelle: 'Médecine générale', description: null } },
    ], page: {} });
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Dr Karim Trabelsi');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('A+');
    ctrl.verify();
  });

  it('sans identifiant dans le jeton : message, aucun appel', async () => {
    const fixture = creer();
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain("n'est pas encore relié");
    TestBed.inject(HttpTestingController).verify();
  });
});

describe('ListeDossiersComponent', () => {
  const dossier = (id: number, patientId: number, groupe: string | null) => ({
    id, patientId, groupeSanguin: groupe, allergies: id === 2 ? 'Pollen (fictif)' : null, antecedentsMedicaux: null,
    dateCreation: '2026-12-01T09:00:00', dateModification: `2026-12-${String(id).padStart(2, '0')}T09:00:00`,
  });

  async function creer() {
    const { ListeDossiersComponent } = await import('./liste-dossiers.component');
    const { provideRouter } = await import('@angular/router');
    TestBed.configureTestingModule({
      imports: [ListeDossiersComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(ListeDossiersComponent);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne(API + '/dossiers-patients')
      .flush(Array.from({ length: 10 }, (_, i) => dossier(i + 1, 500 + i, i % 2 ? 'A+' : null)));
    return fixture.componentInstance;
  }

  it('calcule les statistiques, filtre et pagine (8 par page)', async () => {
    const c = await creer();
    expect(c.stats()[0].valeur).toBe(10);
    expect(c.stats()[2].valeur).toBe(1);
    expect(c.pageCourante()).toHaveLength(8);
    expect(c.nbPages()).toBe(2);

    c.filtreGroupe.set('A+');
    expect(c.filtres()).toHaveLength(5);
    c.filtreGroupe.set('');
    c.filtre.set('pollen');
    expect(c.filtres().map((d) => d.id)).toEqual([2]);
  });

  it('répartit les groupes sanguins et filtre au clic', async () => {
    const c = await creer();
    expect(c.repartition().map((r) => [r.cle, r.nombre, r.pourcent])).toEqual([['-', 5, 50], ['A+', 5, 50]]);
    c.basculerGroupe('A+');
    expect(c.filtres()).toHaveLength(5);
    c.basculerGroupe('A+');
    expect(c.filtres()).toHaveLength(10);
  });

  it('trie par patient croissant puis décroissant', async () => {
    const c = await creer();
    c.trier('patientId');
    expect(c.filtres()[0].patientId).toBe(500);
    c.trier('patientId');
    expect(c.filtres()[0].patientId).toBe(509);
  });
});
