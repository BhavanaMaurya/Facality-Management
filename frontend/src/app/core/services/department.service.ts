import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Department, DepartmentPayload } from '../models/department.model';

@Injectable({ providedIn: 'root' })
export class DepartmentService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/departments`;

  list(): Observable<Department[]> {
    return this.http.get<Department[]>(this.baseUrl);
  }

  create(payload: DepartmentPayload): Observable<Department> {
    return this.http.post<Department>(this.baseUrl, payload);
  }

  update(id: number, payload: DepartmentPayload): Observable<Department> {
    return this.http.put<Department>(`${this.baseUrl}/${id}`, payload);
  }

  setStatus(id: number, active: boolean): Observable<Department> {
    return this.http.patch<Department>(`${this.baseUrl}/${id}/status`, { active });
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
