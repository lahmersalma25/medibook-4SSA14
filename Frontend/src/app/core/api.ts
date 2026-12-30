import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CONFIG } from './config';
import { Creneau, CreneauRequete, LotRequete, Medecin, MedecinRequete, Page, Specialite, Statut } from './modeles';

export interface FiltreMedecins {
  nom?: string;
  specialiteId?: string;
  ville?: string;
  disponibleLe?: string;
  inclureInactifs?: boolean;
  page?: number;
  size?: number;
}

/** Toutes les opérations du microservice Médecins et Disponibilités utilisées par le front. */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly base = CONFIG.gatewayUrl + '/api';

  medecins(filtre: FiltreMedecins): Observable<Page<Medecin>> {
    let params = new HttpParams();
    for (const [cle, valeur] of Object.entries(filtre)) {
      if (valeur !== undefined && valeur !== '' && valeur !== false) params = params.set(cle, valeur);
    }
    return this.http.get<Page<Medecin>>(`${this.base}/medecins`, { params });
  }
  medecin(id: number): Observable<Medecin> {
    return this.http.get<Medecin>(`${this.base}/medecins/${id}`);
  }
  monProfil(): Observable<Medecin> {
    return this.http.get<Medecin>(`${this.base}/medecins/moi`);
  }
  enregistrerMedecin(id: number | null, req: MedecinRequete): Observable<Medecin> {
    return id === null
      ? this.http.post<Medecin>(`${this.base}/medecins`, req)
      : this.http.put<Medecin>(`${this.base}/medecins/${id}`, req);
  }
  activer(id: number, actif: boolean): Observable<Medecin> {
    return this.http.patch<Medecin>(`${this.base}/medecins/${id}/statut`, { actif });
  }
  supprimerMedecin(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/medecins/${id}`);
  }

  creneaux(medecinId: number, du: string, au: string): Observable<Creneau[]> {
    return this.http.get<Creneau[]>(`${this.base}/medecins/${medecinId}/disponibilites`, { params: { du, au } });
  }
  ajouterCreneau(medecinId: number, req: CreneauRequete): Observable<Creneau> {
    return this.http.post<Creneau>(`${this.base}/medecins/${medecinId}/disponibilites`, req);
  }
  genererPlanning(medecinId: number, req: LotRequete): Observable<Creneau[]> {
    return this.http.post<Creneau[]>(`${this.base}/medecins/${medecinId}/disponibilites/lot`, req);
  }
  modifierCreneau(id: number, req: CreneauRequete): Observable<Creneau> {
    return this.http.put<Creneau>(`${this.base}/disponibilites/${id}`, req);
  }
  changerStatut(id: number, statut: Statut, motif: string | null = null): Observable<Creneau> {
    return this.http.patch<Creneau>(`${this.base}/disponibilites/${id}/statut`, { statut, motif });
  }
  supprimerCreneau(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/disponibilites/${id}`);
  }

  specialites(): Observable<Specialite[]> {
    return this.http.get<Specialite[]>(`${this.base}/specialites`);
  }
  enregistrerSpecialite(id: number | null, req: { libelle: string; description: string | null }): Observable<Specialite> {
    return id === null
      ? this.http.post<Specialite>(`${this.base}/specialites`, req)
      : this.http.put<Specialite>(`${this.base}/specialites/${id}`, req);
  }
  supprimerSpecialite(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/specialites/${id}`);
  }
}
