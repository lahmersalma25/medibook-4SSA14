import { Component, inject } from '@angular/core';
import { NotificationService } from './notification.service';

const ICONES: Record<string, string> = {
  success: 'bi-check-circle-fill', danger: 'bi-exclamation-octagon-fill',
  warning: 'bi-exclamation-triangle-fill', info: 'bi-info-circle-fill',
};

@Component({
  selector: 'app-notifications',
  template: `
    <div class="toast-container position-fixed top-0 end-0 p-3" style="z-index: 1090">
      @for (n of service.notifications(); track n.id) {
        <div class="toast show align-items-center border-0 text-bg-{{ n.type }}" role="alert" aria-live="assertive">
          <div class="d-flex">
            <div class="toast-body"><i class="bi {{ icone(n.type) }} me-2"></i>{{ n.message }}</div>
            <button type="button" class="btn-close btn-close-white me-2 m-auto" aria-label="Fermer" (click)="service.fermer(n.id)"></button>
          </div>
        </div>
      }
    </div>
  `,
})
export class NotificationsComponent {
  readonly service = inject(NotificationService);
  icone(type: string): string { return ICONES[type]; }
}
