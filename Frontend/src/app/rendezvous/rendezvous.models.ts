import { Role } from '../core/modeles';

export type StatutRdv = 'EN_ATTENTE' | 'CONFIRME' | 'REFUSE' | 'ANNULE' | 'TERMINE';

export interface RendezVous {
  id: number;
  patientId: number;
  medecinId: number;
  disponibiliteId: number;
  /** aaaa-mm-jj */
  date: string;
  /** hh:mm:ss */
  heureDebut: string;
  heureFin: string;
  motif: string;
  statut: StatutRdv;
  version: number;
}

export interface ActionRdv {
  statut: StatutRdv;
  libelle: string;
  icone: string;
  classe: string;
}

export const STATUTS: Record<StatutRdv, { libelle: string; classe: string }> = {
  EN_ATTENTE: { libelle: 'En attente', classe: 'text-bg-warning' },
  CONFIRME: { libelle: 'Confirmé', classe: 'text-bg-success' },
  REFUSE: { libelle: 'Refusé', classe: 'text-bg-danger' },
  ANNULE: { libelle: 'Annulé', classe: 'text-bg-secondary' },
  TERMINE: { libelle: 'Terminé', classe: 'text-bg-info' },
};

const CONFIRMER: ActionRdv = { statut: 'CONFIRME', libelle: 'Confirmer', icone: 'bi-check-lg', classe: 'btn-outline-success' };
const REFUSER: ActionRdv = { statut: 'REFUSE', libelle: 'Refuser', icone: 'bi-x-lg', classe: 'btn-outline-danger' };
const TERMINER: ActionRdv = { statut: 'TERMINE', libelle: 'Terminer', icone: 'bi-flag', classe: 'btn-outline-primary' };
const ANNULER: ActionRdv = { statut: 'ANNULE', libelle: 'Annuler', icone: 'bi-x-circle', classe: 'btn-outline-danger' };

export const estActif = (r: RendezVous) => r.statut === 'EN_ATTENTE' || r.statut === 'CONFIRME';
export const debut = (r: { date: string; heureDebut: string }) => new Date(`${r.date}T${r.heureDebut}`);

/** Boutons à montrer. Mêmes règles que rendezvous-service, qui reste seul juge. */
export function actionsPossibles(r: RendezVous, role: Role | null, maintenant = new Date()): ActionRdv[] {
  if (!estActif(r)) return [];
  if (role === 'PATIENT') return [ANNULER];
  const actions = r.statut === 'EN_ATTENTE' ? [CONFIRMER, REFUSER] : debut(r) <= maintenant ? [TERMINER] : [];
  return role === 'ADMIN' ? [...actions, ANNULER] : actions;
}
