import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { LeaveApplyPayload, LeaveBalance, LeaveFilters, LeaveLedger, LeaveRequest } from '../models/leave.model';
import { Page } from '../models/page.model';

@Injectable({ providedIn: 'root' })
export class LeaveService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/leaves`;

  /** Requests inside the user's leave scope. */
  list(filters: LeaveFilters = {}): Observable<Page<LeaveRequest>> {
    let params = new HttpParams();
    if (filters.status) params = params.set('status', filters.status);
    if (filters.leaveTypeId != null) params = params.set('leaveTypeId', filters.leaveTypeId);
    if (filters.departmentId != null) params = params.set('departmentId', filters.departmentId);
    if (filters.userId != null) params = params.set('userId', filters.userId);
    if (filters.year != null) params = params.set('year', filters.year);
    if (filters.search?.trim()) params = params.set('search', filters.search.trim());
    params = params.set('page', filters.page ?? 0).set('size', filters.size ?? 10);
    return this.http.get<Page<LeaveRequest>>(this.baseUrl, { params });
  }

  /** Pending requests the user may decide now. */
  pendingApprovals(page = 0, size = 10): Observable<Page<LeaveRequest>> {
    return this.http.get<Page<LeaveRequest>>(`${this.baseUrl}/pending-approvals`, { params: { page, size } });
  }

  /** Balances of the current user, or of someone inside the leave scope. */
  balances(year?: number, userId?: number): Observable<LeaveBalance[]> {
    let params = new HttpParams();
    if (year != null) params = params.set('year', year);
    if (userId != null) params = params.set('userId', userId);
    return this.http.get<LeaveBalance[]>(`${this.baseUrl}/balances`, { params });
  }

  /** Month-wise credits, leave taken and running balance of one leave type. */
  ledger(leaveTypeId: number, year: number, userId?: number): Observable<LeaveLedger> {
    let params = new HttpParams().set('leaveTypeId', leaveTypeId).set('year', year);
    if (userId != null) params = params.set('userId', userId);
    return this.http.get<LeaveLedger>(`${this.baseUrl}/ledger`, { params });
  }

  apply(payload: LeaveApplyPayload, attachment: File | null): Observable<LeaveRequest> {
    const body = new FormData();
    body.append('request', new Blob([JSON.stringify(payload)], { type: 'application/json' }));
    if (attachment) {
      body.append('attachment', attachment);
    }
    return this.http.post<LeaveRequest>(this.baseUrl, body);
  }

  cancel(id: number): Observable<LeaveRequest> {
    return this.http.post<LeaveRequest>(`${this.baseUrl}/${id}/cancel`, {});
  }

  approve(id: number, remark: string | null): Observable<LeaveRequest> {
    return this.http.post<LeaveRequest>(`${this.baseUrl}/${id}/approve`, { remark });
  }

  reject(id: number, remark: string): Observable<LeaveRequest> {
    return this.http.post<LeaveRequest>(`${this.baseUrl}/${id}/reject`, { remark });
  }

  /** The attachment is behind auth, so it is fetched as a blob and opened from an object URL. */
  openAttachment(id: number): Observable<Blob> {
    return this.http.get(`${this.baseUrl}/${id}/attachment`, { responseType: 'blob' });
  }
}
