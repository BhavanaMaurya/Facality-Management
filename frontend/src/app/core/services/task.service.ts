import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Page } from '../models/page.model';
import {
  AssignableUsers,
  MyTask,
  TaskActivity,
  TaskAssigneeOptions,
  TaskAssigneesPayload,
  TaskAssignment,
  TaskAttachment,
  TaskDetail,
  TaskFilters,
  TaskPayload,
  TaskStats,
  TaskStatus,
  TaskSummary,
} from '../models/task.model';

@Injectable({ providedIn: 'root' })
export class TaskService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/tasks`;

  assignedToMe(filters: TaskFilters = {}): Observable<Page<MyTask>> {
    return this.http.get<Page<MyTask>>(`${this.baseUrl}/assigned-to-me`, { params: this.params(filters) });
  }

  /** Tasks the user assigned, or every task inside their task scope. */
  list(createdByMe: boolean, filters: TaskFilters = {}): Observable<Page<TaskSummary>> {
    return this.http.get<Page<TaskSummary>>(this.baseUrl, {
      params: this.params(filters).set('createdByMe', createdByMe),
    });
  }

  stats(): Observable<TaskStats> {
    return this.http.get<TaskStats>(`${this.baseUrl}/stats`);
  }

  get(id: number): Observable<TaskDetail> {
    return this.http.get<TaskDetail>(`${this.baseUrl}/${id}`);
  }

  create(payload: TaskPayload, files: File[]): Observable<TaskDetail> {
    const body = new FormData();
    body.append('request', new Blob([JSON.stringify(payload)], { type: 'application/json' }));
    files.forEach((file) => body.append('files', file));
    return this.http.post<TaskDetail>(this.baseUrl, body);
  }

  update(id: number, payload: Omit<TaskPayload, keyof TaskAssigneesPayload>): Observable<TaskDetail> {
    return this.http.put<TaskDetail>(`${this.baseUrl}/${id}`, payload);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  addAssignees(id: number, payload: TaskAssigneesPayload): Observable<TaskDetail> {
    return this.http.post<TaskDetail>(`${this.baseUrl}/${id}/assignees`, payload);
  }

  removeAssignee(assignmentId: number): Observable<TaskDetail> {
    return this.http.delete<TaskDetail>(`${this.baseUrl}/assignments/${assignmentId}`);
  }

  changeStatus(assignmentId: number, status: TaskStatus, remark: string | null): Observable<TaskAssignment> {
    return this.http.post<TaskAssignment>(`${this.baseUrl}/assignments/${assignmentId}/status`, { status, remark });
  }

  activity(assignmentId: number): Observable<TaskActivity[]> {
    return this.http.get<TaskActivity[]>(`${this.baseUrl}/assignments/${assignmentId}/activity`);
  }

  comment(assignmentId: number, body: string): Observable<TaskActivity> {
    return this.http.post<TaskActivity>(`${this.baseUrl}/assignments/${assignmentId}/comments`, { body });
  }

  addTaskFile(taskId: number, file: File): Observable<TaskAttachment> {
    return this.http.post<TaskAttachment>(`${this.baseUrl}/${taskId}/files`, this.fileBody(file));
  }

  addSubmissionFile(assignmentId: number, file: File): Observable<TaskAttachment> {
    return this.http.post<TaskAttachment>(`${this.baseUrl}/assignments/${assignmentId}/files`, this.fileBody(file));
  }

  /** Files are behind auth, so they are fetched as blobs. */
  downloadFile(fileId: number): Observable<Blob> {
    return this.http.get(`${this.baseUrl}/files/${fileId}`, { responseType: 'blob' });
  }

  deleteFile(fileId: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/files/${fileId}`);
  }

  assigneeOptions(): Observable<TaskAssigneeOptions> {
    return this.http.get<TaskAssigneeOptions>(`${this.baseUrl}/assignee-options`);
  }

  assignableUsers(search: string, departmentId?: number | null, roleId?: number | null): Observable<AssignableUsers> {
    let params = new HttpParams();
    if (search.trim()) params = params.set('search', search.trim());
    if (departmentId != null) params = params.set('departmentId', departmentId);
    if (roleId != null) params = params.set('roleId', roleId);
    return this.http.get<AssignableUsers>(`${this.baseUrl}/assignable-users`, { params });
  }

  private fileBody(file: File): FormData {
    const body = new FormData();
    body.append('file', file);
    return body;
  }

  private params(filters: TaskFilters): HttpParams {
    let params = new HttpParams();
    if (filters.status) params = params.set('status', filters.status);
    if (filters.priority) params = params.set('priority', filters.priority);
    if (filters.overdue) params = params.set('overdue', true);
    if (filters.search?.trim()) params = params.set('search', filters.search.trim());
    if (filters.departmentId != null) params = params.set('departmentId', filters.departmentId);
    return params.set('page', filters.page ?? 0).set('size', filters.size ?? 10);
  }
}
