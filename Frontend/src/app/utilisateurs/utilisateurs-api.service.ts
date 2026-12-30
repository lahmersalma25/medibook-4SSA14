import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CONFIG } from '../core/config';
import { Page, Role } from '../core/modeles';
import { CreationRequete, FiltreUtilisateurs, InscriptionRequete, ProfilRequete, Utilisateur } from './utilisateur.models';

/** Appels REST vers utilisateurs-service via la Gateway. */
@Injectable({ providedIn: 'root' })
export class UtilisateursApiService {
  private readonly http = inject(HttpClient);
  private readonly comptes = `${CONFIG.gatewayUrl}/api/utilisateurs`;

  /** Publique : le service donne toujours le rôle PATIENT. */
  inscrire(req: InscriptionRequete): Observable<Utilisateur> {
    return this.http.post<Utilisateur>(`${CONFIG.gatewayUrl}/api/auth/inscription`, req);
  }

  rechercher(filtre: FiltreUtilisateurs): Observable<Page<Utilisateur>> {
    let params = new HttpParams().set('page', filtre.page).set('size', 10).set('sort', 'nom');
    if (filtre.recherche.trim()) params = params.set('recherche', filtre.recherche.trim());
    if (filtre.role) params = params.set('role', filtre.role);
    if (filtre.actif) params = params.set('actif', filtre.actif);
    return this.http.get<Page<Utilisateur>>(this.comptes, { params });
  }

  creer(req: CreationRequete): Observable<Utilisateur> {
    return this.http.post<Utilisateur>(this.comptes, req);
  }

  modifier(id: number, req: ProfilRequete): Observable<Utilisateur> {
    return this.http.put<Utilisateur>(`${this.comptes}/${id}`, req);
  }

  changerRole(id: number, role: Role): Observable<Utilisateur> {
    return this.http.patch<Utilisateur>(`${this.comptes}/${id}/role`, { role });
  }

  changerStatut(id: number, actif: boolean): Observable<Utilisateur> {
    return this.http.patch<Utilisateur>(`${this.comptes}/${id}/statut`, { actif });
  }

  supprimer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.comptes}/${id}`);
  }
}
