import { HttpErrorResponse } from '@angular/common/http';
import { messageErreur } from './erreurs';

const reponse = (status: number, error: unknown = null) => messageErreur(new HttpErrorResponse({ status, error }));

describe('messageErreur', () => {
  it('reprend le détail du Problem Details', () =>
    expect(reponse(409, { detail: 'Ce créneau chevauche le créneau 4' })).toBe('Ce créneau chevauche le créneau 4'));
  it('liste les champs refusés', () =>
    expect(reponse(400, { detail: 'x', erreurs: { email: 'doit être une adresse' } })).toBe('email : doit être une adresse'));
  it('explique une Gateway arrêtée', () => expect(reponse(0)).toContain('Gateway'));
  it('explique la limite de débit', () => expect(reponse(429)).toContain('Trop de requêtes'));
});
