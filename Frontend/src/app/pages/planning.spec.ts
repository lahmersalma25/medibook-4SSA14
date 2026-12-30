import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../core/auth';
import { isoLocal, plusJours } from '../core/dates';
import { Planning } from './planning';

const API = 'http://localhost:8085/api';

describe('Planning : réservation par un patient', () => {
  it('envoie la demande quand le patient clique sur le bouton du formulaire', async () => {
    HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) { this.open = true; };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: AuthService, useValue: { role: () => 'PATIENT', peutGerer: () => false } },
      ],
    });
    const fixture = TestBed.createComponent(Planning);
    fixture.componentRef.setInput('id', '1');
    const ctrl = TestBed.inject(HttpTestingController);
    const page = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    ctrl.expectOne(API + '/medecins/1').flush({
      id: 1, nom: 'Ben Salah', prenom: 'Amira', specialite: { id: 1, nom: 'Cardiologie' }, ville: 'Tunis', actif: true, dureeConsultationMinutes: 30,
    });
    // semaine suivante : toutes ses dates sont à venir, quel que soit le jour où le test est lancé
    ctrl.match((r) => r.url.endsWith('/disponibilites')).forEach((r) => r.flush([]));
    await fixture.whenStable();
    page.querySelector<HTMLButtonElement>('[aria-label="Semaine suivante"]')!.click();
    const semaine = ctrl.expectOne((r) => r.url.endsWith('/disponibilites'));
    const date = semaine.request.params.get('du') ?? plusJours(isoLocal(new Date()), 7);
    semaine.flush([{ id: 4, medecinId: 1, date, heureDebut: '09:00:00', heureFin: '09:30:00', statut: 'LIBRE', motif: null }]);
    await fixture.whenStable();

    page.querySelector<HTMLButtonElement>('.creneau.libre')!.click();
    await fixture.whenStable();
    const bouton = () => page.querySelector<HTMLButtonElement>('dialog button[type="submit"]')!;
    bouton().click();
    await fixture.whenStable();
    ctrl.expectNone(API + '/rendezvous');
    expect(page.textContent).toContain('Indiquez pourquoi vous consultez.');

    const motif = page.querySelector<HTMLTextAreaElement>('#r-motif')!;
    motif.value = ' Contrôle annuel ';
    motif.dispatchEvent(new Event('input'));
    bouton().click();
    const demande = ctrl.expectOne(API + '/rendezvous');
    expect(demande.request.body).toEqual({ disponibiliteId: 4, motif: 'Contrôle annuel' });
  });
});
