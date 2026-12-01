import { DatePipe } from '@angular/common';
import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { debounceTime, Subject } from 'rxjs';
import { Department } from '../../../core/models/department.model';
import {
  LEAVE_STATUS_BADGES,
  LEAVE_STATUS_LABELS,
  LEAVE_STATUSES,
  LeaveRequest,
  LeaveStatus,
  LeaveType,
} from '../../../core/models/leave.model';
import { Page } from '../../../core/models/page.model';
import { AuthService } from '../../../core/services/auth.service';
import { DepartmentService } from '../../../core/services/department.service';
import { LeaveTypeService } from '../../../core/services/leave-type.service';
import { LeaveService } from '../../../core/services/leave.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { LeaveDecision, LeaveDecisionComponent } from '../leave-decision/leave-decision.component';
import { openBlob } from '../leave-utils';

type Tab = 'pending' | 'all';

@Component({
  selector: 'app-leave-requests',
  imports: [FormsModule, DatePipe, LeaveDecisionComponent],
  templateUrl: './leave-requests.component.html',
})
export class LeaveRequestsComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly leaveService = inject(LeaveService);
  private readonly leaveTypeService = inject(LeaveTypeService);
  private readonly departmentService = inject(DepartmentService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly statusLabels = LEAVE_STATUS_LABELS;
  protected readonly statusBadges = LEAVE_STATUS_BADGES;
  protected readonly statuses = LEAVE_STATUSES;
  protected readonly canApprove = this.auth.can('LEAVE_APPROVE');
  protected readonly showDepartmentFilter = this.auth.scope('LEAVE') === 'ALL';

  protected readonly tab = signal<Tab>(this.canApprove ? 'pending' : 'all');
  protected readonly page = signal<Page<LeaveRequest> | null>(null);
  protected readonly pendingCount = signal<number | null>(null);
  protected readonly leaveTypes = signal<LeaveType[]>([]);
  protected readonly departments = signal<Department[]>([]);
  protected readonly loading = signal(true);
  protected readonly deciding = signal<{ request: LeaveRequest; decision: LeaveDecision } | null>(null);

  protected search = '';
  protected status: LeaveStatus | '' = '';
  protected leaveTypeId: number | null = null;
  protected departmentId: number | null = null;
  protected pageIndex = 0;
  private readonly searchChanges = new Subject<void>();

  protected readonly rangeLabel = computed(() => {
    const page = this.page();
    if (!page || page.totalElements === 0) {
      return '0 requests';
    }
    const start = page.page * page.size + 1;
    return `${start}–${start + page.content.length - 1} of ${page.totalElements}`;
  });

  ngOnInit(): void {
    this.searchChanges.pipe(debounceTime(300), takeUntilDestroyed(this.destroyRef)).subscribe(() => this.applyFilters());
    this.leaveTypeService.list().subscribe({ next: (types) => this.leaveTypes.set(types) });
    if (this.showDepartmentFilter) {
      this.departmentService.list().subscribe({ next: (departments) => this.departments.set(departments) });
    }
    this.load();
  }

  protected selectTab(tab: Tab): void {
    this.tab.set(tab);
    this.pageIndex = 0;
    this.page.set(null);
    this.load();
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

  protected decide(request: LeaveRequest, decision: LeaveDecision): void {
    this.deciding.set({ request, decision });
  }

  protected onDecided(): void {
    this.deciding.set(null);
    this.load();
    if (this.tab() === 'all') {
      this.leaveService.pendingApprovals(0, 1).subscribe({ next: (page) => this.pendingCount.set(page.totalElements) });
    }
  }

  protected openAttachment(request: LeaveRequest): void {
    this.leaveService.openAttachment(request.id).subscribe({
      next: openBlob,
      error: (error) => this.toast.error(apiErrorMessage(error, 'Unable to open the attachment.')),
    });
  }

  private load(): void {
    this.loading.set(true);
    const request =
      this.tab() === 'pending'
        ? this.leaveService.pendingApprovals(this.pageIndex)
        : this.leaveService.list({
            search: this.search,
            status: this.status,
            leaveTypeId: this.leaveTypeId,
            departmentId: this.departmentId,
            page: this.pageIndex,
          });
    request.subscribe({
      next: (page) => {
        this.page.set(page);
        if (this.tab() === 'pending') {
          this.pendingCount.set(page.totalElements);
        }
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.toast.error(apiErrorMessage(error, 'Unable to load leave requests.'));
      },
    });
  }
}
