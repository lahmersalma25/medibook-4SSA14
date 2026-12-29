import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CONFIG } from '../core/config';
import {
  Consultation, ConsultationRequete, Dossier, DossierModification, DossierRequete, SuiviRendezVous,
} from './dossier.models';

/** Appels REST vers dossiers-patients-service via la Gateway. Aucune suppression de dossier. */
@Injectable({ providedIn: 'root' })
export class DossiersApiService {
  private readonly http = inject(HttpClient);
  private readonly dossiers = `${CONFIG.gatewayUrl}/api/dossiers-patients`;
  private readonly consultations = `${CONFIG.gatewayUrl}/api/consultations`;

  lister(): Observable<Dossier[]> {
    return this.http.get<Dossier[]>(this.dossiers);
  }

  parId(id: number): Observable<Dossier> {
    return this.http.get<Dossier>(`${this.dossiers}/${id}`);
  }

  parPatient(patientId: number): Observable<Dossier> {
    return this.http.get<Dossier>(`${this.dossiers}/patient/${patientId}`);
  }

  creer(dossier: DossierRequete): Observable<Dossier> {
    return this.http.post<Dossier>(this.dossiers, dossier);
  }

  modifier(id: number, changements: DossierModification): Observable<Dossier> {
    return this.http.patch<Dossier>(`${this.dossiers}/${id}`, changements);
  }

  consultationsDuDossier(id: number): Observable<Consultation[]> {
    return this.http.get<Consultation[]>(`${this.dossiers}/${id}/consultations`);
  }

  ajouterConsultation(dossierId: number, c: ConsultationRequete): Observable<Consultation> {
    return this.http.post<Consultation>(`${this.dossiers}/${dossierId}/consultations`, c);
  }

  modifierConsultation(id: number, c: ConsultationRequete): Observable<Consultation> {
    return this.http.put<Consultation>(`${this.consultations}/${id}`, c);
  }

  suivisRendezVous(dossierId: number): Observable<SuiviRendezVous[]> {
    return this.http.get<SuiviRendezVous[]>(`${this.dossiers}/${dossierId}/suivis-rendez-vous`);
  }
}
