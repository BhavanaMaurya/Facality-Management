import { Component, inject, OnInit, signal } from '@angular/core';
import { LeaveType } from '../../../core/models/leave.model';
import { Role } from '../../../core/models/role.model';
import { ConfirmService } from '../../../core/services/confirm.service';
import { LeaveTypeService } from '../../../core/services/leave-type.service';
import { RoleService } from '../../../core/services/role.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { LeaveTypeFormComponent } from '../leave-type-form/leave-type-form.component';

@Component({
  selector: 'app-leave-type-list',
  imports: [LeaveTypeFormComponent],
  templateUrl: './leave-type-list.component.html',
})
export class LeaveTypeListComponent implements OnInit {
  private readonly leaveTypeService = inject(LeaveTypeService);
  private readonly roleService = inject(RoleService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);

  protected readonly types = signal<LeaveType[]>([]);
  protected readonly roles = signal<Role[]>([]);
  protected readonly loading = signal(true);
  protected readonly busyId = signal<number | null>(null);
  protected readonly formOpen = signal(false);
  protected readonly editing = signal<LeaveType | null>(null);

  ngOnInit(): void {
    // Inactive roles are listed too, so their existing quotas are kept on save.
    this.roleService.list().subscribe({
      next: (roles) => this.roles.set(roles.filter((role) => !role.system)),
      error: (error) => this.toast.error(apiErrorMessage(error, 'Unable to load roles for quotas.')),
    });
    this.load();
  }

  protected openCreate(): void {
    this.editing.set(null);
    this.formOpen.set(true);
  }

  protected openEdit(type: LeaveType): void {
    this.editing.set(type);
    this.formOpen.set(true);
  }

  protected onSaved(): void {
    this.formOpen.set(false);
    this.load();
  }

  protected async toggleStatus(type: LeaveType): Promise<void> {
    const activate = !type.active;
    const confirmed = await this.confirm.ask({
      title: activate ? 'Activate leave type?' : 'Deactivate leave type?',
      message: activate
        ? `People can apply for ${type.name} again.`
        : `Nobody can apply for ${type.name}. Existing requests are not affected.`,
      confirmText: activate ? 'Activate' : 'Deactivate',
      danger: !activate,
    });
    if (!confirmed) return;

    this.busyId.set(type.id);
    this.leaveTypeService.setStatus(type.id, activate).subscribe({
      next: () => {
        this.toast.success(`${type.name} ${activate ? 'activated' : 'deactivated'}.`);
        this.busyId.set(null);
        this.load();
      },
      error: (error) => this.fail(error),
    });
  }

  protected async remove(type: LeaveType): Promise<void> {
    const confirmed = await this.confirm.ask({
      title: 'Delete leave type?',
      message: `${type.name} will be permanently deleted. Types already used in leave requests can only be deactivated.`,
      confirmText: 'Delete',
      danger: true,
    });
    if (!confirmed) return;

    this.busyId.set(type.id);
    this.leaveTypeService.delete(type.id).subscribe({
      next: () => {
        this.toast.success(`${type.name} deleted.`);
        this.busyId.set(null);
        this.load();
      },
      error: (error) => this.fail(error),
    });
  }

  private load(): void {
    this.leaveTypeService.list().subscribe({
      next: (types) => {
        this.types.set(types);
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.toast.error(apiErrorMessage(error, 'Unable to load leave types.'));
      },
    });
  }

  private fail(error: unknown): void {
    this.busyId.set(null);
    this.toast.error(apiErrorMessage(error));
  }
}
