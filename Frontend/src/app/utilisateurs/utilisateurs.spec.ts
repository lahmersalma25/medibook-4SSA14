import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from '../core/auth';
import { ComptesComponent } from './comptes.component';
import { InscriptionComponent } from './inscription.component';
import { UtilisateursApiService } from './utilisateurs-api.service';

const API = 'http://localhost:8085/api';
const compte = (id: number, prenom: string, role: string, actif = true) => ({
  id, keycloakId: 'uuid-' + id, prenom, nom: 'Test', email: `${prenom}@medibook.tn`, telephone: null, role, actif,
  dateCreation: '2026-12-29T10:00:00Z',
});

function preparer() {
  TestBed.configureTestingModule({
    providers: [
      provideHttpClient(), provideHttpClientTesting(),
      { provide: AuthService, useValue: { sub: () => 'uuid-500', indisponible: () => false } },
    ],
  });
  return TestBed.inject(HttpTestingController);
}

describe('UtilisateursApiService', () => {
  it('envoie seulement les filtres remplis', () => {
    const ctrl = preparer();
    const api = TestBed.inject(UtilisateursApiService);
    api.rechercher({ recherche: '  lina ', role: 'PATIENT', actif: '', page: 2 }).subscribe();
    ctrl.expectOne(API + '/utilisateurs?page=2&size=10&sort=nom&recherche=lina&role=PATIENT');
    api.changerStatut(501, false).subscribe();
    expect(ctrl.expectOne(API + '/utilisateurs/501/statut').request.body).toEqual({ actif: false });
    ctrl.verify();
  });
});

describe('InscriptionComponent', () => {
  const saisie = {
    prenom: 'Nour', nom: 'Gharbi', email: 'nour@medibook.tn', telephone: '+216 98 123 456',
    motDePasse: 'Patient123!', confirmation: 'Patient123!',
  };

  it('refuse deux mots de passe différents', () => {
    const ctrl = preparer();
    const page = TestBed.createComponent(InscriptionComponent).componentInstance;
    page.form.setValue({ ...saisie, confirmation: 'autre' });
    page.envoyer();
    ctrl.expectNone(API + '/auth/inscription');
  });

  it("crée le compte sans envoyer la confirmation, puis propose de se connecter", async () => {
    const ctrl = preparer();
    const fixture = TestBed.createComponent(InscriptionComponent);
    fixture.componentInstance.form.setValue(saisie);
    fixture.componentInstance.envoyer();
    const r = ctrl.expectOne(API + '/auth/inscription');
    const { confirmation, ...attendu } = saisie;
    expect(r.request.body).toEqual({ ...attendu, telephone: '+21698123456' });
    r.flush(compte(1000, 'nour', 'PATIENT'));
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Votre compte est créé');
  });

  it("affiche l'erreur du service", async () => {
    const ctrl = preparer();
    const fixture = TestBed.createComponent(InscriptionComponent);
    fixture.componentInstance.form.setValue(saisie);
    fixture.componentInstance.envoyer();
    ctrl.expectOne(API + '/auth/inscription').flush({ detail: 'Cet email est déjà utilisé' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).querySelector('[role=alert]')?.textContent).toContain('déjà utilisé');
  });
});

describe('ComptesComponent', () => {
  it("n'offre pas de désactiver ou de supprimer son propre compte", async () => {
    const ctrl = preparer();
    const fixture = TestBed.createComponent(ComptesComponent);
    await new Promise((r) => setTimeout(r, 10));
    ctrl.expectOne(API + '/utilisateurs?page=0&size=10&sort=nom').flush({
      content: [compte(500, 'admin', 'ADMIN'), compte(501, 'lina', 'PATIENT')],
      page: { size: 10, number: 0, totalElements: 2, totalPages: 1 },
    });
    await fixture.whenStable();
    const [moi, lina] = (fixture.nativeElement as HTMLElement).querySelectorAll('tbody tr');
    expect(moi.textContent).toContain('Vous');
    expect(moi.textContent).not.toContain('Désactiver');
    expect(moi.querySelector('select')).toBeNull();
    expect(lina.textContent).toContain('Désactiver');
  });
});
