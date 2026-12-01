import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { MessageResponse, Page } from '../models/page.model';
import { User, UserFilters, UserPayload } from '../models/user.model';

@Injectable({ providedIn: 'root' })
export class UserService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/users`;

  list(filters: UserFilters = {}): Observable<Page<User>> {
    let params = new HttpParams();
    if (filters.search?.trim()) params = params.set('search', filters.search.trim());
    if (filters.roleId != null) params = params.set('roleId', filters.roleId);
    if (filters.category) params = params.set('category', filters.category);
    if (filters.departmentId != null) params = params.set('departmentId', filters.departmentId);
    if (filters.active != null) params = params.set('active', filters.active);
    params = params.set('page', filters.page ?? 0).set('size', filters.size ?? 10);
    return this.http.get<Page<User>>(this.baseUrl, { params });
  }

  create(payload: UserPayload): Observable<User> {
    return this.http.post<User>(this.baseUrl, payload);
  }

  update(id: number, payload: UserPayload): Observable<User> {
    return this.http.put<User>(`${this.baseUrl}/${id}`, payload);
  }

  setStatus(id: number, active: boolean): Observable<User> {
    return this.http.patch<User>(`${this.baseUrl}/${id}/status`, { active });
  }

  resetPassword(id: number, password: string): Observable<MessageResponse> {
    return this.http.post<MessageResponse>(`${this.baseUrl}/${id}/reset-password`, { password });
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
