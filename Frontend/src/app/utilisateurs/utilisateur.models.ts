import { AbstractControl, ValidationErrors } from '@angular/forms';
import { Role } from '../core/modeles';

export interface Utilisateur {
  /** Numéro MediBook, utilisé comme patientId. */
  id: number;
  /** Identifiant Keycloak, qui relie un médecin à sa fiche. */
  keycloakId: string;
  nom: string;
  prenom: string;
  email: string;
  telephone: string | null;
  role: Role;
  actif: boolean;
  dateCreation: string;
}

export interface ProfilRequete {
  nom: string;
  prenom: string;
  telephone: string | null;
}

export interface InscriptionRequete extends ProfilRequete {
  email: string;
  motDePasse: string;
}

export interface CreationRequete extends InscriptionRequete {
  role: Role;
}

export interface FiltreUtilisateurs {
  recherche: string;
  role: Role | '';
  actif: '' | 'true' | 'false';
  page: number;
}

export const LIBELLES_ROLES: Record<Role, string> = {
  PATIENT: 'Patient', MEDECIN: 'Médecin', ADMIN: 'Administrateur',
};

/** Le service attend les chiffres sans espace, ou null si le champ est vide. */
export function telephoneOuNull(saisie: string): string | null {
  return saisie.replace(/\s/g, '') || null;
}

/** Même règle que le microservice, les espaces de présentation en plus. */
export function telephoneValide(c: AbstractControl<string>): ValidationErrors | null {
  const numero = telephoneOuNull(c.value);
  return numero === null || /^\+?[0-9]{8,15}$/.test(numero) ? null : { telephone: true };
}
