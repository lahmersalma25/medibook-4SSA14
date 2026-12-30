import { DatePipe, DecimalPipe, NgTemplateOutlet } from '@angular/common';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { ApiService } from '../core/api';
import { AuthService } from '../core/auth';
import { ThemeService } from '../core/theme.service';
import { depuisIso, heure, isoLocal, lundiCourant, plusJours } from '../core/dates';
import { messageErreur } from '../core/erreurs';
import { Creneau, Medecin, Statut } from '../core/modeles';
import { RendezVousApiService } from '../rendezvous/rendezvous-api.service';
import { ChargementComponent } from '../shared/chargement.component';
import { Modale } from '../shared/modale';

type Fenetre = 'creneau' | 'ajout' | 'lot' | 'suppression' | 'reservation' | null;

const JOURS = [
  ['MONDAY', 'Lundi'], ['TUESDAY', 'Mardi'], ['WEDNESDAY', 'Mercredi'], ['THURSDAY', 'Jeudi'],
  ['FRIDAY', 'Vendredi'], ['SATURDAY', 'Samedi'], ['SUNDAY', 'Dimanche'],
] as const;

/** Profil et semaine d'un médecin : lecture pour tous, gestion pour le propriétaire et l'administrateur. */
@Component({
  selector: 'app-planning',
  imports: [ReactiveFormsModule, RouterLink, DatePipe, DecimalPipe, NgTemplateOutlet, ChargementComponent, Modale],
  host: { class: 'd-block', '[attr.data-bs-theme]': 'theme.theme()' },
  templateUrl: './planning.html',
})
export class Planning implements OnInit {
  /** Absent sur /planning : on charge alors le profil du médecin connecté. */
  readonly id = input<string>();

  private readonly api = inject(ApiService);
  private readonly rendezVous = inject(RendezVousApiService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);

  protected readonly heure = heure;
  protected readonly jours = JOURS;
  protected readonly libelles: Record<Statut, string> = { LIBRE: 'Libre', RESERVEE: 'Réservé', BLOQUEE: 'Bloqué' };
  protected readonly aujourdhui = isoLocal(new Date());

  protected readonly medecin = signal<Medecin | null>(null);
  protected readonly lundi = signal(lundiCourant());
  protected readonly creneaux = signal<Creneau[] | null>(null);
  protected readonly fenetre = signal<Fenetre>(null);
  protected readonly choisi = signal<Creneau | null>(null);
  protected readonly occupe = signal(false);
  protected readonly erreur = signal('');
  protected readonly erreurAction = signal('');
  protected readonly info = signal('');

  protected readonly gestion = computed(() => {
    const m = this.medecin();
    return m !== null && this.auth.peutGerer(m);
  });
  protected readonly semaine = computed(() =>
    JOURS.map((_, i) => plusJours(this.lundi(), i)).map((date) => ({
      date, jour: depuisIso(date), creneaux: (this.creneaux() ?? []).filter((c) => c.date === date),
    })),
  );
  protected readonly stats = computed(() => {
    const nombre = (s: Statut) => (this.creneaux() ?? []).filter((c) => c.statut === s).length;
    return [
      { libelle: 'Créneaux cette semaine', valeur: this.creneaux()?.length ?? 0, icone: 'bi-calendar-week', couleur: 'primary' },
      { libelle: 'Libres', valeur: nombre('LIBRE'), icone: 'bi-calendar-check', couleur: 'success' },
      { libelle: 'Réservés', valeur: nombre('RESERVEE'), icone: 'bi-person-check', couleur: 'warning' },
      { libelle: 'Bloqués', valeur: nombre('BLOQUEE'), icone: 'bi-slash-circle', couleur: 'danger' },
    ];
  });

  protected readonly formCreneau = this.fb.group({
    date: ['', Validators.required], heureDebut: ['', Validators.required], heureFin: ['', Validators.required], motif: '',
  });
  protected readonly formLot = this.fb.group({
    du: ['', Validators.required], au: ['', Validators.required],
    heureDebut: ['09:00', Validators.required], heureFin: ['12:00', Validators.required],
    dureeMinutes: [30, [Validators.required, Validators.min(5), Validators.max(240)]],
    jours: this.fb.array([true, true, true, true, true, false, false]),
  });

