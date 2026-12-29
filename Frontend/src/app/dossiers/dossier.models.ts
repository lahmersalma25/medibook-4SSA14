/** Contrats du dossiers-patients-service (voir Swagger : /swagger-ui.html). */
export interface Consultation {
  id: number;
  dossierPatientId: number;
  medecinId: number;
  rendezVousId: number | null;
  dateConsultation: string;
  motif: string | null;
  diagnostic: string | null;
  traitement: string | null;
  observations: string | null;
}

export interface Dossier {
  id: number;
  patientId: number;
  groupeSanguin: string | null;
  allergies: string | null;
  antecedentsMedicaux: string | null;
  dateCreation: string;
  dateModification: string;
  consultations?: Consultation[];
}

export interface DossierRequete {
  patientId: number;
  groupeSanguin?: string | null;
  allergies?: string | null;
  antecedentsMedicaux?: string | null;
}

export type DossierModification = Omit<DossierRequete, 'patientId'>;

export interface ConsultationRequete {
  medecinId: number;
  rendezVousId?: number | null;
  dateConsultation: string;
  motif?: string | null;
  diagnostic?: string | null;
  traitement?: string | null;
  observations?: string | null;
}

export interface SuiviRendezVous {
  id: number;
  rendezVousId: number;
  patientId: number;
  medecinId: number;
  dossierPatientId: number | null;
  dateRendezVous: string;
  statut: 'A_DOCUMENTER' | 'DOCUMENTE' | 'DOSSIER_ABSENT';
  dateReception: string;
}

export const GROUPES_SANGUINS = ['A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'];
