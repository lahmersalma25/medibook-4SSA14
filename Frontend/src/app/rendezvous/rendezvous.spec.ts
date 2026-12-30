import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { TableauDeBordComponent } from '../analytique/tableau-de-bord.component';
import { AuthService } from '../core/auth';
import { isoLocal, plusJours } from '../core/dates';
import { ListeRendezVousComponent } from './liste-rendezvous.component';
import { RendezVousApiService } from './rendezvous-api.service';
import { RendezVous, StatutRdv, actionsPossibles } from './rendezvous.models';
import { ReservationComponent } from './reservation.component';

const API = 'http://localhost:8085/api';
const aujourdhui = isoLocal(new Date());
const demain = plusJours(aujourdhui, 1);
const rdv = (id: number, statut: StatutRdv, date = demain): RendezVous => ({
  id, patientId: 501, medecinId: 1, disponibiliteId: id, date, heureDebut: '09:00:00', heureFin: '09:30:00', motif: 'Contrôle ' + id, statut, version: 0,
});
const medecins = {
  content: [{ id: 1, nom: 'Ben Salah', prenom: 'Amira', ville: 'Tunis', actif: true, specialite: { id: 2, libelle: 'Cardiologie', description: null } }],
  page: { size: 100, number: 0, totalElements: 1, totalPages: 1 },
};

function preparer(role = 'PATIENT') {
  TestBed.configureTestingModule({
    providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]), { provide: AuthService, useValue: { role: () => role } }],
  });
  return TestBed.inject(HttpTestingController);
}
const libelles = (r: RendezVous, role: 'PATIENT' | 'MEDECIN' | 'ADMIN') => actionsPossibles(r, role).map((a) => a.libelle);

describe('actionsPossibles', () => {
  it('suit les droits et les transitions de rendezvous-service', () => {
    expect(libelles(rdv(1, 'EN_ATTENTE'), 'PATIENT')).toEqual(['Annuler']);
    expect(libelles(rdv(1, 'EN_ATTENTE'), 'MEDECIN')).toEqual(['Confirmer', 'Refuser']);
    expect(libelles(rdv(1, 'CONFIRME'), 'MEDECIN')).toEqual([]); // pas encore commencé
    expect(libelles(rdv(1, 'CONFIRME', '2026-01-05'), 'MEDECIN')).toEqual(['Terminer']);
    expect(libelles(rdv(1, 'CONFIRME'), 'ADMIN')).toEqual(['Annuler']);
    expect(libelles(rdv(1, 'TERMINE'), 'ADMIN')).toEqual([]);
  });
});

describe('RendezVousApiService', () => {
  it('lit toutes les pages', () => {
    const ctrl = preparer();
    let total = 0;
    TestBed.inject(RendezVousApiService).lister().subscribe((l) => (total = l.length));
    ctrl.expectOne(API + '/rendezvous?page=0&taille=100').flush(Array.from({ length: 100 }, (_, i) => rdv(i, 'ANNULE')));
    ctrl.expectOne(API + '/rendezvous?page=1&taille=100').flush([rdv(100, 'ANNULE')]);
    expect(total).toBe(101);
  });
});

describe('ListeRendezVousComponent', () => {
  it('confirme une demande et met la ligne à jour', async () => {
    const ctrl = preparer('MEDECIN');
    const fixture = TestBed.createComponent(ListeRendezVousComponent);
    ctrl.expectOne(API + '/rendezvous?page=0&taille=100').flush([rdv(1, 'EN_ATTENTE'), rdv(2, 'TERMINE')]);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelectorAll('tbody tr').length).toBe(1);
    [...page.querySelectorAll('button')].find((b) => b.textContent!.includes('Confirmer'))!.click();
    const r = ctrl.expectOne(API + '/rendezvous/1/statut');
    expect(r.request.body).toEqual({ statut: 'CONFIRME' });
    r.flush(rdv(1, 'CONFIRME'));
    await fixture.whenStable();
    expect(page.querySelector('tbody .badge')!.textContent).toContain('Confirmé');
  });
});

describe('ReservationComponent', () => {
  it('ne propose que les créneaux libres, puis envoie le créneau et le motif', async () => {
    const ctrl = preparer();
    const fixture = TestBed.createComponent(ReservationComponent);
    fixture.componentRef.setInput('medecin', '1');
    ctrl.expectOne(API + '/medecins?size=100').flush(medecins);
    await fixture.whenStable();
    const c = (id: number, h: string, statut: string) => ({ id, medecinId: 1, date: demain, heureDebut: h, heureFin: h, statut, rendezVousId: null, motif: null });
    ctrl.expectOne(`${API}/medecins/1/disponibilites?du=${aujourdhui}&au=${plusJours(aujourdhui, 6)}`)
      .flush([c(10, '10:00:00', 'LIBRE'), c(11, '11:00:00', 'RESERVEE')]);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;
    const creneaux = page.querySelectorAll<HTMLButtonElement>('button[aria-pressed]');
    expect([...creneaux].map((b) => b.textContent)).toEqual(['10:00']);
    creneaux[0].click();
    await fixture.whenStable();
    const motif = page.querySelector('textarea')!;
    motif.value = ' Contrôle ';
    motif.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    page.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    expect(ctrl.expectOne(API + '/rendezvous').request.body).toEqual({ disponibiliteId: 10, motif: 'Contrôle' });
  });
});

describe('TableauDeBordComponent', () => {
  it('affiche les indicateurs et les conseils', async () => {
    const ctrl = preparer('ADMIN');
    const fixture = TestBed.createComponent(TableauDeBordComponent);
    ctrl.expectOne(API + '/medecins?size=100').flush(medecins);
    ctrl.expectOne(API + '/analytique/indicateurs?jours=30').flush({
      jours: 30, rendezVous: 8, annules: 3, termines: 1, consultations: 4, tauxAnnulation: 37.5,
      medecins: [{ medecinId: 1, rendezVous: 8, annules: 3, termines: 1, consultations: 4, tauxAnnulation: 37.5 }],
      jourSemaine: [{ libelle: 'Lundi', nombre: 5 }], heures: [{ libelle: '09 h', nombre: 5 }],
    });
    ctrl.expectOne(API + '/analytique/recommandations?jours=30').flush([
      { niveau: 'ALERTE', titre: "Beaucoup d'annulations", explication: '3 sur 8', medecinId: 1 }]);
    await fixture.whenStable();
    const texte = (fixture.nativeElement as HTMLElement).textContent!;
    expect(texte).toContain("Beaucoup d'annulations");
    expect(texte).toContain('Amira Ben Salah');
    expect(texte).toContain('37.5');
  });
});
