import { User } from './user.model';

/** Codes of the permission catalogue (GET /api/permissions). */
export type Permission =
  | 'USER_ALL'
  | 'USER_DEPARTMENT'
  | 'USER_SELF'
  | 'USER_CREATE'
  | 'USER_UPDATE'
  | 'USER_STATUS'
  | 'USER_RESET_PASSWORD'
  | 'USER_DELETE'
  | 'DEPARTMENT_ALL'
  | 'DEPARTMENT_SELF'
  | 'DEPARTMENT_MANAGE'
  | 'ROLE_ALL'
  | 'ROLE_MANAGE'
  | 'LEAVE_ALL'
  | 'LEAVE_DEPARTMENT'
  | 'LEAVE_SELF'
  | 'LEAVE_APPLY'
  | 'LEAVE_APPROVE'
  | 'LEAVE_TYPE_MANAGE'
  | 'ATTENDANCE_ALL'
  | 'ATTENDANCE_DEPARTMENT'
  | 'ATTENDANCE_SELF'
  | 'ATTENDANCE_MARK'
  | 'ATTENDANCE_REPORT'
  | 'TASK_ALL'
  | 'TASK_DEPARTMENT'
  | 'TASK_SELF'
  | 'TASK_ASSIGN'
  | 'TASK_UPDATE_STATUS'
  | 'SALARY_ALL'
  | 'SALARY_SELF'
  | 'SALARY_MANAGE'
  | 'EVENT_ALL'
  | 'EVENT_DEPARTMENT'
  | 'EVENT_SELF'
  | 'EVENT_MANAGE'
  | 'CHAT_ALL'
  | 'CHAT_DEPARTMENT'
  | 'CHAT_DIRECT'
  | 'CHAT_GROUP_MANAGE'
  | 'AUDIT_ALL';

export type PermissionModule =
  | 'USER'
  | 'DEPARTMENT'
  | 'ROLE'
  | 'LEAVE'
  | 'ATTENDANCE'
  | 'TASK'
  | 'SALARY'
  | 'EVENT'
  | 'CHAT'
  | 'AUDIT';

/** ALL = every department, DEPARTMENT = own department, SELF = own records. A wider scope includes the narrower ones. */
export type PermissionScope = 'ALL' | 'DEPARTMENT' | 'SELF';

export const SCOPE_RANK: Record<PermissionScope, number> = { SELF: 1, DEPARTMENT: 2, ALL: 3 };

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  mustChangePassword: boolean;
  user: User;
  permissions: Permission[];
}

export interface ProfileResponse {
  user: User;
  permissions: Permission[];
}

export interface Session {
  token: string;
  expiresAt: string;
  user: User;
  permissions: Permission[];
}

export interface ChangePasswordPayload {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
}
