import { Permission, PermissionModule, PermissionScope } from './auth.model';

export type RoleCategory = 'STAFF' | 'STUDENT';

export const CATEGORY_LABELS: Record<RoleCategory, string> = { STAFF: 'Staff', STUDENT: 'Student' };

/** The role as embedded in a user and offered in the user form. Level 1 is the highest (Admin). */
export interface RoleSummary {
  id: number;
  code: string;
  name: string;
  level: number;
  category: RoleCategory;
  requiresDepartment: boolean;
  onePerDepartment: boolean;
}

export interface Role extends RoleSummary {
  description: string | null;
  active: boolean;
  /** Locked system role (Admin): cannot be edited, assigned or deleted. */
  system: boolean;
  userCount: number;
  permissions: Permission[];
  createdAt: string;
}

export interface RolePayload {
  name: string;
  code: string;
  description: string | null;
  level: number;
  requiresDepartment: boolean;
  onePerDepartment: boolean;
  category: RoleCategory;
  /** Omit on update to leave the permissions unchanged. */
  permissions?: Permission[];
}

export interface RolePermissionsResponse {
  permissions: Permission[];
  affectedUsers: number;
}

export interface PermissionItem {
  code: Permission;
  scopeLevel: PermissionScope | null;
  requiresScope: Permission | null;
  description: string;
}

export interface PermissionModuleDef {
  module: PermissionModule;
  label: string;
  /** False for modules of later phases. */
  available: boolean;
  scopes: PermissionItem[];
  actions: PermissionItem[];
}
