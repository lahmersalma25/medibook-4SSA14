import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { EMPTY, Observable, expand, reduce } from 'rxjs';
import { CONFIG } from '../core/config';
import { RendezVous, StatutRdv } from './rendezvous.models';

const TAILLE = 100;

/** Appels à rendezvous-service, toujours par la Gateway. */
@Injectable({ providedIn: 'root' })
export class RendezVousApiService {
  private readonly http = inject(HttpClient);
  private readonly base = CONFIG.gatewayUrl + '/api/rendezvous';

  /** Le service ne renvoie que les rendez-vous de la personne connectée (tous pour l'administrateur). */
  lister(): Observable<RendezVous[]> {
    let page = 0;
    const lire = (n: number) => this.http.get<RendezVous[]>(this.base, { params: { page: n, taille: TAILLE } });
    return lire(0).pipe(
      expand((l) => (l.length === TAILLE ? lire(++page) : EMPTY)),
      reduce((tous, l) => [...tous, ...l], [] as RendezVous[]),
    );
  }
  reserver(disponibiliteId: number, motif: string): Observable<RendezVous> {
    return this.http.post<RendezVous>(this.base, { disponibiliteId, motif });
  }
  modifierMotif(r: RendezVous, motif: string): Observable<RendezVous> {
    return this.http.put<RendezVous>(`${this.base}/${r.id}`, { motif, version: r.version });
  }
  changerStatut(id: number, statut: StatutRdv): Observable<RendezVous> {
    return this.http.patch<RendezVous>(`${this.base}/${id}/statut`, { statut });
  }
  supprimer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
