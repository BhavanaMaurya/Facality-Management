import { DatePipe } from '@angular/common';
import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { debounceTime, Subject } from 'rxjs';
import {
  ATTENDANCE_CODES,
  ATTENDANCE_FILLS,
  AttendanceFilters,
  AttendanceMonthlyReport,
  AttendanceRecord,
  AttendanceSummaryReport,
  ExportFormat,
  ReportKind,
} from '../../../core/models/attendance.model';
import { Department } from '../../../core/models/department.model';
import { Page } from '../../../core/models/page.model';
import { Role, RoleCategory } from '../../../core/models/role.model';
import { AttendanceService } from '../../../core/services/attendance.service';
import { AuthService } from '../../../core/services/auth.service';
import { DepartmentService } from '../../../core/services/department.service';
import { RoleService } from '../../../core/services/role.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { addDays, currentMonthIso, saveBlob, todayIso } from '../../../core/utils/dates';

type Tab = 'summary' | 'monthly' | 'absentees';

const TAB_REPORT: Record<Tab, ReportKind> = { summary: 'SUMMARY', monthly: 'MONTHLY', absentees: 'ABSENTEES' };

@Component({
  selector: 'app-attendance-reports',
  imports: [FormsModule, DatePipe, RouterLink],
  templateUrl: './attendance-reports.component.html',
})
export class AttendanceReportsComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly attendanceService = inject(AttendanceService);
  private readonly departmentService = inject(DepartmentService);
  private readonly roleService = inject(RoleService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly codes = ATTENDANCE_CODES;
  protected readonly fills = ATTENDANCE_FILLS;
  protected readonly showDepartmentFilter = this.auth.scope('ATTENDANCE') === 'ALL';
  /** Roles can only be listed with ROLE_ALL; others filter by staff / students. */
  protected readonly showRoleFilter = this.auth.can('ROLE_ALL');
  protected readonly today = todayIso();
  protected readonly thisMonth = currentMonthIso();

  protected readonly tab = signal<Tab>('summary');
  protected readonly departments = signal<Department[]>([]);
  protected readonly roles = signal<Role[]>([]);
  protected readonly loading = signal(false);
  protected readonly exporting = signal<ExportFormat | null>(null);
  protected readonly summary = signal<AttendanceSummaryReport | null>(null);
  protected readonly monthly = signal<AttendanceMonthlyReport | null>(null);
  protected readonly absentees = signal<Page<AttendanceRecord> | null>(null);

  protected from = this.thisMonth + '-01';
  protected to = this.today;
  protected month = this.thisMonth;
  protected departmentId: number | null = null;
  protected roleId: number | null = null;
  protected category: RoleCategory | '' = '';
  protected search = '';
  protected pageIndex = 0;
  private readonly searchChanges = new Subject<void>();

  protected readonly dayNumbers = computed(() => Array.from({ length: this.monthly()?.days ?? 0 }, (_, i) => i + 1));

  /** Weekends shaded in the month grid. */
  protected readonly weekend = computed(() => {
    const report = this.monthly();
    if (!report) return [] as boolean[];
    const [y, m] = report.month.split('-').map(Number);
    return this.dayNumbers().map((d) => [0, 6].includes(new Date(y, m - 1, d).getDay()));
  });

  protected readonly currentPage = computed(() => {
    switch (this.tab()) {
      case 'summary':
        return this.summary()?.rows ?? null;
      case 'monthly':
        return this.monthly()?.rows ?? null;
      default:
        return this.absentees();
    }
  });

  ngOnInit(): void {
    this.searchChanges.pipe(debounceTime(300), takeUntilDestroyed(this.destroyRef)).subscribe(() => this.applyFilters());
    if (this.showDepartmentFilter) {
      this.departmentService.list().subscribe({ next: (departments) => this.departments.set(departments) });
    }
    if (this.showRoleFilter) {
      this.roleService.list().subscribe({ next: (roles) => this.roles.set(roles.filter((r) => !r.system)) });
    }
    this.load();
  }

  protected selectTab(tab: Tab): void {
    this.tab.set(tab);
    this.pageIndex = 0;
    this.load();
  }

  protected preset(kind: 'month' | 'last30' | 'week'): void {
    if (kind === 'month') {
      this.from = this.thisMonth + '-01';
      this.to = this.today;
    } else if (kind === 'last30') {
      this.from = addDays(this.today, -29);
      this.to = this.today;
    } else {
      this.from = addDays(this.today, -6);
      this.to = this.today;
    }
    this.applyFilters();
  }

  protected onSearch(): void {
    this.searchChanges.next();
  }

  protected applyFilters(): void {
    this.pageIndex = 0;
    this.load();
  }

  protected goToPage(index: number): void {
    this.pageIndex = index;
    this.load();
  }

  protected export(format: ExportFormat): void {
    if (!this.validRange()) return;
    this.exporting.set(format);
    this.attendanceService
      .export(TAB_REPORT[this.tab()], format, { from: this.from, to: this.to, month: this.month }, this.filters())
      .subscribe({
        next: ({ blob, fileName }) => {
          this.exporting.set(null);
          saveBlob(blob, fileName);
        },
        error: (error) => {
          this.exporting.set(null);
          this.toast.error(apiErrorMessage(error, 'Unable to export the report.'));
        },
      });
  }

  /** Width of the attendance bar, 0-100. */
  protected bar(percentage: number | null): number {
    return percentage ?? 0;
  }

  protected barColour(percentage: number | null): string {
    if (percentage == null) return 'bg-slate-200';
    return percentage >= 75 ? 'bg-emerald-500' : percentage >= 60 ? 'bg-amber-400' : 'bg-red-500';
  }

  private validRange(): boolean {
    if (this.tab() !== 'monthly' && (!this.from || !this.to || this.to < this.from)) {
      this.toast.error('Choose a valid date range.');
      return false;
    }
    return true;
  }

  private filters(): AttendanceFilters {
    return {
      departmentId: this.departmentId,
      roleId: this.roleId,
      category: this.category,
      search: this.search,
    };
  }

  private load(): void {
    if (!this.validRange()) return;
    this.loading.set(true);
    const done = () => this.loading.set(false);
    const fail = (error: unknown) => {
      this.loading.set(false);
      this.toast.error(apiErrorMessage(error, 'Unable to load the report.'));
    };
    switch (this.tab()) {
      case 'summary':
        this.attendanceService.summary(this.from, this.to, this.filters(), this.pageIndex).subscribe({
          next: (report) => {
            this.summary.set(report);
            done();
          },
          error: fail,
        });
        break;
      case 'monthly':
        this.attendanceService.monthly(this.month, this.filters(), this.pageIndex).subscribe({
          next: (report) => {
            this.monthly.set(report);
            done();
          },
          error: fail,
        });
        break;
      case 'absentees':
        this.attendanceService.records(this.from, this.to, 'ABSENT', this.filters(), this.pageIndex).subscribe({
          next: (page) => {
            this.absentees.set(page);
            done();
          },
          error: fail,
        });
        break;
    }
  }
}
