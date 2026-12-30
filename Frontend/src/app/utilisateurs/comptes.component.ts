import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { EMPTY, Observable, Subject, catchError, debounce, switchMap, timer } from 'rxjs';
import { AuthService } from '../core/auth';
import { messageErreur } from '../core/erreurs';
import { Page, Role } from '../core/modeles';
import { ChargementComponent } from '../shared/chargement.component';
import { ConfirmationService } from '../shared/confirmation.service';
import { ModaleComponent } from '../shared/modale.component';
import { NotificationService } from '../shared/notification.service';
import { FiltreUtilisateurs, LIBELLES_ROLES, Utilisateur, telephoneOuNull, telephoneValide } from './utilisateur.models';
import { UtilisateursApiService } from './utilisateurs-api.service';

/** Vue ADMIN : recherche, création, modification, rôle, activation et suppression des comptes. */
@Component({
  selector: 'app-comptes',
  imports: [ReactiveFormsModule, FormsModule, DatePipe, ChargementComponent, ModaleComponent],
  template: `
    <div class="bandeau d-flex flex-wrap align-items-center justify-content-between gap-3 mb-4">
      <div>
        <h1 class="h3 mb-1"><i class="bi bi-people me-2"></i>Comptes</h1>
        <div class="sous-titre">Patients, médecins et administrateurs de MediBook</div>
      </div>
      <button type="button" class="btn btn-light" (click)="editer(null)"><i class="bi bi-person-plus me-1"></i>Créer un compte</button>
    </div>

    <div class="card border-0 shadow-sm">
      <div class="card-header bg-transparent border-0 pt-3">
        <div class="row g-2">
          <div class="col-md-6">
            <div class="input-group">
              <span class="input-group-text"><i class="bi bi-search"></i></span>
              <input class="form-control" type="search" aria-label="Rechercher un compte" placeholder="Nom, prénom ou e-mail"
                     [ngModel]="filtre().recherche" (ngModelChange)="filtrer({ recherche: $event }, 300)" />
            </div>
          </div>
          <div class="col-6 col-md-3">
            <select class="form-select" aria-label="Filtrer par rôle" [ngModel]="filtre().role" (ngModelChange)="filtrer({ role: $event })">
              <option value="">Tous les rôles</option>
              @for (r of roles; track r) { <option [value]="r">{{ libelles[r] }}</option> }
            </select>
          </div>
          <div class="col-6 col-md-3">
            <select class="form-select" aria-label="Filtrer par statut" [ngModel]="filtre().actif" (ngModelChange)="filtrer({ actif: $event })">
              <option value="">Tous les statuts</option>
              <option value="true">Actifs</option>
              <option value="false">Désactivés</option>
            </select>
          </div>
        </div>
      </div>
      <div class="card-body pt-2">
        @if (erreur(); as e) {
          <div class="alert alert-danger d-flex flex-wrap justify-content-between align-items-center gap-2 mb-0" role="alert">
            {{ e }} <button type="button" class="btn btn-sm btn-outline-danger" (click)="charger()">Réessayer</button>
          </div>
        } @else if (page(); as p) {
          <div class="table-responsive">
            <table class="table table-hover align-middle mb-0">
              <thead><tr><th>N°</th><th>Utilisateur</th><th>Rôle</th><th>Statut</th><th>Créé le</th><th class="text-end">Actions</th></tr></thead>
              <tbody>
                @for (u of p.content; track u.id) {
                  <tr [class.opacity-75]="occupe() === u.id">
                    <td class="text-secondary">{{ u.id }}</td>
                    <td>
                      <div class="fw-semibold">{{ u.prenom }} {{ u.nom }} @if (estMoi(u)) { <span class="badge text-bg-info ms-1">Vous</span> }</div>
                      <div class="small text-secondary">{{ u.email }}</div>
                      @if (u.telephone) { <div class="small text-secondary">{{ u.telephone }}</div> }
                    </td>
                    <td>
                      @if (estMoi(u)) { {{ libelles[u.role] }} }
                      @else {
                        <select #choix class="form-select form-select-sm" style="min-width: 9rem" [attr.aria-label]="'Rôle de ' + u.prenom + ' ' + u.nom"
                                [disabled]="occupe() === u.id" (change)="changerRole(u, choix)">
                          @for (r of roles; track r) { <option [value]="r" [selected]="r === u.role">{{ libelles[r] }}</option> }
                        </select>
                      }
                    </td>
                    <td><span class="badge" [class]="u.actif ? 'text-bg-success' : 'text-bg-secondary'">{{ u.actif ? 'Actif' : 'Désactivé' }}</span></td>
                    <td class="text-nowrap">{{ u.dateCreation | date: 'dd/MM/yyyy' }}</td>
                    <td class="text-end text-nowrap">
                      @if (u.role === 'MEDECIN') {
                        <button type="button" class="btn btn-sm btn-outline-secondary me-1" title="Copier l'identifiant Keycloak, à coller dans la fiche du médecin"
                                [attr.aria-label]="'Copier l\\'identifiant Keycloak de ' + u.prenom + ' ' + u.nom" (click)="copier(u)"><i class="bi bi-clipboard"></i></button>
                      }
                      <button type="button" class="btn btn-sm btn-outline-primary me-1" title="Modifier" [attr.aria-label]="'Modifier ' + u.prenom + ' ' + u.nom"
                              (click)="editer(u)"><i class="bi bi-pencil"></i></button>
                      @if (!estMoi(u)) {
                        <button type="button" class="btn btn-sm btn-outline-secondary me-1" [disabled]="occupe() === u.id" (click)="basculer(u)">{{ u.actif ? 'Désactiver' : 'Activer' }}</button>
                        <button type="button" class="btn btn-sm btn-outline-danger" title="Supprimer" [attr.aria-label]="'Supprimer ' + u.prenom + ' ' + u.nom"
                                [disabled]="occupe() === u.id" (click)="supprimer(u)"><i class="bi bi-trash"></i></button>
                      }
                    </td>
                  </tr>
                } @empty {
                  <tr><td colspan="6" class="text-center text-secondary py-5"><i class="bi bi-inbox fs-2 d-block mb-2"></i>Aucun compte ne correspond à ces filtres.</td></tr>
                }
              </tbody>
            </table>
          </div>
          <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
            <span class="small text-secondary" role="status">{{ p.page.totalElements }} {{ p.page.totalElements > 1 ? 'comptes' : 'compte' }}
              @if (p.page.totalPages > 1) { , page {{ p.page.number + 1 }} sur {{ p.page.totalPages }} }</span>
            @if (p.page.totalPages > 1) {
              <div class="btn-group btn-group-sm">
                <button type="button" class="btn btn-outline-primary" [disabled]="p.page.number === 0" (click)="filtrer({ page: p.page.number - 1 })"><i class="bi bi-chevron-left"></i> Précédent</button>
                <button type="button" class="btn btn-outline-primary" [disabled]="p.page.number + 1 >= p.page.totalPages" (click)="filtrer({ page: p.page.number + 1 })">Suivant <i class="bi bi-chevron-right"></i></button>
              </div>
            }
          </div>
        } @else { <app-chargement texte="Chargement des comptes…" /> }
      </div>
    </div>

    <app-modale [ouverte]="fenetre()" [titre]="choisi() ? 'Modifier le profil' : 'Créer un compte'" icone="bi-person" (fermer)="fenetre.set(false)">
      <form [formGroup]="form" (ngSubmit)="enregistrer()" novalidate>
        <div class="row g-3">
          <div class="col-md-6">
            <label class="form-label" for="c-prenom">Prénom <span class="text-danger">*</span></label>
            <input id="c-prenom" class="form-control" formControlName="prenom" [class.is-invalid]="invalide('prenom')" />
          </div>
          <div class="col-md-6">
            <label class="form-label" for="c-nom">Nom <span class="text-danger">*</span></label>
            <input id="c-nom" class="form-control" formControlName="nom" [class.is-invalid]="invalide('nom')" />
          </div>
          <div class="col-md-6">
            <label class="form-label" for="c-email">E-mail <span class="text-danger">*</span></label>
            <input id="c-email" class="form-control" type="email" formControlName="email" [class.is-invalid]="invalide('email')" />
          </div>
          <div class="col-md-6">
            <label class="form-label" for="c-telephone">Téléphone</label>
            <input id="c-telephone" class="form-control" type="tel" placeholder="+216 98 123 456" formControlName="telephone" [class.is-invalid]="invalide('telephone')" />
            <div class="invalid-feedback">Entre 8 et 15 chiffres.</div>
          </div>
          @if (!choisi()) {
            <div class="col-md-6">
              <label class="form-label" for="c-mdp">Mot de passe <span class="text-danger">*</span></label>
              <input id="c-mdp" class="form-control" type="password" autocomplete="new-password" formControlName="motDePasse" [class.is-invalid]="invalide('motDePasse')" aria-describedby="c-mdp-aide" />
              <div id="c-mdp-aide" class="form-text">8 caractères au moins.</div>
            </div>
            <div class="col-md-6">
              <label class="form-label" for="c-role">Rôle</label>
              <select id="c-role" class="form-select" formControlName="role">
                @for (r of roles; track r) { <option [value]="r">{{ libelles[r] }}</option> }
              </select>
            </div>
          }
        </div>
        @if (erreurForm(); as e) { <div class="alert alert-danger py-2 mt-3 mb-0" role="alert">{{ e }}</div> }
        <div class="d-flex justify-content-end gap-2 mt-4">
          <button type="button" class="btn btn-outline-secondary" (click)="fenetre.set(false)">Annuler</button>
          <button type="submit" class="btn btn-primary" [disabled]="enCours()">{{ choisi() ? 'Enregistrer' : 'Créer le compte' }}</button>
        </div>
      </form>
    </app-modale>
  `,
})
export class ComptesComponent {
  private readonly api = inject(UtilisateursApiService);
  private readonly auth = inject(AuthService);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notif = inject(NotificationService);

