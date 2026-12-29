import { HttpErrorResponse } from '@angular/common/http';

/** Traduit une réponse Problem Details (RFC 9457) de la Gateway ou du microservice en phrase affichable. */
export function messageErreur(e: unknown): string {
  if (!(e instanceof HttpErrorResponse)) return 'Une erreur inattendue est survenue.';
  if (e.status === 0) {
    return "La Gateway ne répond pas (localhost:8085). Vérifiez qu'elle est démarrée, puis réessayez.";
  }
  const corps = e.error as { detail?: string; erreurs?: Record<string, string> } | null;
  if (corps?.erreurs) {
    return Object.entries(corps.erreurs).map(([champ, m]) => `${champ} : ${m}`).join(' ; ');
  }
  if (e.status === 401) return 'Votre session a expiré. Reconnectez-vous.';
  if (e.status === 429) return 'Trop de requêtes en peu de temps. Patientez quelques secondes.';
  if (corps?.detail) return corps.detail;
  if (e.status === 403) return "Votre rôle ne permet pas cette action.";
  if (e.status === 503) return 'Le service Médecins est indisponible pour le moment. Réessayez dans un instant.';
  return `La requête a échoué (code ${e.status}).`;
}
