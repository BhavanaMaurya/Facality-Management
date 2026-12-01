import { RoleCategory, RoleSummary } from './role.model';

export interface User {
  id: number;
  fullName: string;
  mobile: string;
  email: string | null;
  role: RoleSummary;
  departmentId: number | null;
  departmentName: string | null;
  active: boolean;
  mustChangePassword: boolean;
  /** Leave is credited monthly from this date's month. */
  joiningDate: string;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface UserPayload {
  fullName: string;
  mobile: string;
  email: string | null;
  roleId: number;
  /** Required when the role requires a department. */
  departmentId: number | null;
  /** Leave accrues from this month; null keeps the current date (defaults to today on create). */
  joiningDate: string | null;
  /** Temporary password; only sent when creating. */
  password?: string;
}

export interface UserFilters {
  search?: string;
  roleId?: number | null;
  category?: RoleCategory | '';
  departmentId?: number | null;
  active?: boolean | null;
  page?: number;
  size?: number;
}