  protected readonly roles: Role[] = ['PATIENT', 'MEDECIN', 'ADMIN'];
  protected readonly libelles = LIBELLES_ROLES;
  protected readonly filtre = signal<FiltreUtilisateurs>({ recherche: '', role: '', actif: '', page: 0 });
  protected readonly page = signal<Page<Utilisateur> | null>(null);
  protected readonly erreur = signal('');
  protected readonly erreurForm = signal('');
  protected readonly fenetre = signal(false);
  protected readonly choisi = signal<Utilisateur | null>(null);
  protected readonly enCours = signal(false);
  /** Compte dont une action est en cours. */
  protected readonly occupe = signal<number | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    prenom: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(80)]],
    nom: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(80)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(160)]],
    telephone: ['', telephoneValide],
    motDePasse: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(100)]],
    role: 'PATIENT' as Role,
  });
  private readonly demandes = new Subject<number>();

  constructor() {
    // switchMap : une réponse en retard ne remplace jamais une recherche plus récente.
    this.demandes.pipe(
      debounce((attente) => timer(attente)),
      switchMap(() => this.api.rechercher(this.filtre()).pipe(
        catchError((e) => { this.erreur.set(messageErreur(e)); return EMPTY; }))),
      takeUntilDestroyed(),
    ).subscribe((p) => {
      // La dernière ligne de la dernière page vient d'être supprimée : revenir à la page précédente.
      if (!p.content.length && p.page.number > 0) return this.filtrer({ page: Math.max(0, p.page.totalPages - 1) });
      this.erreur.set('');
      this.page.set(p);
    });
    this.charger();
  }

  charger(attente = 0): void {
    this.demandes.next(attente);
  }

  filtrer(changement: Partial<FiltreUtilisateurs>, attente = 0): void {
    this.filtre.update((f) => ({ ...f, page: 0, ...changement }));
    this.charger(attente);
  }

  protected estMoi(u: Utilisateur): boolean {
    return u.keycloakId === this.auth.sub();
  }

  protected invalide(champ: string): boolean {
    const c = this.form.get(champ)!;
    return c.invalid && c.touched;
  }

  protected editer(u: Utilisateur | null): void {
    this.form.enable();
    this.form.reset({ prenom: u?.prenom ?? '', nom: u?.nom ?? '', email: u?.email ?? '', telephone: u?.telephone ?? '' });
    if (u) { // l'e-mail est l'identifiant de connexion ; le rôle se change dans la liste
      this.form.controls.email.disable();
      this.form.controls.motDePasse.disable();
      this.form.controls.role.disable();
    }
    this.erreurForm.set('');
    this.choisi.set(u);
    this.fenetre.set(true);
  }

  protected enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return this.erreurForm.set('Complétez les champs signalés en rouge.');
    }
    const v = this.form.getRawValue();
    const profil = { nom: v.nom.trim(), prenom: v.prenom.trim(), telephone: telephoneOuNull(v.telephone) };
    const u = this.choisi();
    this.enCours.set(true);
    (u ? this.api.modifier(u.id, profil) : this.api.creer({ ...profil, email: v.email, motDePasse: v.motDePasse, role: v.role })).subscribe({
      next: (r) => {
        this.enCours.set(false);
        this.fenetre.set(false);
        this.notif.succes(u ? 'Profil modifié.' : `Compte n° ${r.id} créé pour ${r.prenom} ${r.nom}.`);
        this.charger();
      },
      error: (e) => { this.enCours.set(false); this.erreurForm.set(messageErreur(e)); },
    });
  }

  protected async changerRole(u: Utilisateur, choix: HTMLSelectElement): Promise<void> {
    const role = choix.value as Role;
    const ok = await this.confirmation.demander({
      titre: 'Changer le rôle ?', libelleOk: 'Changer le rôle',
      message: `${u.prenom} ${u.nom} deviendra ${LIBELLES_ROLES[role].toLowerCase()} et devra se reconnecter.`,
    });
    choix.value = u.role; // la liste rechargée affichera le nouveau rôle s'il est accepté
    if (ok) this.agir(u, this.api.changerRole(u.id, role), 'Rôle modifié.');
  }

  protected async basculer(u: Utilisateur): Promise<void> {
    const ok = !u.actif || await this.confirmation.demander({
      titre: 'Désactiver ce compte ?', libelleOk: 'Désactiver', variante: 'warning',
      message: `${u.prenom} ${u.nom} sera déconnecté et ne pourra plus se connecter. Vous pourrez réactiver le compte.`,
    });
    if (ok) this.agir(u, this.api.changerStatut(u.id, !u.actif), u.actif ? 'Compte désactivé.' : 'Compte activé.');
  }

  protected async supprimer(u: Utilisateur): Promise<void> {
    const ok = await this.confirmation.demander({
      titre: 'Supprimer ce compte ?', libelleOk: 'Supprimer', variante: 'danger',
      message: `Le compte de ${u.prenom} ${u.nom} sera supprimé définitivement.`,
    });
    if (ok) this.agir(u, this.api.supprimer(u.id), 'Compte supprimé.');
  }

  protected async copier(u: Utilisateur): Promise<void> {
    try {
      await navigator.clipboard.writeText(u.keycloakId);
      this.notif.succes('Identifiant Keycloak copié. Collez-le dans la fiche du médecin.');
    } catch {
      this.notif.info(`Identifiant Keycloak : ${u.keycloakId}`);
    }
  }

  private agir(u: Utilisateur, action: Observable<unknown>, message: string): void {
    this.occupe.set(u.id);
    action.subscribe({
      next: () => { this.occupe.set(null); this.notif.succes(message); this.charger(); },
      error: (e) => { this.occupe.set(null); this.notif.erreur(messageErreur(e)); },
    });
  }
}
