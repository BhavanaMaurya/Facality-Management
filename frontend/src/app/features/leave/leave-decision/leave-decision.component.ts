import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, OnInit, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LeaveBalance, LeaveRequest } from '../../../core/models/leave.model';
import { LeaveService } from '../../../core/services/leave.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { ModalComponent } from '../../../shared/components/modal/modal.component';

export type LeaveDecision = 'approve' | 'reject';

@Component({
  selector: 'app-leave-decision',
  imports: [FormsModule, DatePipe, ModalComponent],
  templateUrl: './leave-decision.component.html',
})
export class LeaveDecisionComponent implements OnInit {
  private readonly leaveService = inject(LeaveService);
  private readonly toast = inject(ToastService);

  readonly request = input.required<LeaveRequest>();
  readonly decision = input.required<LeaveDecision>();
  readonly saved = output<LeaveRequest>();
  readonly closed = output<void>();

  protected remark = '';
  protected readonly touched = signal(false);
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly isReject = computed(() => this.decision() === 'reject');
  /** The applicant's balance of this leave type, so the approver can see what is left. */
  protected readonly balance = signal<LeaveBalance | null>(null);

  ngOnInit(): void {
    const request = this.request();
    this.leaveService.balances(Number(request.fromDate.slice(0, 4)), request.applicant.id).subscribe({
      next: (balances) => this.balance.set(balances.find((b) => b.leaveTypeId === request.leaveTypeId) ?? null),
      error: () => undefined,
    });
  }

  protected submit(): void {
    this.touched.set(true);
    const remark = this.remark.trim();
    if (this.isReject() && !remark) {
      return;
    }
    const request = this.request();
    this.submitting.set(true);
    this.errorMessage.set(null);
    const call = this.isReject()
      ? this.leaveService.reject(request.id, remark)
      : this.leaveService.approve(request.id, remark || null);
    call.subscribe({
      next: (updated) => {
        this.submitting.set(false);
        this.toast.success(`Leave of ${request.applicant.fullName} ${this.isReject() ? 'rejected' : 'approved'}.`);
        this.saved.emit(updated);
      },
      error: (error) => {
        this.submitting.set(false);
        this.errorMessage.set(apiErrorMessage(error));
      },
    });
  }
}
