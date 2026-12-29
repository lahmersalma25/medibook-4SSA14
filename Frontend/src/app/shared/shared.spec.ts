import { TestBed } from '@angular/core/testing';
import { ConfirmationService } from './confirmation.service';
import { NotificationService } from './notification.service';

describe('NotificationService', () => {
  it('ajoute puis ferme une notification', () => {
    const s = TestBed.inject(NotificationService);
    s.succes('Dossier mis à jour.');
    expect(s.notifications()).toHaveLength(1);
    expect(s.notifications()[0].type).toBe('success');
    s.fermer(s.notifications()[0].id);
    expect(s.notifications()).toHaveLength(0);
  });
});

describe('ConfirmationService', () => {
  it('renvoie la réponse de l utilisateur', async () => {
    const s = TestBed.inject(ConfirmationService);
    const promesse = s.demander({ titre: 'T', message: 'M' });
    expect(s.demande()?.titre).toBe('T');
    s.repondre(true);
    expect(await promesse).toBe(true);
    expect(s.demande()).toBeNull();
  });

  it('une nouvelle demande annule la précédente', async () => {
    const s = TestBed.inject(ConfirmationService);
    const premiere = s.demander({ titre: '1', message: '' });
    s.demander({ titre: '2', message: '' });
    expect(await premiere).toBe(false);
  });
});
