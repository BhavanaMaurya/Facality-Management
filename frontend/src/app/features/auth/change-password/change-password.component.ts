import { Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage, apiFieldErrors } from '../../../core/utils/api-error';
import { matchFieldsValidator, STRONG_PASSWORD_PATTERN } from '../../../core/utils/validators';
import { LogoComponent } from '../../../shared/components/logo/logo.component';

type Field = 'currentPassword' | 'newPassword' | 'confirmPassword';

@Component({
  selector: 'app-change-password',
  imports: [ReactiveFormsModule, RouterLink, LogoComponent],
  templateUrl: './change-password.component.html',
})
export class ChangePasswordComponent {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  /** First login or after a reset: the user cannot leave this page until the password is changed. */
  protected readonly forced = computed(() => this.auth.mustChangePassword());
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});
  protected readonly showPasswords = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group(
    {
      currentPassword: ['', Validators.required],
      newPassword: ['', [Validators.required, Validators.pattern(STRONG_PASSWORD_PATTERN)]],
      confirmPassword: ['', Validators.required],
    },
    { validators: matchFieldsValidator('newPassword', 'confirmPassword') },
  );

  protected readonly rules = [
    { label: 'At least 8 characters', test: (v: string) => v.length >= 8 },
    { label: 'One uppercase letter', test: (v: string) => /[A-Z]/.test(v) },
    { label: 'One lowercase letter', test: (v: string) => /[a-z]/.test(v) },
    { label: 'One number', test: (v: string) => /\d/.test(v) },
    { label: 'One special character', test: (v: string) => /[^A-Za-z0-9]/.test(v) },
  ];

  protected readonly newPasswordValue = signal('');

  constructor() {
    this.form.controls.newPassword.valueChanges.subscribe((value) => this.newPasswordValue.set(value));
  }

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.serverErrors.set({});

    this.auth.changePassword(this.form.getRawValue()).subscribe({
      next: () => {
        this.submitting.set(false);
        this.toast.success('Password changed successfully.');
        this.router.navigate(['/dashboard']);
      },
      error: (error) => {
        this.submitting.set(false);
        this.serverErrors.set(apiFieldErrors(error));
        this.errorMessage.set(apiErrorMessage(error, 'Unable to change password.'));
      },
    });
  }

  protected invalid(name: Field): boolean {
    const control = this.form.controls[name];
    return (control.invalid && control.touched) || !!this.serverErrors()[name];
  }

  protected mismatch(): boolean {
    return this.form.hasError('mismatch') && this.form.controls.confirmPassword.touched;
  }
}
