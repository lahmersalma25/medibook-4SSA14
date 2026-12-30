import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { CONFIG } from '../core/config';

export interface Praticien { id: string; nom: string; specialite: string | null }
export interface Jour { jour: string; maintenus: number; perdus: number }
export interface Affluence { jourSemaine: number; heure: number; demandes: number }
export interface ActiviteMedecin { praticien: Praticien; rendezVous: number; termines: number; perdus: number; tauxAnnulation: number }
export interface Recommandation {
  priorite: 'HAUTE' | 'MOYENNE' | 'INFORMATION';
  constat: string;
  conseil: string;
  praticien: { nom: string } | null;
}
export interface TableauDeBord {
  totaux: { rendezVous: number; enAttente: number; termines: number; consultations: number; tauxAnnulation: number };
  parJour: Jour[];
  /** Absent pour un médecin : le champ n'est pas demandé au serveur. */
  parMedecin?: ActiviteMedecin[];
  affluence: Affluence[];
  recommandations: Recommandation[];
}

interface ReponseGraphQL<T> { data?: T | null; errors?: { message: string }[] }

/** Une seule requête pour toute la page : la réponse a exactement la forme demandée ici. */
const TABLEAU = `query Tableau($du: Date, $au: Date, $medecinId: ID, $admin: Boolean!) {
  tableauDeBord(du: $du, au: $au, medecinId: $medecinId) {
    totaux { rendezVous enAttente termines consultations tauxAnnulation }
    parJour { jour maintenus perdus }
    parMedecin @include(if: $admin) { praticien { id nom specialite } rendezVous termines perdus tauxAnnulation }
    affluence { jourSemaine heure demandes }
    recommandations { priorite constat conseil praticien { nom } }
  }
}`;

@Injectable({ providedIn: 'root' })
export class StatistiquesApiService {
  private readonly http = inject(HttpClient);
  private readonly url = CONFIG.gatewayUrl + '/api/analytique/graphql';

  tableauDeBord(variables: { du: string; au: string; medecinId: string | null; admin: boolean }): Observable<TableauDeBord> {
    return this.executer<{ tableauDeBord: TableauDeBord }>(TABLEAU, variables).pipe(map((d) => d.tableauDeBord));
  }
  reprendreHistorique(): Observable<number> {
    return this.executer<{ reprendreHistorique: { rendezVous: number } }>('mutation { reprendreHistorique { rendezVous } }').pipe(
      map((d) => d.reprendreHistorique.rendezVous));
  }

  /** GraphQL répond 200 même en cas d'erreur métier : elle se trouve dans « errors ». */
  private executer<T>(query: string, variables: object = {}): Observable<T> {
    return this.http.post<ReponseGraphQL<T>>(this.url, { query, variables }).pipe(
      map((r) => {
        if (r.errors?.length || !r.data) throw new Error(r.errors?.[0]?.message ?? 'Réponse vide du service Analytique');
        return r.data;
      }));
  }
}
