import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { catchError, EMPTY, switchMap, timer } from 'rxjs';
import { AppNotification } from '../../../core/models/notification.model';
import { NotificationService } from '../../../core/services/notification.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';

/** Until notifications are pushed over WebSocket (Phase 6), the unread count is polled. */
const POLL_INTERVAL_MS = 30_000;

@Component({
  selector: 'app-notification-bell',
  imports: [DatePipe],
  templateUrl: './notification-bell.component.html',
})
export class NotificationBellComponent {
  protected readonly notifications = inject(NotificationService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  protected readonly open = signal(false);
  protected readonly loading = signal(false);
  protected readonly items = signal<AppNotification[]>([]);

  constructor() {
    timer(0, POLL_INTERVAL_MS)
      .pipe(
        switchMap(() => this.notifications.refreshUnreadCount().pipe(catchError(() => EMPTY))),
        takeUntilDestroyed(),
      )
      .subscribe();
  }

  protected toggle(): void {
    this.open.set(!this.open());
    if (this.open()) {
      this.load();
    }
  }

  protected select(item: AppNotification): void {
    this.open.set(false);
    if (!item.read) {
      this.notifications.markRead(item.id).subscribe({ error: () => undefined });
    }
    if (item.link) {
      this.router.navigateByUrl(item.link);
    }
  }

  protected markAllRead(): void {
    this.notifications.markAllRead().subscribe({
      next: () => this.items.update((items) => items.map((item) => ({ ...item, read: true }))),
      error: (error) => this.toast.error(apiErrorMessage(error)),
    });
  }

  private load(): void {
    this.loading.set(true);
    this.notifications.refreshUnreadCount().subscribe({ error: () => undefined });
    this.notifications.list(0, 10).subscribe({
      next: (page) => {
        this.items.set(page.content);
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.toast.error(apiErrorMessage(error, 'Unable to load notifications.'));
      },
    });
  }
}
