import { HttpErrorResponse } from '@angular/common/http';
import { messageErreur } from './erreurs';

const reponse = (status: number, error: unknown = null) => messageErreur(new HttpErrorResponse({ status, error }));

describe('messageErreur', () => {
  it('reprend le détail du Problem Details', () =>
    expect(reponse(409, { detail: 'Ce créneau chevauche le créneau 4' })).toBe('Ce créneau chevauche le créneau 4'));
  it('liste les champs refusés', () =>
    expect(reponse(400, { detail: 'x', erreurs: { email: 'doit être une adresse' } })).toBe('email : doit être une adresse'));
  it('comprend le format du service Dossiers patients', () => {
    expect(reponse(404, { message: 'Médecin introuvable' })).toBe('Médecin introuvable');
    expect(reponse(400, { message: 'x', validationErrors: { groupeSanguin: 'invalide' } })).toBe('groupeSanguin : invalide');
  });
  it('explique une Gateway arrêtée', () => expect(reponse(0)).toContain('Gateway'));
  it('explique la limite de débit', () => expect(reponse(429)).toContain('Trop de requêtes'));
});
