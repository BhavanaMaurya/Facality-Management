import { HttpClient } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AppNotification, CountResponse } from '../models/notification.model';
import { Page } from '../models/page.model';

/** Polled over REST until notifications are pushed over WebSocket (Phase 6). */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/notifications`;

  readonly unreadCount = signal(0);

  list(page = 0, size = 10): Observable<Page<AppNotification>> {
    return this.http.get<Page<AppNotification>>(this.baseUrl, { params: { page, size } });
  }

  refreshUnreadCount(): Observable<CountResponse> {
    return this.http.get<CountResponse>(`${this.baseUrl}/unread-count`).pipe(tap(({ count }) => this.unreadCount.set(count)));
  }

  markRead(id: number): Observable<AppNotification> {
    return this.http
      .patch<AppNotification>(`${this.baseUrl}/${id}/read`, {})
      .pipe(tap(() => this.unreadCount.update((count) => Math.max(0, count - 1))));
  }

  markAllRead(): Observable<CountResponse> {
    return this.http.post<CountResponse>(`${this.baseUrl}/read-all`, {}).pipe(tap(() => this.unreadCount.set(0)));
  }
}
