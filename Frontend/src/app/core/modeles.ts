export type Role = 'ADMIN' | 'MEDECIN' | 'PATIENT';
export type Statut = 'LIBRE' | 'RESERVEE' | 'BLOQUEE';

export interface Specialite {
  id: number;
  libelle: string;
  description: string | null;
}

export interface Medecin {
  id: number;
  utilisateurId: string | null;
  nom: string;
  prenom: string;
  email: string;
  telephone: string | null;
  specialite: Specialite;
  adresseCabinet: string | null;
  ville: string;
  tarifConsultation: number | null;
  dureeConsultationMinutes: number;
  biographie: string | null;
  actif: boolean;
}

export interface MedecinRequete {
  utilisateurId: string | null;
  nom: string;
  prenom: string;
  email: string;
  telephone: string | null;
  specialiteId: number;
  adresseCabinet: string | null;
  ville: string;
  tarifConsultation: number | null;
  dureeConsultationMinutes: number;
  biographie: string | null;
}

export interface Creneau {
  id: number;
  medecinId: number;
  /** aaaa-mm-jj */
  date: string;
  /** hh:mm:ss */
  heureDebut: string;
  heureFin: string;
  statut: Statut;
  /** Visibles du médecin propriétaire et de l'administrateur seulement. */
  rendezVousId: number | null;
  motif: string | null;
}

export interface CreneauRequete {
  date: string;
  heureDebut: string;
  heureFin: string;
  motif: string | null;
}

export interface LotRequete {
  du: string;
  au: string;
  heureDebut: string;
  heureFin: string;
  dureeMinutes: number | null;
  joursSemaine: string[];
}

export interface Page<T> {
  content: T[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}
