export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'SUBMITTED' | 'COMPLETED' | 'REOPENED';
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';

export const TASK_STATUSES: TaskStatus[] = ['TODO', 'IN_PROGRESS', 'SUBMITTED', 'COMPLETED', 'REOPENED'];
export const TASK_PRIORITIES: TaskPriority[] = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];

export const TASK_STATUS_LABELS: Record<TaskStatus, string> = {
  TODO: 'To do',
  IN_PROGRESS: 'In progress',
  SUBMITTED: 'Submitted',
  COMPLETED: 'Completed',
  REOPENED: 'Reopened',
};

export const TASK_STATUS_BADGES: Record<TaskStatus, string> = {
  TODO: 'badge bg-slate-100 text-slate-700',
  IN_PROGRESS: 'badge bg-sky-50 text-sky-700',
  SUBMITTED: 'badge bg-amber-50 text-amber-700',
  COMPLETED: 'badge bg-emerald-50 text-emerald-700',
  REOPENED: 'badge bg-rose-50 text-rose-700',
};

/** Label of the button that moves work to the status. */
export const TASK_STATUS_ACTIONS: Record<TaskStatus, string> = {
  TODO: 'To do',
  IN_PROGRESS: 'Start working',
  SUBMITTED: 'Submit',
  COMPLETED: 'Mark completed',
  REOPENED: 'Reopen',
};

export const TASK_PRIORITY_LABELS: Record<TaskPriority, string> = {
  LOW: 'Low',
  MEDIUM: 'Medium',
  HIGH: 'High',
  URGENT: 'Urgent',
};

export const TASK_PRIORITY_BADGES: Record<TaskPriority, string> = {
  LOW: 'badge bg-slate-100 text-slate-600',
  MEDIUM: 'badge bg-teal-50 text-teal-700',
  HIGH: 'badge bg-orange-50 text-orange-700',
  URGENT: 'badge bg-red-50 text-red-700',
};

export interface TaskPerson {
  id: number;
  fullName: string;
  roleName: string;
  departmentName: string | null;
}

export interface TaskProgress {
  total: number;
  todo: number;
  inProgress: number;
  submitted: number;
  completed: number;
  reopened: number;
  overdue: number;
}

export interface TaskAttachment {
  id: number;
  assignmentId: number | null;
  fileName: string;
  contentType: string;
  sizeBytes: number;
  uploadedById: number;
  uploadedByName: string;
  createdAt: string;
  canDelete: boolean;
}

export interface TaskAssignment {
  id: number;
  taskId: number;
  assignee: TaskPerson;
  status: TaskStatus;
  statusChangedAt: string;
  submittedAt: string | null;
  completedAt: string | null;
  overdue: boolean;
  commentCount: number;
  attachments: TaskAttachment[];
  allowedStatuses: TaskStatus[];
  canComment: boolean;
  canAttach: boolean;
  canRemove: boolean;
}

export interface TaskSummary {
  id: number;
  title: string;
  priority: TaskPriority;
  dueDate: string;
  createdBy: TaskPerson;
  audience: string | null;
  progress: TaskProgress;
  createdAt: string;
}

export interface MyTask {
  assignmentId: number;
  taskId: number;
  title: string;
  priority: TaskPriority;
  dueDate: string;
  status: TaskStatus;
  overdue: boolean;
  createdBy: TaskPerson;
  statusChangedAt: string;
  createdAt: string;
}

export interface TaskDetail {
  id: number;
  title: string;
  description: string | null;
  priority: TaskPriority;
  dueDate: string;
  createdBy: TaskPerson;
  audience: string | null;
  createdAt: string;
  updatedAt: string;
  progress: TaskProgress;
  attachments: TaskAttachment[];
  assignments: TaskAssignment[];
  myAssignmentId: number | null;
  canManage: boolean;
}

export interface TaskActivity {
  id: number;
  authorId: number;
  authorName: string;
  body: string | null;
  /** Set when the entry records a status change. */
  status: TaskStatus | null;
  createdAt: string;
}

export interface TaskOption {
  id: number;
  name: string;
}

export interface TaskAssigneeOptions {
  departments: TaskOption[];
  roles: TaskOption[];
}

export interface AssignableUsers {
  total: number;
  users: TaskPerson[];
}

export interface TaskStats {
  assignedOpen: number;
  assignedOverdue: number;
  dueSoon: number;
  toReview: number;
  createdOverdue: number;
}

/** Who gets the task: picked users, or everyone matching the department and/or role. */
export interface TaskAssigneesPayload {
  userIds?: number[] | null;
  departmentId?: number | null;
  roleId?: number | null;
}

export interface TaskPayload extends TaskAssigneesPayload {
  title: string;
  description: string | null;
  dueDate: string;
  priority: TaskPriority;
}

export interface TaskFilters {
  status?: TaskStatus | '';
  priority?: TaskPriority | '';
  overdue?: boolean;
  search?: string;
  departmentId?: number | null;
  page?: number;
  size?: number;
}

/** Most files a task, or one person's work, can have. */
export const TASK_MAX_FILES = 5;
export const TASK_MAX_FILE_BYTES = 5 * 1024 * 1024;
export const TASK_FILE_ACCEPT = '.pdf,.png,.jpg,.jpeg,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.zip';

/** Checks a file against the backend's task-file rules; returns an error message or null. */
export function taskFileError(file: File): string | null {
  const extension = file.name.split('.').pop()?.toLowerCase() ?? '';
  if (!TASK_FILE_ACCEPT.split(',').includes('.' + extension)) {
    return `${file.name}: use a PDF, image, Word, Excel, PowerPoint, text or zip file.`;
  }
  if (file.size > TASK_MAX_FILE_BYTES) {
    return `${file.name} is larger than 5 MB.`;
  }
  return null;
}

export function fileSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`;
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`;
}
