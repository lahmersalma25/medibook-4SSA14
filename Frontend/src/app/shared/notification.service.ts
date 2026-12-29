import { Injectable, signal } from '@angular/core';

export type TypeNotification = 'success' | 'danger' | 'warning' | 'info';

export interface Notification {
  id: number;
  type: TypeNotification;
  message: string;
}

/** Notifications "toast" affichées en haut à droite, fermées automatiquement après 5 s. */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private compteur = 0;
  readonly notifications = signal<Notification[]>([]);

  succes(message: string): void { this.ajouter('success', message); }
  erreur(message: string): void { this.ajouter('danger', message, 8000); }
  info(message: string): void { this.ajouter('info', message); }

  fermer(id: number): void {
    this.notifications.update((l) => l.filter((n) => n.id !== id));
  }

  private ajouter(type: TypeNotification, message: string, duree = 5000): void {
    const id = ++this.compteur;
    this.notifications.update((l) => [...l, { id, type, message }]);
    setTimeout(() => this.fermer(id), duree);
  }
}
