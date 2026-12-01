import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  LEAVE_STATUS_BADGES,
  LEAVE_STATUS_LABELS,
  LEAVE_STATUSES,
  LeaveBalance,
  LeaveRequest,
  LeaveStatus,
} from '../../../core/models/leave.model';
import { Page } from '../../../core/models/page.model';
import { AuthService } from '../../../core/services/auth.service';
import { ConfirmService } from '../../../core/services/confirm.service';
import { LeaveService } from '../../../core/services/leave.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { LeaveApplyFormComponent } from '../leave-apply-form/leave-apply-form.component';
import { LeaveLedgerComponent } from '../leave-ledger/leave-ledger.component';
import { openBlob } from '../leave-utils';

@Component({
  selector: 'app-my-leave',
  imports: [FormsModule, DatePipe, LeaveApplyFormComponent, LeaveLedgerComponent],
  templateUrl: './my-leave.component.html',
})
export class MyLeaveComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly leaveService = inject(LeaveService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);

  protected readonly statusLabels = LEAVE_STATUS_LABELS;
  protected readonly statusBadges = LEAVE_STATUS_BADGES;
  protected readonly statuses = LEAVE_STATUSES;
  private readonly currentYear = new Date().getFullYear();
  protected readonly years = [this.currentYear + 1, this.currentYear, this.currentYear - 1];

  protected readonly balances = signal<LeaveBalance[]>([]);
  protected readonly balancesLoading = signal(true);
  protected readonly page = signal<Page<LeaveRequest> | null>(null);
  protected readonly loading = signal(true);
  protected readonly busyId = signal<number | null>(null);
  protected readonly formOpen = signal(false);

  protected year = this.currentYear;
  protected status: LeaveStatus | '' = '';
  protected pageIndex = 0;

  /** Unpaid leave (Loss of pay) needs no balance, so anyone with a leave type can apply. */
  protected readonly canApply = computed(() => this.auth.can('LEAVE_APPLY') && this.balances().length > 0);

  ngOnInit(): void {
    this.loadBalances();
    this.load();
  }

  protected applyFilters(): void {
    this.pageIndex = 0;
    this.loadBalances();
    this.load();
  }

  protected goToPage(index: number): void {
    this.pageIndex = index;
    this.load();
  }

  protected onSaved(): void {
    this.formOpen.set(false);
    this.applyFilters();
  }

  protected async cancel(request: LeaveRequest): Promise<void> {
    const confirmed = await this.confirm.ask({
      title: 'Cancel leave request?',
      message: `Your ${request.leaveTypeName} request will be withdrawn and your approvers told.`,
      confirmText: 'Cancel request',
      danger: true,
    });
    if (!confirmed) return;

    this.busyId.set(request.id);
    this.leaveService.cancel(request.id).subscribe({
      next: () => {
        this.toast.success('Leave request cancelled.');
        this.busyId.set(null);
        this.applyFilters();
      },
      error: (error) => {
        this.busyId.set(null);
        this.toast.error(apiErrorMessage(error));
      },
    });
  }

  protected openAttachment(request: LeaveRequest): void {
    this.leaveService.openAttachment(request.id).subscribe({
      next: openBlob,
      error: (error) => this.toast.error(apiErrorMessage(error, 'Unable to open the attachment.')),
    });
  }

  /** Share of the year's credit already used, pending or credited, for the balance bar. */
  protected percent(balance: LeaveBalance, value: number): number {
    return balance.quota > 0 ? Math.min(100, (value / balance.quota) * 100) : 0;
  }

  private loadBalances(): void {
    this.balancesLoading.set(true);
    this.leaveService.balances(this.year).subscribe({
      next: (balances) => {
        this.balances.set(balances);
        this.balancesLoading.set(false);
      },
      error: (error) => {
        this.balancesLoading.set(false);
        this.toast.error(apiErrorMessage(error, 'Unable to load leave balances.'));
      },
    });
  }

  private load(): void {
    this.loading.set(true);
    this.leaveService
      .list({ userId: this.auth.user()?.id, year: this.year, status: this.status, page: this.pageIndex })
      .subscribe({
        next: (page) => {
          this.page.set(page);
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.toast.error(apiErrorMessage(error, 'Unable to load your leave.'));
        },
      });
  }
}
