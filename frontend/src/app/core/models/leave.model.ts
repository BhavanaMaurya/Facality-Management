export type LeaveStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED';

export const LEAVE_STATUSES: LeaveStatus[] = ['PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'];

export const LEAVE_STATUS_LABELS: Record<LeaveStatus, string> = {
  PENDING: 'Pending',
  APPROVED: 'Approved',
  REJECTED: 'Rejected',
  CANCELLED: 'Cancelled',
};

export const LEAVE_STATUS_BADGES: Record<LeaveStatus, string> = {
  PENDING: 'badge bg-amber-50 text-amber-700',
  APPROVED: 'badge bg-emerald-50 text-emerald-700',
  REJECTED: 'badge bg-red-50 text-red-700',
  CANCELLED: 'badge bg-slate-100 text-slate-600',
};

export interface LeaveTypeQuota {
  roleId: number;
  roleName: string;
  roleLevel: number;
  /** Days credited per month. */
  days: number;
}

export interface LeaveType {
  id: number;
  code: string;
  name: string;
  description: string | null;
  /** Unpaid leave will feed salary deductions. */
  paid: boolean;
  /** Paid types: most unused days carried into the next year (0 = reset every January). */
  carryForwardMax: number;
  /** Paid types that must be used up before unpaid leave can be taken. */
  useBeforeUnpaid: boolean;
  active: boolean;
  /** Paid types: days credited per month for each role that can take it. Unpaid types have none (open to all). */
  quotas: LeaveTypeQuota[];
  createdAt: string;
}

export interface LeaveTypePayload {
  name: string;
  code: string;
  description: string | null;
  paid: boolean;
  carryForwardMax: number;
  useBeforeUnpaid: boolean;
  quotas: { roleId: number; days: number }[];
}

export interface LeaveRequest {
  id: number;
  applicant: { id: number; fullName: string; roleName: string; departmentId: number | null; departmentName: string | null };
  leaveTypeId: number;
  leaveTypeCode: string;
  leaveTypeName: string;
  fromDate: string;
  toDate: string;
  halfDay: boolean;
  days: number;
  reason: string;
  attachmentName: string | null;
  status: LeaveStatus;
  decidedById: number | null;
  decidedByName: string | null;
  decidedAt: string | null;
  decisionRemark: string | null;
  createdAt: string;
  /** The current user may approve or reject it now. */
  canDecide: boolean;
  /** The current user may cancel it now (own, pending). */
  canCancel: boolean;
}

export interface LeaveApplyPayload {
  leaveTypeId: number;
  fromDate: string;
  toDate: string;
  halfDay: boolean;
  reason: string;
}

export interface LeaveBalance {
  leaveTypeId: number;
  leaveTypeCode: string;
  leaveTypeName: string;
  paid: boolean;
  year: number;
  /** Days credited each month (0 for unpaid). */
  perMonth: number;
  /** Unused days brought in from last year. */
  carriedForward: number;
  /** Days credited over the whole year. */
  quota: number;
  /** Days credited so far this year. */
  credited: number;
  used: number;
  pending: number;
  /** credited − used − pending; null for unpaid (unlimited) leave. */
  available: number | null;
  /** Unpaid leave (Loss of pay): no balance needed. */
  unlimited: boolean;
  /** Must be used up before unpaid leave can be taken. */
  useBeforeUnpaid: boolean;
}

export interface LeaveLedgerMonth {
  /** 1-12 */
  month: number;
  credited: number;
  taken: number;
  pending: number;
  /** Running balance at month end (pending counted); null for unpaid types. */
  balance: number | null;
}

export interface LeaveLedger {
  userId: number;
  leaveTypeId: number;
  leaveTypeCode: string;
  leaveTypeName: string;
  paid: boolean;
  year: number;
  perMonth: number;
  carriedForward: number;
  months: LeaveLedgerMonth[];
}

export interface LeaveFilters {
  status?: LeaveStatus | '';
  leaveTypeId?: number | null;
  departmentId?: number | null;
  userId?: number | null;
  year?: number | null;
  search?: string;
  page?: number;
  size?: number;
}
