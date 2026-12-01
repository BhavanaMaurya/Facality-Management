import { Component, computed, inject, input, OnInit, output, signal } from '@angular/core';
import { FormBuilder, FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Department } from '../../../core/models/department.model';
import { RoleSummary } from '../../../core/models/role.model';
import { User, UserPayload } from '../../../core/models/user.model';
import { AuthService } from '../../../core/services/auth.service';
import { RoleService } from '../../../core/services/role.service';
import { ToastService } from '../../../core/services/toast.service';
import { UserService } from '../../../core/services/user.service';
import { apiErrorMessage, apiFieldErrors } from '../../../core/utils/api-error';
import { MOBILE_PATTERN, STRONG_PASSWORD_PATTERN } from '../../../core/utils/validators';
import { todayIso } from '../../../core/utils/dates';
import { ModalComponent } from '../../../shared/components/modal/modal.component';
import { PasswordFieldComponent } from '../../../shared/components/password-field/password-field.component';

type Field = 'fullName' | 'mobile' | 'email' | 'roleId' | 'departmentId' | 'joiningDate' | 'password';

@Component({
  selector: 'app-user-form',
  imports: [ReactiveFormsModule, ModalComponent, PasswordFieldComponent],
  templateUrl: './user-form.component.html',
})
export class UserFormComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly userService = inject(UserService);
  private readonly roleService = inject(RoleService);
  private readonly toast = inject(ToastService);

  /** User to edit; omit to create. */
  readonly user = input<User | null>(null);
  readonly departments = input.required<Department[]>();
  readonly saved = output<User>();
  readonly closed = output<void>();

  protected readonly roles = signal<RoleSummary[]>([]);
  protected readonly selectedRoleId = signal<number | null>(null);
  protected readonly selectedRole = computed(() => this.roles().find((r) => r.id === this.selectedRoleId()) ?? null);
  /** Department-scoped users (HODs) can only place users in their own department. */
  protected readonly departmentLocked = this.auth.scope('USER') !== 'ALL';
  protected readonly isEdit = computed(() => !!this.user());
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});

  protected readonly selectableDepartments = computed(() =>
    this.departments().filter((d) => d.active || d.id === this.user()?.departmentId),
  );

  protected readonly form = inject(FormBuilder).group({
    fullName: ['', [Validators.required, Validators.maxLength(100)]],
    mobile: ['', [Validators.required, Validators.pattern(MOBILE_PATTERN)]],
    email: ['', [Validators.email, Validators.maxLength(150)]],
    roleId: [null as number | null, Validators.required],
    departmentId: [null as number | null],
    joiningDate: [todayIso(), Validators.required],
    /** Only used when creating; editing keeps the current password (use Reset password instead). */
    password: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.pattern(STRONG_PASSWORD_PATTERN)] }),
  });

  constructor() {
    this.form.controls.roleId.valueChanges.subscribe((roleId) => {
      this.selectedRoleId.set(roleId);
      this.updateDepartmentValidator();
    });
  }

  ngOnInit(): void {
    const user = this.user();
    if (user) {
      this.form.patchValue({ ...user, email: user.email ?? '', roleId: user.role.id });
      this.form.controls.password.disable();
    }
    if (this.departmentLocked) {
      this.form.patchValue({ departmentId: this.auth.user()?.departmentId ?? null });
      this.form.controls.departmentId.disable();
    }

    this.roleService.assignable().subscribe({
      next: (roles) => {
        // A user may keep a role that has since been deactivated, so keep it selectable while editing.
        if (user && !roles.some((r) => r.id === user.role.id)) {
          roles = [...roles, user.role];
        }
        this.roles.set(roles);
        if (!user) {
          this.form.patchValue({ roleId: roles.at(-1)?.id ?? null });
        }
        this.updateDepartmentValidator();
      },
      error: (error) => this.errorMessage.set(apiErrorMessage(error, 'Unable to load roles.')),
    });
  }

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const existing = this.user();
    const payload: UserPayload = {
      fullName: value.fullName!.trim(),
      mobile: value.mobile!.trim(),
      email: value.email?.trim() || null,
      roleId: value.roleId!,
      departmentId: value.departmentId ?? null,
      joiningDate: value.joiningDate || null,
      ...(existing ? {} : { password: value.password }),
    };
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.serverErrors.set({});

    const request = existing ? this.userService.update(existing.id, payload) : this.userService.create(payload);
    request.subscribe({
      next: (user) => {
        this.submitting.set(false);
        this.toast.success(existing ? 'User updated.' : `${user.fullName} added. Share the password with them; they must change it on first sign-in.`);
        this.saved.emit(user);
      },
      error: (error) => {
        this.submitting.set(false);
        this.serverErrors.set(apiFieldErrors(error));
        this.errorMessage.set(apiErrorMessage(error, 'Unable to save user.'));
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

  /** The department is mandatory only when the chosen role requires one. */
  private updateDepartmentValidator(): void {
    const control = this.form.controls.departmentId;
    control.setValidators(this.selectedRole()?.requiresDepartment === false ? [] : [Validators.required]);
    control.updateValueAndValidity({ emitEvent: false });
  }
}
