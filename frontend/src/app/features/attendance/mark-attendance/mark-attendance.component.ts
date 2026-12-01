import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  ATTENDANCE_FILLS,
  ATTENDANCE_LABELS,
  ATTENDANCE_STATUSES,
  AttendanceStatus,
  SheetEntry,
} from '../../../core/models/attendance.model';
import { Department } from '../../../core/models/department.model';
import { RoleCategory } from '../../../core/models/role.model';
import { AttendanceService } from '../../../core/services/attendance.service';
import { AuthService } from '../../../core/services/auth.service';
import { DepartmentService } from '../../../core/services/department.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { addDays, todayIso } from '../../../core/utils/dates';

interface Row {
  entry: SheetEntry;
  status: AttendanceStatus | null;
  remark: string;
}

@Component({
  selector: 'app-mark-attendance',
  imports: [FormsModule, DatePipe],
  templateUrl: './mark-attendance.component.html',
})
export class MarkAttendanceComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly attendanceService = inject(AttendanceService);
  private readonly departmentService = inject(DepartmentService);
  private readonly toast = inject(ToastService);

  protected readonly statuses = ATTENDANCE_STATUSES;
  protected readonly labels = ATTENDANCE_LABELS;
  protected readonly fills = ATTENDANCE_FILLS;
  /** Institution-wide markers choose a department; department markers always mark their own. */
  protected readonly pickDepartment = this.auth.scope('ATTENDANCE') === 'ALL';
  protected readonly today = todayIso();

  protected readonly departments = signal<Department[]>([]);
  protected readonly rows = signal<Row[]>([]);
  protected readonly loading = signal(false);
  protected readonly saving = signal(false);
  protected readonly loaded = signal(false);
  /** Bumped on every edit so computed counts refresh (rows are edited in place). */
  private readonly edits = signal(0);

  protected date = this.today;
  protected departmentId: number | null = this.pickDepartment ? null : (this.auth.user()?.departmentId ?? null);
  protected category: RoleCategory | '' = 'STUDENT';
  protected search = '';
  /** The filters of the sheet on screen. */
  private shown = { date: this.date, departmentId: this.departmentId, category: this.category };

  protected readonly visibleRows = computed(() => {
    this.edits();
    const term = this.searchTerm().toLowerCase();
    return term ? this.rows().filter((row) => row.entry.fullName.toLowerCase().includes(term)) : this.rows();
  });

  protected readonly searchTerm = signal('');

  protected readonly counts = computed(() => {
    this.edits();
    const counts: Record<AttendanceStatus | 'UNMARKED', number> = { PRESENT: 0, LATE: 0, ABSENT: 0, ON_LEAVE: 0, UNMARKED: 0 };
    for (const row of this.rows()) {
      counts[row.status ?? 'UNMARKED']++;
    }
    return counts;
  });

  /** Rows whose status or remark differs from what is saved. */
  protected readonly changed = computed(() => {
    this.edits();
    return this.rows().filter(
      (row) => !row.entry.lockedByLeave && row.status !== null && (row.status !== row.entry.status || row.remark.trim() !== (row.entry.remark ?? '')),
    );
  });

  ngOnInit(): void {
    if (this.pickDepartment) {
      this.departmentService.list().subscribe({
        next: (departments) => {
          const active = departments.filter((d) => d.active);
          this.departments.set(active);
          if (active.length) {
            this.departmentId = active[0].id;
            this.load();
          }
        },
        error: (error) => this.toast.error(apiErrorMessage(error, 'Unable to load departments.')),
      });
    } else {
      this.load();
    }
  }

  protected shiftDate(days: number): void {
    const next = addDays(this.date, days);
    if (next <= this.today) {
      this.date = next;
      this.load();
    }
  }

  protected load(): void {
    if (!this.date || this.date > this.today || (this.pickDepartment && this.departmentId == null)) {
      return;
    }
    if (this.changed().length && !window.confirm('Discard the changes you have not saved?')) {
      // Keep showing the sheet that is loaded.
      Object.assign(this, this.shown);
      return;
    }
    this.shown = { date: this.date, departmentId: this.departmentId, category: this.category };
    this.loading.set(true);
    this.attendanceService.sheet(this.date, this.departmentId, this.category).subscribe({
      next: (sheet) => {
        this.rows.set(sheet.entries.map((entry) => ({ entry, status: entry.status, remark: entry.remark ?? '' })));
        this.loading.set(false);
        this.loaded.set(true);
        this.edits.update((n) => n + 1);
      },
      error: (error) => {
        this.loading.set(false);
        this.toast.error(apiErrorMessage(error, 'Unable to load the attendance sheet.'));
      },
    });
  }

  protected setStatus(row: Row, status: AttendanceStatus): void {
    if (row.entry.lockedByLeave) return;
    row.status = status;
    this.edits.update((n) => n + 1);
  }

  protected touch(): void {
    this.edits.update((n) => n + 1);
  }

  /** Marks everyone not yet marked (and not on leave) with the status. */
  protected markRest(status: AttendanceStatus): void {
    for (const row of this.rows()) {
      if (!row.entry.lockedByLeave && row.status === null) {
        row.status = status;
      }
    }
    this.edits.update((n) => n + 1);
  }

  /** Marks every row that is not on approved leave. */
  protected markAll(status: AttendanceStatus): void {
    for (const row of this.rows()) {
      if (!row.entry.lockedByLeave) {
        row.status = status;
      }
    }
    this.edits.update((n) => n + 1);
  }

  protected save(): void {
    const changed = this.changed();
    if (!changed.length) {
      this.toast.info('Nothing to save.');
      return;
    }
    this.saving.set(true);
    this.attendanceService
      .saveSheet({
        date: this.date,
        entries: changed.map((row) => ({ userId: row.entry.userId, status: row.status!, remark: row.remark.trim() || null })),
      })
      .subscribe({
        next: (result) => {
          this.saving.set(false);
          this.toast.success(
            `Attendance saved for ${result.saved} ${result.saved === 1 ? 'person' : 'people'}` +
              (result.skipped ? ` (${result.skipped} on approved leave left unchanged).` : '.'),
          );
          // Reload without the unsaved-changes prompt.
          this.rows.set([]);
          this.load();
        },
        error: (error) => {
          this.saving.set(false);
          this.toast.error(apiErrorMessage(error, 'Unable to save attendance.'));
        },
      });
  }
}
