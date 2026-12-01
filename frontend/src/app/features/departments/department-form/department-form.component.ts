import { Component, computed, inject, input, OnInit, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Department } from '../../../core/models/department.model';
import { DepartmentService } from '../../../core/services/department.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage, apiFieldErrors } from '../../../core/utils/api-error';
import { ModalComponent } from '../../../shared/components/modal/modal.component';

type Field = 'name' | 'code' | 'description';

@Component({
  selector: 'app-department-form',
  imports: [ReactiveFormsModule, ModalComponent],
  templateUrl: './department-form.component.html',
})
export class DepartmentFormComponent implements OnInit {
  private readonly departmentService = inject(DepartmentService);
  private readonly toast = inject(ToastService);

  readonly department = input<Department | null>(null);
  readonly saved = output<Department>();
  readonly closed = output<void>();

  protected readonly isEdit = computed(() => !!this.department());
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});

  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    code: ['', [Validators.required, Validators.pattern(/^[A-Za-z0-9_-]{2,20}$/)]],
    description: ['', Validators.maxLength(500)],
  });

  ngOnInit(): void {
    const department = this.department();
    if (department) {
      this.form.patchValue({ ...department, description: department.description ?? '' });
    }
  }

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const payload = { name: value.name.trim(), code: value.code.trim(), description: value.description.trim() || null };
    const existing = this.department();
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.serverErrors.set({});

    const request = existing
      ? this.departmentService.update(existing.id, payload)
      : this.departmentService.create(payload);
    request.subscribe({
      next: (department) => {
        this.submitting.set(false);
        this.toast.success(existing ? 'Department updated.' : `${department.name} created.`);
        this.saved.emit(department);
      },
      error: (error) => {
        this.submitting.set(false);
        this.serverErrors.set(apiFieldErrors(error));
        this.errorMessage.set(apiErrorMessage(error, 'Unable to save department.'));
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
