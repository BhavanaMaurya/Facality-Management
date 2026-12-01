import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AuthResponse,
  ChangePasswordPayload,
  Permission,
  PermissionModule,
  PermissionScope,
  ProfileResponse,
  Session,
} from '../models/auth.model';
import { User } from '../models/user.model';

const STORAGE_KEY = 'checkats.session';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly baseUrl = `${environment.apiUrl}/auth`;

  private readonly session = signal<Session | null>(this.restoreSession());

  readonly user = computed(() => this.session()?.user ?? null);
  readonly mustChangePassword = computed(() => this.session()?.user.mustChangePassword ?? false);

  isLoggedIn(): boolean {
    const session = this.session();
    if (!session) {
      return false;
    }
    if (new Date(session.expiresAt).getTime() <= Date.now()) {
      this.clearSession();
      return false;
    }
    return true;
  }

  token(): string | null {
    return this.session()?.token ?? null;
  }

  login(mobile: string, password: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${this.baseUrl}/login`, { mobile, password })
      .pipe(tap((response) => this.storeSession(response)));
  }

  changePassword(payload: ChangePasswordPayload): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${this.baseUrl}/change-password`, payload)
      .pipe(tap((response) => this.storeSession(response)));
  }

  refreshProfile(): Observable<ProfileResponse> {
    return this.http.get<ProfileResponse>(`${this.baseUrl}/me`).pipe(
      tap(({ user, permissions }) => {
        const current = this.session();
        if (current) {
          this.persist({ ...current, user, permissions });
        }
      }),
    );
  }

  /** Called when the server says the password must be changed, e.g. after an admin reset. */
  markPasswordChangeRequired(): void {
    const current = this.session();
    if (current && !current.user.mustChangePassword) {
      this.persist({ ...current, user: { ...current.user, mustChangePassword: true } });
    }
  }

  logout(): void {
    this.clearSession();
    this.router.navigate(['/login']);
  }

  can(permission: Permission): boolean {
    return this.session()?.permissions.includes(permission) ?? false;
  }

  hasAny(...permissions: Permission[]): boolean {
    return permissions.some((p) => this.can(p));
  }

  /** Effective scope for a module: the widest scope permission the role holds, or null when the module is hidden. */
  scope(module: PermissionModule): PermissionScope | null {
    for (const level of ['ALL', 'DEPARTMENT', 'SELF'] as const) {
      if (this.can(`${module}_${level}` as Permission)) {
        return level;
      }
    }
    return null;
  }

  /** True when the target user falls inside the current user's scope for the module. */
  covers(module: PermissionModule, target: Pick<User, 'id' | 'departmentId'>): boolean {
    const me = this.user();
    const scope = this.scope(module);
    if (!me || !scope) return false;
    if (scope === 'ALL') return true;
    if (scope === 'DEPARTMENT') return target.id === me.id || (target.departmentId != null && target.departmentId === me.departmentId);
    return target.id === me.id;
  }

  /** True when the user holds the action, outranks the target and the target is inside their user scope. */
  canManage(permission: Permission, target: User): boolean {
    const me = this.user();
    const scope = this.scope('USER');
    if (!me || !scope || !this.can(permission) || me.role.level >= target.role.level) {
      return false;
    }
    if (scope === 'ALL') {
      return true;
    }
    if (scope === 'DEPARTMENT') {
      return target.departmentId === me.departmentId;
    }
    return target.id === me.id;
  }

  private storeSession(response: AuthResponse): void {
    this.persist({
      token: response.accessToken,
      expiresAt: response.expiresAt,
      user: response.user,
      permissions: response.permissions,
    });
  }

  private persist(session: Session): void {
    this.session.set(session);
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
    } catch {
      // Storage unavailable (private mode); the session still lives in memory.
    }
  }

  private clearSession(): void {
    this.session.set(null);
    try {
      localStorage.removeItem(STORAGE_KEY);
    } catch {
      // ignore
    }
  }

  private restoreSession(): Session | null {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      const session = raw ? (JSON.parse(raw) as Session) : null;
      // Sessions saved before roles became data (role as a string, permissions as objects) need a fresh login.
      if (session && (typeof session.user?.role !== 'object' || typeof session.permissions?.[0] === 'object')) {
        localStorage.removeItem(STORAGE_KEY);
        return null;
      }
      return session;
    } catch {
      return null;
    }
  }
}
