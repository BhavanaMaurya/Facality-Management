import { Component, inject, OnInit, signal } from '@angular/core';
import { CATEGORY_LABELS, PermissionModuleDef, Role } from '../../../core/models/role.model';
import { AuthService } from '../../../core/services/auth.service';
import { ConfirmService } from '../../../core/services/confirm.service';
import { RoleService } from '../../../core/services/role.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { RoleFormComponent } from '../role-form/role-form.component';
import { RolePermissionsComponent } from '../role-permissions/role-permissions.component';

@Component({
  selector: 'app-role-list',
  imports: [RoleFormComponent, RolePermissionsComponent],
  templateUrl: './role-list.component.html',
})
export class RoleListComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly roleService = inject(RoleService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);

  protected readonly categoryLabels = CATEGORY_LABELS;
  protected readonly canManage = this.auth.can('ROLE_MANAGE');
  protected readonly roles = signal<Role[]>([]);
  protected readonly catalogue = signal<PermissionModuleDef[]>([]);
  protected readonly loading = signal(true);
  protected readonly busyId = signal<number | null>(null);
  protected readonly formOpen = signal(false);
  protected readonly editing = signal<Role | null>(null);
  protected readonly permissionsRole = signal<Role | null>(null);

  ngOnInit(): void {
    this.roleService.catalogue().subscribe({ next: (modules) => this.catalogue.set(modules) });
    this.load();
  }

  /** Rank rule: only roles ranked below the current user's own can be changed; the system role never. */
  protected manageable(role: Role): boolean {
    const me = this.auth.user();
    return this.canManage && !role.system && !!me && role.level > me.role.level;
  }

  protected openCreate(): void {
    this.editing.set(null);
    this.formOpen.set(true);
  }

  protected openEdit(role: Role): void {
    this.editing.set(role);
    this.formOpen.set(true);
  }

  /** A new role starts without permissions, so continue straight to its permissions. */
  protected onSaved(role: Role, created: boolean): void {
    this.formOpen.set(false);
    this.load();
    if (created) {
      this.permissionsRole.set(role);
    }
  }

  protected onPermissionsSaved(): void {
    this.permissionsRole.set(null);
    this.load();
  }

  protected async toggleStatus(role: Role): Promise<void> {
    const activate = !role.active;
    const confirmed = await this.confirm.ask({
      title: activate ? 'Activate role?' : 'Deactivate role?',
      message: activate
        ? `${role.name} can be assigned to users again.`
        : `${role.name} can no longer be assigned. The ${role.userCount} user(s) who have it keep it and keep their access.`,
      confirmText: activate ? 'Activate' : 'Deactivate',
      danger: !activate,
    });
    if (!confirmed) return;

    this.busyId.set(role.id);
    this.roleService.setStatus(role.id, activate).subscribe({
      next: () => {
        this.toast.success(`${role.name} ${activate ? 'activated' : 'deactivated'}.`);
        this.busyId.set(null);
        this.load();
      },
      error: (error) => this.fail(error),
    });
  }

  protected async remove(role: Role): Promise<void> {
    if (role.userCount > 0) {
      this.toast.info(`${role.userCount} user(s) still have ${role.name}. Move them to another role first, or deactivate it.`);
      return;
    }
    const confirmed = await this.confirm.ask({
      title: 'Delete role?',
      message: `${role.name} and its permissions will be permanently deleted.`,
      confirmText: 'Delete',
      danger: true,
    });
    if (!confirmed) return;

    this.busyId.set(role.id);
    this.roleService.delete(role.id).subscribe({
      next: () => {
        this.toast.success(`${role.name} deleted.`);
        this.busyId.set(null);
        this.load();
      },
      error: (error) => this.fail(error),
    });
  }

  private load(): void {
    this.roleService.list().subscribe({
      next: (roles) => {
        this.roles.set(roles);
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.toast.error(apiErrorMessage(error, 'Unable to load roles.'));
      },
    });
  }

  private fail(error: unknown): void {
    this.busyId.set(null);
    this.toast.error(apiErrorMessage(error));
  }
}
