import { Component, computed, inject, input, output, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { LeaveBalance, LeaveRequest } from '../../../core/models/leave.model';
import { LeaveService } from '../../../core/services/leave.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage, apiFieldErrors } from '../../../core/utils/api-error';
import { ModalComponent } from '../../../shared/components/modal/modal.component';
import { leaveDays, todayIso } from '../leave-utils';

type Field = 'leaveTypeId' | 'fromDate' | 'toDate' | 'reason';

const MAX_FILE_BYTES = 5 * 1024 * 1024;
const ACCEPTED_FILES = ['application/pdf', 'image/png', 'image/jpeg'];

@Component({
  selector: 'app-leave-apply-form',
  imports: [ReactiveFormsModule, ModalComponent],
  templateUrl: './leave-apply-form.component.html',
})
export class LeaveApplyFormComponent {
  private readonly leaveService = inject(LeaveService);
  private readonly toast = inject(ToastService);

  /** Balances of the current year. Paid types are limited by what is credited by the leave's month (checked by the server). */
  readonly balances = input.required<LeaveBalance[]>();
  readonly saved = output<LeaveRequest>();
  readonly closed = output<void>();

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});
  protected readonly file = signal<File | null>(null);
  protected readonly fileError = signal<string | null>(null);
  protected readonly today = todayIso();

  protected readonly form = inject(FormBuilder).group({
    leaveTypeId: [null as number | null, Validators.required],
    fromDate: [this.today, Validators.required],
    toDate: [this.today, Validators.required],
    halfDay: [false],
    reason: ['', [Validators.required, Validators.maxLength(1000)]],
  });

  private readonly value = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });

  protected readonly singleDay = computed(() => {
    const { fromDate, toDate } = this.value();
    return !!fromDate && fromDate === toDate;
  });

  protected readonly days = computed(() => {
    const { fromDate, toDate, halfDay } = this.value();
    return leaveDays(fromDate ?? '', toDate ?? '', !!halfDay && this.singleDay());
  });

  protected readonly selected = computed(() =>
    this.balances().find((balance) => balance.leaveTypeId === this.value().leaveTypeId) ?? null,
  );

  /** More than is available today; the server still allows it when later months' credit covers it. */
  protected readonly overBalance = computed(() => {
    const selected = this.selected();
    return !!selected && !selected.unlimited && this.days() > (selected.available ?? 0);
  });

  /** The unpaid type to suggest when paid leave runs out. */
  protected readonly lossOfPay = computed(() => this.balances().find((balance) => balance.unlimited) ?? null);

  /** Paid balances that must be used before unpaid leave and still have days today. */
  protected readonly useFirst = computed(() =>
    this.balances().filter((balance) => balance.useBeforeUnpaid && (balance.available ?? 0) > 0),
  );

  constructor() {
    // Half day only makes sense for a single day.
    this.form.controls.toDate.valueChanges.subscribe(() => this.syncHalfDay());
    this.form.controls.fromDate.valueChanges.subscribe((from) => {
      const to = this.form.controls.toDate.value;
      if (from && (!to || to < from)) {
        this.form.controls.toDate.setValue(from);
      }
      this.syncHalfDay();
    });
  }

  protected switchToLossOfPay(): void {
    const lop = this.lossOfPay();
    if (lop) {
      this.form.controls.leaveTypeId.setValue(lop.leaveTypeId);
    }
  }

  protected onFile(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    this.fileError.set(null);
    if (file && !ACCEPTED_FILES.includes(file.type)) {
      this.fileError.set('Choose a PDF, PNG or JPG file.');
      input.value = '';
      this.file.set(null);
      return;
    }
    if (file && file.size > MAX_FILE_BYTES) {
      this.fileError.set('The file is too large (5 MB at most).');
      input.value = '';
      this.file.set(null);
      return;
    }
    this.file.set(file);
  }

  protected submit(): void {
    if (this.form.invalid || this.days() <= 0) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.serverErrors.set({});

    this.leaveService
      .apply(
        {
          leaveTypeId: value.leaveTypeId!,
          fromDate: value.fromDate!,
          toDate: value.toDate!,
          halfDay: !!value.halfDay && this.singleDay(),
          reason: value.reason!.trim(),
        },
        this.file(),
      )
      .subscribe({
        next: (request) => {
          this.submitting.set(false);
          this.toast.success('Leave request sent for approval.');
          this.saved.emit(request);
        },
        error: (error) => {
          this.submitting.set(false);
          this.serverErrors.set(apiFieldErrors(error));
          this.errorMessage.set(apiErrorMessage(error, 'Unable to apply for leave.'));
        },
      });
  }

  protected invalid(name: Field): boolean {
    const control = this.form.controls[name];
    return (control.invalid && control.touched) || !!this.serverErrors()[name];
  }

  protected error(name: Field, fallback: string): string {
    return this.serverErrors()[name] ?? fallback;
  }

  private syncHalfDay(): void {
    const { fromDate, toDate } = this.form.getRawValue();
    const halfDay = this.form.controls.halfDay;
    if (fromDate === toDate) {
      halfDay.enable({ emitEvent: false });
    } else if (halfDay.enabled) {
      halfDay.setValue(false, { emitEvent: false });
      halfDay.disable();
    }
  }
}
