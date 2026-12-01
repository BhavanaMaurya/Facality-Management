import { Component, computed, inject, input, OnInit, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { CATEGORY_LABELS, Role, RoleCategory, RolePayload } from '../../../core/models/role.model';
import { AuthService } from '../../../core/services/auth.service';
import { RoleService } from '../../../core/services/role.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage, apiFieldErrors } from '../../../core/utils/api-error';
import { ModalComponent } from '../../../shared/components/modal/modal.component';

type Field = 'name' | 'code' | 'description' | 'level' | 'category';

@Component({
  selector: 'app-role-form',
  imports: [ReactiveFormsModule, ModalComponent],
  templateUrl: './role-form.component.html',
})
export class RoleFormComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly roleService = inject(RoleService);
  private readonly toast = inject(ToastService);

  /** Role to edit; omit to create. */
  readonly role = input<Role | null>(null);
  readonly saved = output<Role>();
  readonly closed = output<void>();

  protected readonly categoryLabels = CATEGORY_LABELS;
  protected readonly categories: RoleCategory[] = ['STAFF', 'STUDENT'];
  /** A role's level must be greater (lower rank) than the editor's own. */
  protected readonly minLevel = (this.auth.user()?.role.level ?? 98) + 1;
  protected readonly isEdit = computed(() => !!this.role());
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});

  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(60)]],
    code: ['', [Validators.required, Validators.pattern(/^[A-Za-z][A-Za-z0-9_]{1,29}$/)]],
    description: ['', Validators.maxLength(500)],
    level: [this.minLevel, [Validators.required, Validators.min(this.minLevel), Validators.max(99)]],
    category: ['STAFF' as RoleCategory, Validators.required],
    requiresDepartment: [true],
    onePerDepartment: [false],
  });

  constructor() {
    // One per department only makes sense for roles that belong to a department.
    this.form.controls.requiresDepartment.valueChanges.subscribe(() => this.syncOnePerDepartment());
  }

  ngOnInit(): void {
    const role = this.role();
    if (role) {
      this.form.patchValue({ ...role, description: role.description ?? '' });
    }
    this.syncOnePerDepartment();
  }

  private syncOnePerDepartment(): void {
    const control = this.form.controls.onePerDepartment;
    if (this.form.controls.requiresDepartment.value) {
      control.enable({ emitEvent: false });
    } else {
      control.setValue(false, { emitEvent: false });
      control.disable({ emitEvent: false });
    }
  }

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const payload: RolePayload = {
      name: value.name.trim(),
      code: value.code.trim(),
      description: value.description.trim() || null,
      level: value.level,
      category: value.category,
      requiresDepartment: value.requiresDepartment,
      onePerDepartment: value.requiresDepartment && value.onePerDepartment,
    };
    const existing = this.role();
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.serverErrors.set({});

    const request = existing ? this.roleService.update(existing.id, payload) : this.roleService.create(payload);
    request.subscribe({
      next: (role) => {
        this.submitting.set(false);
        this.toast.success(existing ? 'Role updated.' : `${role.name} created. Now choose its permissions.`);
        this.saved.emit(role);
      },
      error: (error) => {
        this.submitting.set(false);
        this.serverErrors.set(apiFieldErrors(error));
        this.errorMessage.set(apiErrorMessage(error, 'Unable to save role.'));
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
