import { Page } from './page.model';
import { RoleCategory } from './role.model';

export type AttendanceStatus = 'PRESENT' | 'ABSENT' | 'LATE' | 'ON_LEAVE';

export const ATTENDANCE_STATUSES: AttendanceStatus[] = ['PRESENT', 'LATE', 'ABSENT', 'ON_LEAVE'];

export const ATTENDANCE_LABELS: Record<AttendanceStatus, string> = {
  PRESENT: 'Present',
  ABSENT: 'Absent',
  LATE: 'Late',
  ON_LEAVE: 'On leave',
};

/** Short codes for month grids, matching the exports. */
export const ATTENDANCE_CODES: Record<AttendanceStatus, string> = { PRESENT: 'P', ABSENT: 'A', LATE: 'L', ON_LEAVE: 'LV' };

export const ATTENDANCE_BADGES: Record<AttendanceStatus, string> = {
  PRESENT: 'badge bg-emerald-50 text-emerald-700',
  ABSENT: 'badge bg-red-50 text-red-700',
  LATE: 'badge bg-amber-50 text-amber-700',
  ON_LEAVE: 'badge bg-sky-50 text-sky-700',
};

/** Solid fills for calendar cells and toggles. */
export const ATTENDANCE_FILLS: Record<AttendanceStatus, string> = {
  PRESENT: 'bg-emerald-500 text-white',
  ABSENT: 'bg-red-500 text-white',
  LATE: 'bg-amber-400 text-amber-950',
  ON_LEAVE: 'bg-sky-500 text-white',
};

export interface AttendancePerson {
  id: number;
  fullName: string;
  roleName: string;
  category: RoleCategory;
  departmentId: number | null;
  departmentName: string | null;
}

export interface AttendanceRecord {
  id: number;
  user: AttendancePerson;
  date: string;
  status: AttendanceStatus;
  checkIn: string | null;
  checkOut: string | null;
  remark: string | null;
  markedById: number | null;
  markedByName: string | null;
  leaveTypeName: string | null;
  halfDayLeave: boolean;
  /** A full day of approved leave; it cannot be marked over. */
  lockedByLeave: boolean;
}

/** percentage = (present + late) / (present + late + absent); leave days are left out. */
export interface AttendanceCounts {
  present: number;
  late: number;
  absent: number;
  onLeave: number;
  recorded: number;
  percentage: number | null;
}

export interface AttendanceToday {
  date: string;
  record: AttendanceRecord | null;
  /** Staff check themselves in; students are marked. */
  canCheckIn: boolean;
  lateAfter: string;
  zone: string;
}

export interface SheetEntry {
  userId: number;
  fullName: string;
  mobile: string;
  roleName: string;
  category: RoleCategory;
  status: AttendanceStatus | null;
  checkIn: string | null;
  checkOut: string | null;
  remark: string | null;
  markedByName: string | null;
  leaveTypeName: string | null;
  halfDayLeave: boolean;
  lockedByLeave: boolean;
}

export interface AttendanceSheet {
  date: string;
  departmentId: number;
  entries: SheetEntry[];
}

export interface SheetSavePayload {
  date: string;
  entries: { userId: number; status: AttendanceStatus; remark: string | null }[];
}

export interface SheetSaveResult {
  saved: number;
  skipped: number;
}

export interface AttendanceCalendar {
  user: AttendancePerson;
  month: string;
  records: AttendanceRecord[];
  counts: AttendanceCounts;
}

export interface AttendanceSummaryReport {
  from: string;
  to: string;
  totals: AttendanceCounts;
  rows: Page<{ user: AttendancePerson; counts: AttendanceCounts }>;
}

export interface AttendanceMonthlyReport {
  month: string;
  days: number;
  rows: Page<{ user: AttendancePerson; days: (AttendanceStatus | null)[]; counts: AttendanceCounts }>;
}

/** Who the report covers; every field is optional and the attendance scope always applies. */
export interface AttendanceFilters {
  departmentId?: number | null;
  roleId?: number | null;
  category?: RoleCategory | '' | null;
  userId?: number | null;
  search?: string;
}

export type ReportKind = 'SUMMARY' | 'MONTHLY' | 'ABSENTEES';
export type ExportFormat = 'CSV' | 'XLSX' | 'PDF';
