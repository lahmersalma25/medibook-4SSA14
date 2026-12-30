import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CONFIG } from '../core/config';
import { Page } from '../core/modeles';

export type StatutRendezVous = 'EN_ATTENTE' | 'CONFIRME' | 'REFUSE' | 'ANNULE' | 'TERMINE';

export interface RendezVous {
  id: number;
  patientId: number;
  patientNom: string | null;
  medecinId: number;
  disponibiliteId: number;
  /** aaaa-mm-jj */
  date: string;
  /** hh:mm:ss */
  heureDebut: string;
  heureFin: string;
  motif: string;
  statut: StatutRendezVous;
}

export interface FiltreRendezVous {
  statut: StatutRendezVous | '';
  du?: string;
  au?: string;
  page: number;
}

export const LIBELLES_STATUTS: Record<StatutRendezVous, string> = {
  EN_ATTENTE: 'En attente', CONFIRME: 'Confirmé', REFUSE: 'Refusé', ANNULE: 'Annulé', TERMINE: 'Terminé',
};

/** Opérations du microservice Rendez-vous ; c'est lui qui limite la liste au patient ou au médecin connecté. */
@Injectable({ providedIn: 'root' })
export class RendezVousApiService {
  private readonly http = inject(HttpClient);
  private readonly base = CONFIG.gatewayUrl + '/api/rendezvous';

  lister(filtre: FiltreRendezVous): Observable<Page<RendezVous>> {
    let params = new HttpParams();
    for (const [cle, valeur] of Object.entries(filtre)) {
      if (valeur !== undefined && valeur !== '') params = params.set(cle, valeur);
    }
    return this.http.get<Page<RendezVous>>(this.base, { params });
  }
  reserver(disponibiliteId: number, motif: string): Observable<RendezVous> {
    return this.http.post<RendezVous>(this.base, { disponibiliteId, motif });
  }
  changerStatut(id: number, statut: StatutRendezVous): Observable<RendezVous> {
    return this.http.patch<RendezVous>(`${this.base}/${id}/statut`, { statut });
  }
}