  protected readonly formReservation = this.fb.group({ motif: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(500)]] });

  /** Numéro de la dernière demande : une réponse en retard d'une autre semaine est ignorée. */
  private demande = 0;

  ngOnInit(): void {
    const id = this.id();
    (id ? this.api.medecin(Number(id)) : this.api.monProfil()).subscribe({
      next: (m) => { this.medecin.set(m); this.charger(); },
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }

  protected changerSemaine(n: number): void {
    this.lundi.set(n === 0 ? lundiCourant() : plusJours(this.lundi(), n * 7));
    this.info.set('');
    this.creneaux.set(null);
    this.charger();
  }

  protected ouvrirCreneau(c: Creneau): void {
    this.choisi.set(c);
    this.formCreneau.setValue({ date: c.date, heureDebut: heure(c.heureDebut), heureFin: heure(c.heureFin), motif: c.motif ?? '' });
    this.ouvrir('creneau');
  }
  protected peutReserver(c: Creneau): boolean {
    return this.auth.role() === 'PATIENT' && c.statut === 'LIBRE' && new Date(`${c.date}T${c.heureDebut}`) > new Date();
  }
  protected ouvrirReservation(c: Creneau): void {
    this.choisi.set(c);
    this.formReservation.reset();
    this.ouvrir('reservation');
  }
  protected reserver(): void {
    if (this.formReservation.invalid) return this.formReservation.markAllAsTouched();
    this.executer(this.rendezVous.reserver(this.choisi()!.id, this.formReservation.getRawValue().motif.trim()),
      () => 'Demande envoyée. Le médecin doit encore la confirmer : suivez-la dans « Mes rendez-vous ».');
  }
  protected ouvrirAjout(): void {
    this.formCreneau.reset({ date: this.premierJour(), heureDebut: '14:00', heureFin: '', motif: '' });
    this.ouvrir('ajout');
  }
  protected ouvrirLot(): void {
    this.formLot.patchValue({
      du: this.premierJour(), au: plusJours(this.lundi() < this.premierJour() ? this.premierJour() : this.lundi(), 4),
      dureeMinutes: this.medecin()!.dureeConsultationMinutes,
    });
    this.ouvrir('lot');
  }
  protected ouvrir(f: Fenetre): void {
    this.erreurAction.set('');
    this.info.set('');
    this.fenetre.set(f);
  }

  protected ajouter(): void {
    if (this.formCreneau.invalid) return this.formCreneau.markAllAsTouched();
    this.executer(this.api.ajouterCreneau(this.medecin()!.id, this.requete()), () => 'Créneau ajouté.');
  }
  protected modifier(): void {
    if (this.formCreneau.invalid) return this.formCreneau.markAllAsTouched();
    this.executer(this.api.modifierCreneau(this.choisi()!.id, this.requete()), () => 'Créneau modifié.');
  }
  protected bloquer(): void {
    const reserve = this.choisi()!.statut === 'RESERVEE';
    this.executer(
      this.api.changerStatut(this.choisi()!.id, 'BLOQUEE', this.formCreneau.value.motif?.trim() || null),
      () => (reserve ? 'Créneau bloqué. Le service Rendez-vous est prévenu.' : 'Créneau bloqué.'),
    );
  }
  protected debloquer(): void {
    this.executer(this.api.changerStatut(this.choisi()!.id, 'LIBRE'), () => 'Créneau de nouveau libre.');
  }
  protected supprimerCreneau(): void {
    this.executer(this.api.supprimerCreneau(this.choisi()!.id), () => 'Créneau supprimé.');
  }
  protected generer(): void {
    if (this.formLot.invalid) return this.formLot.markAllAsTouched();
    const { jours, ...v } = this.formLot.getRawValue();
    const joursSemaine = JOURS.filter((_, i) => jours[i]).map(([code]) => code);
    if (joursSemaine.length === 0) return this.erreurAction.set('Choisissez au moins un jour.');
    this.executer(this.api.genererPlanning(this.medecin()!.id, { ...v, joursSemaine }), (liste) =>
      liste.length > 1 ? `${liste.length} créneaux créés.` : 'Un créneau créé.');
  }

  protected changerActivation(): void {
    const m = this.medecin()!;
    this.info.set('');
    this.erreurAction.set('');
    this.api.activer(m.id, !m.actif).subscribe({
      next: (maj) => { this.medecin.set(maj); this.info.set(maj.actif ? 'Médecin réactivé.' : 'Médecin désactivé.'); },
      error: (e) => this.erreurAction.set(messageErreur(e)),
    });
  }
  protected supprimerMedecin(): void {
    this.occupe.set(true);
    this.api.supprimerMedecin(this.medecin()!.id).subscribe({
      next: () => this.router.navigateByUrl('/medecins'),
      error: (e) => { this.occupe.set(false); this.erreurAction.set(messageErreur(e)); },
    });
  }

  private executer<T>(action: Observable<T>, succes: (r: T) => string): void {
    if (this.occupe()) return;
    this.occupe.set(true);
    this.erreurAction.set('');
    action.subscribe({
      next: (r) => {
        this.occupe.set(false);
        this.fenetre.set(null);
        this.info.set(succes(r));
        this.charger();
      },
      error: (e) => {
        this.occupe.set(false);
        this.erreurAction.set(messageErreur(e));
        if (this.fenetre() === 'reservation') this.charger(); // le créneau vient peut-être d'être pris
      },
    });
  }

  private charger(): void {
    const n = ++this.demande;
    this.erreur.set('');
    this.api.creneaux(this.medecin()!.id, this.lundi(), plusJours(this.lundi(), 6)).subscribe({
      next: (liste) => { if (n === this.demande) this.creneaux.set(liste); },
      error: (e) => { if (n === this.demande) this.erreur.set(messageErreur(e)); },
    });
  }

  private premierJour(): string {
    return this.lundi() > this.aujourdhui ? this.lundi() : this.aujourdhui;
  }
  private requete() {
    const v = this.formCreneau.getRawValue();
    return { ...v, motif: v.motif.trim() || null };
  }
}
