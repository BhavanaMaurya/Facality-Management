import { Component, computed, inject, input, OnInit, output, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { LeaveType } from '../../../core/models/leave.model';
import { Role } from '../../../core/models/role.model';
import { LeaveTypeService } from '../../../core/services/leave-type.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage, apiFieldErrors } from '../../../core/utils/api-error';
import { ModalComponent } from '../../../shared/components/modal/modal.component';

type Field = 'name' | 'code' | 'description' | 'carryForwardMax';

interface QuotaRow {
  roleId: number;
  roleName: string;
  enabled: boolean;
  days: number | null;
}

@Component({
  selector: 'app-leave-type-form',
  imports: [ReactiveFormsModule, FormsModule, ModalComponent],
  templateUrl: './leave-type-form.component.html',
})
export class LeaveTypeFormComponent implements OnInit {
  private readonly leaveTypeService = inject(LeaveTypeService);
  private readonly toast = inject(ToastService);

  readonly leaveType = input<LeaveType | null>(null);
  /** Roles that can be given a quota (the Admin role is excluded). */
  readonly roles = input.required<Role[]>();
  readonly saved = output<LeaveType>();
  readonly closed = output<void>();

  protected readonly isEdit = computed(() => !!this.leaveType());
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});
  protected readonly quotaError = signal<string | null>(null);
  protected rows: QuotaRow[] = [];

  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(60)]],
    code: ['', [Validators.required, Validators.pattern(/^[A-Za-z0-9_-]{2,20}$/)]],
    description: ['', Validators.maxLength(500)],
    paid: [true],
    carryForwardMax: [0, [Validators.min(0), Validators.max(366)]],
    useBeforeUnpaid: [false],
  });

  ngOnInit(): void {
    const type = this.leaveType();
    if (type) {
      this.form.patchValue({ ...type, description: type.description ?? '' });
    }
    this.rows = this.roles().map((role) => {
      const quota = type?.quotas.find((q) => q.roleId === role.id);
      return { roleId: role.id, roleName: role.name, enabled: !!quota, days: quota?.days ?? null };
    });
  }

  protected submit(): void {
    this.quotaError.set(null);
    const value = this.form.getRawValue();
    // Unpaid leave (Loss of pay) is open to every role without a balance, so it has no monthly credit.
    const enabled = value.paid ? this.rows.filter((row) => row.enabled) : [];
    const badRow = enabled.find((row) => row.days == null || row.days < 0.5 || row.days > 31 || (row.days * 2) % 1 !== 0);
    if (this.form.invalid || badRow) {
      this.form.markAllAsTouched();
      if (badRow) {
        this.quotaError.set(`Enter whole or half days (0.5–31) per month for ${badRow.roleName}.`);
      }
      return;
    }
    const payload = {
      name: value.name.trim(),
      code: value.code.trim(),
      description: value.description.trim() || null,
      paid: value.paid,
      carryForwardMax: value.paid ? Number(value.carryForwardMax) || 0 : 0,
      useBeforeUnpaid: value.paid && value.useBeforeUnpaid,
      quotas: enabled.map((row) => ({ roleId: row.roleId, days: row.days! })),
    };
    const existing = this.leaveType();
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.serverErrors.set({});

    const request = existing ? this.leaveTypeService.update(existing.id, payload) : this.leaveTypeService.create(payload);
    request.subscribe({
      next: (type) => {
        this.submitting.set(false);
        this.toast.success(existing ? 'Leave type updated.' : `${type.name} created.`);
        this.saved.emit(type);
      },
      error: (error) => {
        this.submitting.set(false);
        this.serverErrors.set(apiFieldErrors(error));
        this.errorMessage.set(apiErrorMessage(error, 'Unable to save leave type.'));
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
}
