import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { LeaveType, LeaveTypePayload } from '../models/leave.model';

@Injectable({ providedIn: 'root' })
export class LeaveTypeService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/leave-types`;

  list(active?: boolean): Observable<LeaveType[]> {
    const params = active == null ? new HttpParams() : new HttpParams().set('active', active);
    return this.http.get<LeaveType[]>(this.baseUrl, { params });
  }

  create(payload: LeaveTypePayload): Observable<LeaveType> {
    return this.http.post<LeaveType>(this.baseUrl, payload);
  }

  update(id: number, payload: LeaveTypePayload): Observable<LeaveType> {
    return this.http.put<LeaveType>(`${this.baseUrl}/${id}`, payload);
  }

  setStatus(id: number, active: boolean): Observable<LeaveType> {
    return this.http.patch<LeaveType>(`${this.baseUrl}/${id}/status`, { active });
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
