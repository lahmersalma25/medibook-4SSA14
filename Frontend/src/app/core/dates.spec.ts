import { heure, isoLocal, lundiCourant, plusJours } from './dates';

describe('dates', () => {
  it('garde le jour local, même juste après minuit', () => {
    expect(isoLocal(new Date(2027, 0, 5, 0, 10))).toBe('2027-01-05');
  });
  it('change de mois et d\'année', () => {
    expect(plusJours('2026-12-29', 7)).toBe('2027-01-05');
  });
  it('affiche la semaine courante, ou la suivante le week-end', () => {
    expect(lundiCourant(new Date(2026, 11, 29))).toBe('2026-12-28');
    expect(lundiCourant(new Date(2027, 0, 2))).toBe('2027-01-04');
    expect(lundiCourant(new Date(2027, 0, 3))).toBe('2027-01-04');
  });
  it('raccourcit les heures du serveur', () => expect(heure('09:30:00')).toBe('09:30'));
});
