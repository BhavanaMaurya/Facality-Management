import { Component, inject, OnInit, signal } from '@angular/core';
import { Department } from '../../../core/models/department.model';
import { AuthService } from '../../../core/services/auth.service';
import { ConfirmService } from '../../../core/services/confirm.service';
import { DepartmentService } from '../../../core/services/department.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { DepartmentFormComponent } from '../department-form/department-form.component';

@Component({
  selector: 'app-department-list',
  imports: [DepartmentFormComponent],
  templateUrl: './department-list.component.html',
})
export class DepartmentListComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly departmentService = inject(DepartmentService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);

  /** DEPARTMENT_MANAGE only works together with DEPARTMENT_ALL. */
  protected readonly canManage = this.auth.can('DEPARTMENT_MANAGE') && this.auth.scope('DEPARTMENT') === 'ALL';
  protected readonly departments = signal<Department[]>([]);
  protected readonly loading = signal(true);
  protected readonly busyId = signal<number | null>(null);
  protected readonly formOpen = signal(false);
  protected readonly editing = signal<Department | null>(null);

  ngOnInit(): void {
    this.load();
  }

  protected openCreate(): void {
    this.editing.set(null);
    this.formOpen.set(true);
  }

  protected openEdit(department: Department): void {
    this.editing.set(department);
    this.formOpen.set(true);
  }

  protected onSaved(): void {
    this.formOpen.set(false);
    this.load();
  }

  protected async toggleStatus(department: Department): Promise<void> {
    const activate = !department.active;
    const confirmed = await this.confirm.ask({
      title: activate ? 'Activate department?' : 'Deactivate department?',
      message: activate
        ? `New users can be added to ${department.name} again.`
        : `No new users can be added to ${department.name}. Existing users are not affected.`,
      confirmText: activate ? 'Activate' : 'Deactivate',
      danger: !activate,
    });
    if (!confirmed) return;

    this.busyId.set(department.id);
    this.departmentService.setStatus(department.id, activate).subscribe({
      next: () => {
        this.toast.success(`${department.name} ${activate ? 'activated' : 'deactivated'}.`);
        this.busyId.set(null);
        this.load();
      },
      error: (error) => this.fail(error),
    });
  }

  protected async remove(department: Department): Promise<void> {
    const confirmed = await this.confirm.ask({
      title: 'Delete department?',
      message: `${department.name} will be permanently deleted. Departments that still have users cannot be deleted.`,
      confirmText: 'Delete',
      danger: true,
    });
    if (!confirmed) return;

    this.busyId.set(department.id);
    this.departmentService.delete(department.id).subscribe({
      next: () => {
        this.toast.success(`${department.name} deleted.`);
        this.busyId.set(null);
        this.load();
      },
      error: (error) => this.fail(error),
    });
  }

  private load(): void {
    this.departmentService.list().subscribe({
      next: (departments) => {
        this.departments.set(departments);
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.toast.error(apiErrorMessage(error, 'Unable to load departments.'));
      },
    });
  }

  private fail(error: unknown): void {
    this.busyId.set(null);
    this.toast.error(apiErrorMessage(error));
  }
}
