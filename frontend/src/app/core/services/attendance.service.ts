import { HttpClient, HttpParams, HttpResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AttendanceCalendar,
  AttendanceFilters,
  AttendanceMonthlyReport,
  AttendanceRecord,
  AttendanceSheet,
  AttendanceStatus,
  AttendanceSummaryReport,
  AttendanceToday,
  ExportFormat,
  ReportKind,
  SheetSavePayload,
  SheetSaveResult,
} from '../models/attendance.model';
import { Page } from '../models/page.model';
import { RoleCategory } from '../models/role.model';

@Injectable({ providedIn: 'root' })
export class AttendanceService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/attendance`;

  today(): Observable<AttendanceToday> {
    return this.http.get<AttendanceToday>(`${this.baseUrl}/today`);
  }

  checkIn(): Observable<AttendanceToday> {
    return this.http.post<AttendanceToday>(`${this.baseUrl}/check-in`, {});
  }

  checkOut(): Observable<AttendanceToday> {
    return this.http.post<AttendanceToday>(`${this.baseUrl}/check-out`, {});
  }

  sheet(date: string, departmentId: number | null, category: RoleCategory | ''): Observable<AttendanceSheet> {
    let params = new HttpParams().set('date', date);
    if (departmentId != null) params = params.set('departmentId', departmentId);
    if (category) params = params.set('category', category);
    return this.http.get<AttendanceSheet>(`${this.baseUrl}/sheet`, { params });
  }

  saveSheet(payload: SheetSavePayload): Observable<SheetSaveResult> {
    return this.http.put<SheetSaveResult>(`${this.baseUrl}/sheet`, payload);
  }

  /** One user's month (yyyy-MM); the current user when userId is omitted. */
  calendar(month: string, userId?: number | null): Observable<AttendanceCalendar> {
    let params = new HttpParams().set('month', month);
    if (userId != null) params = params.set('userId', userId);
    return this.http.get<AttendanceCalendar>(`${this.baseUrl}/calendar`, { params });
  }

  records(
    from: string,
    to: string,
    status: AttendanceStatus | '',
    filters: AttendanceFilters,
    page = 0,
    size = 20,
  ): Observable<Page<AttendanceRecord>> {
    let params = this.filterParams(filters).set('from', from).set('to', to).set('page', page).set('size', size);
    if (status) params = params.set('status', status);
    return this.http.get<Page<AttendanceRecord>>(`${this.baseUrl}/records`, { params });
  }

  summary(from: string, to: string, filters: AttendanceFilters, page = 0, size = 20): Observable<AttendanceSummaryReport> {
    const params = this.filterParams(filters).set('from', from).set('to', to).set('page', page).set('size', size);
    return this.http.get<AttendanceSummaryReport>(`${this.baseUrl}/reports/summary`, { params });
  }

  monthly(month: string, filters: AttendanceFilters, page = 0, size = 20): Observable<AttendanceMonthlyReport> {
    const params = this.filterParams(filters).set('month', month).set('page', page).set('size', size);
    return this.http.get<AttendanceMonthlyReport>(`${this.baseUrl}/reports/monthly`, { params });
  }

  /** Downloads a report file; the name comes from the server's Content-Disposition header. */
  export(
    report: ReportKind,
    format: ExportFormat,
    range: { from: string; to: string; month: string },
    filters: AttendanceFilters,
  ): Observable<{ blob: Blob; fileName: string }> {
    const params = this.filterParams(filters)
      .set('report', report)
      .set('format', format)
      .set('from', range.from)
      .set('to', range.to)
      .set('month', range.month);
    return this.http
      .get(`${this.baseUrl}/reports/export`, { params, responseType: 'blob', observe: 'response' })
      .pipe(
        map((response: HttpResponse<Blob>) => ({
          blob: response.body ?? new Blob(),
          fileName: fileNameFrom(response.headers.get('Content-Disposition')) ?? `attendance.${format.toLowerCase()}`,
        })),
      );
  }

  private filterParams(filters: AttendanceFilters): HttpParams {
    let params = new HttpParams();
    if (filters.departmentId != null) params = params.set('departmentId', filters.departmentId);
    if (filters.roleId != null) params = params.set('roleId', filters.roleId);
    if (filters.category) params = params.set('category', filters.category);
    if (filters.userId != null) params = params.set('userId', filters.userId);
    if (filters.search?.trim()) params = params.set('search', filters.search.trim());
    return params;
  }
}

function fileNameFrom(header: string | null): string | null {
  const match = header?.match(/filename\*?=(?:UTF-8'')?"?([^";]+)"?/i);
  return match ? decodeURIComponent(match[1]) : null;
}
