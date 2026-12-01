export interface Department {
  id: number;
  name: string;
  code: string;
  description: string | null;
  active: boolean;
  /** Active holder of the department's one-per-department role (HOD). */
  hodId: number | null;
  hodName: string | null;
  staffCount: number;
  studentCount: number;
  createdAt: string;
}

export interface DepartmentPayload {
  name: string;
  code: string;
  description: string | null;
}
