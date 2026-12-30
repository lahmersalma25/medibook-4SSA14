import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../core/auth';
import { isoLocal, plusJours } from '../core/dates';
import { ConfirmationService } from '../shared/confirmation.service';
import { RendezVous, StatutRendezVous } from './rendezvous-api.service';
import { RendezVousComponent } from './rendezvous.component';

const API = 'http://localhost:8085/api';
const DEMAIN = plusJours(isoLocal(new Date()), 1);
const rdv = (statut: StatutRendezVous, date = DEMAIN): RendezVous => ({
  id: 7, patientId: 501, patientNom: 'Lina Mansour', medecinId: 1, disponibiliteId: 4, date,
  heureDebut: '09:00:00', heureFin: '09:30:00', motif: 'Contrôle annuel', statut,
});

function ouvrir(role: string) {
  TestBed.configureTestingModule({
    providers: [
      provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
      { provide: AuthService, useValue: { role: () => role } },
      { provide: ConfirmationService, useValue: { demander: () => Promise.resolve(true) } },
    ],
  });
  const fixture = TestBed.createComponent(RendezVousComponent);
  return { fixture, page: fixture.componentInstance, ctrl: TestBed.inject(HttpTestingController) };
}
const liste = (ctrl: HttpTestingController) => ctrl.expectOne((r) => r.method === 'GET' && r.url === API + '/rendezvous');

describe('RendezVousComponent', () => {
  it('propose les seules actions permises au rôle et au statut', () => {
    const libelles = (role: string, r: RendezVous) => {
      TestBed.resetTestingModule();
      return ouvrir(role).page.actions(r).map((a) => a.statut);
    };
    expect(libelles('PATIENT', rdv('CONFIRME'))).toEqual(['ANNULE']);
    expect(libelles('PATIENT', rdv('CONFIRME', '2026-01-05'))).toEqual([]);
    expect(libelles('MEDECIN', rdv('EN_ATTENTE'))).toEqual(['CONFIRME', 'REFUSE']);
    expect(libelles('MEDECIN', rdv('CONFIRME', '2026-01-05'))).toEqual(['TERMINE', 'ANNULE']);
    expect(libelles('ADMIN', rdv('ANNULE'))).toEqual([]);
  });

  it("affiche l'agenda du médecin, confirme une demande puis recharge", async () => {
    const { fixture, page, ctrl } = ouvrir('MEDECIN');
    const r = liste(ctrl);
    expect(r.request.params.get('du')).toBe(isoLocal(new Date()));
    r.flush({ content: [rdv('EN_ATTENTE')], page: { size: 20, number: 0, totalElements: 1, totalPages: 1 } });
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Lina Mansour');
    await page.executer(rdv('EN_ATTENTE'), page.actions(rdv('EN_ATTENTE'))[0]);
    const maj = ctrl.expectOne(API + '/rendezvous/7/statut');
    expect(maj.request.body).toEqual({ statut: 'CONFIRME' });
    maj.flush(rdv('CONFIRME'));
    liste(ctrl);
  });

  it('explique une panne du service', async () => {
    const { fixture, ctrl } = ouvrir('PATIENT');
    liste(ctrl).flush({ detail: 'Le service Rendez-vous est indisponible' }, { status: 503, statusText: 'Service Unavailable' });
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).querySelector('[role=alert]')?.textContent).toContain('indisponible');
  });
});
