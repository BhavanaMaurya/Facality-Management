import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Permission } from '../models/auth.model';
import { PermissionModuleDef, Role, RolePayload, RolePermissionsResponse, RoleSummary } from '../models/role.model';

@Injectable({ providedIn: 'root' })
export class RoleService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/roles`;

  catalogue(): Observable<PermissionModuleDef[]> {
    return this.http.get<PermissionModuleDef[]>(`${environment.apiUrl}/permissions`);
  }

  list(active?: boolean): Observable<Role[]> {
    const params = active == null ? new HttpParams() : new HttpParams().set('active', active);
    return this.http.get<Role[]>(this.baseUrl, { params });
  }

  /** Active roles ranked below the current user, for the user form. */
  assignable(): Observable<RoleSummary[]> {
    return this.http.get<RoleSummary[]>(`${this.baseUrl}/assignable`);
  }

  create(payload: RolePayload): Observable<Role> {
    return this.http.post<Role>(this.baseUrl, payload);
  }

  update(id: number, payload: RolePayload): Observable<Role> {
    return this.http.put<Role>(`${this.baseUrl}/${id}`, payload);
  }

  setPermissions(id: number, permissions: Permission[]): Observable<RolePermissionsResponse> {
    return this.http.put<RolePermissionsResponse>(`${this.baseUrl}/${id}/permissions`, { permissions });
  }

  setStatus(id: number, active: boolean): Observable<Role> {
    return this.http.patch<Role>(`${this.baseUrl}/${id}/status`, { active });
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
