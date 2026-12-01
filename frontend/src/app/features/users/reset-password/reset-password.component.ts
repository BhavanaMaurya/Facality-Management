import { Component, inject, input, output, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { User } from '../../../core/models/user.model';
import { ToastService } from '../../../core/services/toast.service';
import { UserService } from '../../../core/services/user.service';
import { apiErrorMessage, apiFieldErrors } from '../../../core/utils/api-error';
import { STRONG_PASSWORD_PATTERN } from '../../../core/utils/validators';
import { ModalComponent } from '../../../shared/components/modal/modal.component';
import { PasswordFieldComponent } from '../../../shared/components/password-field/password-field.component';

@Component({
  selector: 'app-reset-password',
  imports: [ReactiveFormsModule, ModalComponent, PasswordFieldComponent],
  templateUrl: './reset-password.component.html',
})
export class ResetPasswordComponent {
  private readonly userService = inject(UserService);
  private readonly toast = inject(ToastService);

  readonly user = input.required<User>();
  readonly saved = output<void>();
  readonly closed = output<void>();

  protected readonly password = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(STRONG_PASSWORD_PATTERN)],
  });
  protected readonly form = new FormGroup({ password: this.password });
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});

  protected submit(): void {
    if (this.password.invalid) {
      this.password.markAsTouched();
      return;
    }
    const user = this.user();
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.serverErrors.set({});
    this.userService.resetPassword(user.id, this.password.value).subscribe({
      next: (response) => {
        this.submitting.set(false);
        this.toast.success(response.message);
        this.saved.emit();
      },
      error: (error) => {
        this.submitting.set(false);
        this.serverErrors.set(apiFieldErrors(error));
        this.errorMessage.set(apiErrorMessage(error, 'Unable to reset password.'));
      },
    });
  }
}
