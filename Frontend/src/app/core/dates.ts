/** Date locale au format aaaa-mm-jj (toISOString() convertirait en UTC et pourrait changer de jour). */
export function isoLocal(d: Date): string {
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

export function depuisIso(iso: string): Date {
  const [a, m, j] = iso.split('-').map(Number);
  return new Date(a, m - 1, j);
}

export function plusJours(iso: string, n: number): string {
  const d = depuisIso(iso);
  d.setDate(d.getDate() + n);
  return isoLocal(d);
}

/** Lundi de la semaine utile : le week-end, on affiche directement la semaine suivante. */
export function lundiCourant(maintenant = new Date()): string {
  const jour = maintenant.getDay();
  const decalage = jour === 0 ? 1 : jour === 6 ? 2 : 1 - jour;
  return plusJours(isoLocal(maintenant), decalage);
}

export function heure(h: string): string {
  return h.slice(0, 5);
}
