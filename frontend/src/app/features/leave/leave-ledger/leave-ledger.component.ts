import { DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { LeaveBalance, LeaveLedger } from '../../../core/models/leave.model';
import { LeaveService } from '../../../core/services/leave.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

/** Month by month credits, leave taken and running balance for one leave type at a time. */
@Component({
  selector: 'app-leave-ledger',
  imports: [DecimalPipe],
  templateUrl: './leave-ledger.component.html',
})
export class LeaveLedgerComponent {
  private readonly leaveService = inject(LeaveService);
  private readonly toast = inject(ToastService);

  /** The types to offer (from the balances call). */
  readonly balances = input.required<LeaveBalance[]>();
  readonly year = input.required<number>();
  /** Someone else's ledger; the current user when omitted. */
  readonly userId = input<number | undefined>(undefined);

  protected readonly monthNames = MONTHS;
  protected readonly selectedId = signal<number | null>(null);
  protected readonly ledger = signal<LeaveLedger | null>(null);
  protected readonly loading = signal(false);

  private readonly now = new Date();
  /** Month index (1-12) of today when looking at the current year, 0 otherwise. */
  protected readonly currentMonth = computed(() => (this.year() === this.now.getFullYear() ? this.now.getMonth() + 1 : 0));
  protected readonly isFuture = (month: number) =>
    this.year() > this.now.getFullYear() || (this.year() === this.now.getFullYear() && month > this.now.getMonth() + 1);

  protected readonly totals = computed(() => {
    const months = this.ledger()?.months ?? [];
    return {
      credited: months.reduce((sum, m) => sum + m.credited, 0),
      taken: months.reduce((sum, m) => sum + m.taken, 0),
      pending: months.reduce((sum, m) => sum + m.pending, 0),
    };
  });

  constructor() {
    // Pick the first paid type when the list changes, and reload when the type or year changes.
    effect(() => {
      const balances = this.balances();
      const current = this.selectedId();
      if (!balances.some((b) => b.leaveTypeId === current)) {
        this.selectedId.set((balances.find((b) => b.paid) ?? balances[0])?.leaveTypeId ?? null);
      }
    });
    effect(() => {
      const id = this.selectedId();
      const year = this.year();
      const userId = this.userId();
      if (id == null) {
        this.ledger.set(null);
        return;
      }
      this.loading.set(true);
      this.leaveService.ledger(id, year, userId).subscribe({
        next: (ledger) => {
          this.ledger.set(ledger);
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.toast.error(apiErrorMessage(error, 'Unable to load the month-wise balance.'));
        },
      });
    });
  }
}
