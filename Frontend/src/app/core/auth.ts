import { HttpInterceptorFn } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import Keycloak from 'keycloak-js';
import { from, switchMap } from 'rxjs';
import { CONFIG } from './config';
import { Medecin, Role } from './modeles';

interface Jeton {
  sub?: string;
  preferred_username?: string;
  name?: string;
  realm_access?: { roles: string[] };
  /** Identifiant dans utilisateurs-service (attribut Keycloak), utilisé comme patientId. */
  utilisateur_id?: number;
}

/** Connexion Keycloak : Authorization Code + PKCE. Les jetons restent en mémoire, jamais dans localStorage. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = new Keycloak(CONFIG.keycloak);
  private readonly jeton = signal<Jeton | null>(null);

  /** Keycloak est injoignable : l'accueil explique quoi faire au lieu d'ouvrir une page d'erreur. */
  readonly indisponible = signal(false);
  readonly connecte = computed(() => this.jeton() !== null);
  readonly nom = computed(() => this.jeton()?.name || this.jeton()?.preferred_username || '');
  readonly sub = computed(() => this.jeton()?.sub ?? null);
  readonly utilisateurId = computed(() => this.jeton()?.utilisateur_id ?? null);
  readonly role = computed<Role | null>(() => {
    const roles = this.jeton()?.realm_access?.roles ?? [];
    return (['ADMIN', 'MEDECIN', 'PATIENT'] as const).find((r) => roles.includes(r)) ?? null;
  });
  readonly admin = computed(() => this.role() === 'ADMIN');

  async initialiser(): Promise<void> {
    this.keycloak.onAuthLogout = () => this.jeton.set(null);
    try {
      await this.keycloak.init({ pkceMethod: 'S256', checkLoginIframe: false });
    } catch {
      this.indisponible.set(true);
    }
    this.synchroniser();
  }

  async connexion(retour = '/medecins'): Promise<void> {
    const { url, realm } = CONFIG.keycloak;
    try {
      const r = await fetch(`${url}/realms/${realm}/.well-known/openid-configuration`);
      if (!r.ok) throw new Error(String(r.status));
    } catch {
      this.indisponible.set(true);
      return;
    }
    this.indisponible.set(false);
    await this.keycloak.login({ redirectUri: location.origin + retour, locale: 'fr' });
  }

  deconnexion(): Promise<void> {
    return this.keycloak.logout({ redirectUri: location.origin + '/' });
  }

  /** Jeton valide au moins 30 s, rafraîchi si besoin. */
  async token(): Promise<string | undefined> {
    if (!this.keycloak.authenticated) return undefined;
    try {
      await this.keycloak.updateToken(30);
    } catch {
      this.keycloak.clearToken();
    }
    this.synchroniser();
    return this.keycloak.token;
  }

  /** Même règle que le microservice, qui reste seul juge : l'admin, ou le médecin propriétaire du profil. */
  peutGerer(m: Medecin): boolean {
    return this.admin() || (this.role() === 'MEDECIN' && !!this.sub() && m.utilisateurId === this.sub());
  }

  private synchroniser(): void {
    this.jeton.set(this.keycloak.authenticated ? (this.keycloak.tokenParsed as Jeton) : null);
  }
}

/** N'ajoute le jeton qu'aux appels vers la Gateway, pour ne pas le divulguer ailleurs. */
export const jetonInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(CONFIG.gatewayUrl + '/')) return next(req);
  return from(inject(AuthService).token()).pipe(
    switchMap((t) => next(t ? req.clone({ setHeaders: { Authorization: `Bearer ${t}` } }) : req)),
  );
};

/** Connexion obligatoire, puis rôle si la route en déclare (data.roles). */
export const accesGuard: CanActivateFn = async (route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.connecte()) {
    await auth.connexion(state.url);
    return router.parseUrl('/');
  }
  const roles = route.data['roles'] as Role[] | undefined;
  return !roles || roles.includes(auth.role()!) || router.parseUrl('/medecins');
};

/** Page réservée aux visiteurs : une fois connecté, retour à l'accueil. */
export const visiteurGuard: CanActivateFn = () => !inject(AuthService).connecte() || inject(Router).parseUrl('/');
