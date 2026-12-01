import { RouterLink } from '@angular/router';
import { DatePipe } from '@angular/common';
import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { debounceTime, Subject } from 'rxjs';
import { Department } from '../../../core/models/department.model';
import { Page } from '../../../core/models/page.model';
import { CATEGORY_LABELS, RoleCategory, RoleSummary } from '../../../core/models/role.model';
import { User } from '../../../core/models/user.model';
import { AuthService } from '../../../core/services/auth.service';
import { ConfirmService } from '../../../core/services/confirm.service';
import { DepartmentService } from '../../../core/services/department.service';
import { RoleService } from '../../../core/services/role.service';
import { ToastService } from '../../../core/services/toast.service';
import { UserService } from '../../../core/services/user.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { ResetPasswordComponent } from '../reset-password/reset-password.component';
import { UserFormComponent } from '../user-form/user-form.component';

@Component({
  selector: 'app-user-list',
  imports: [FormsModule, DatePipe, RouterLink, UserFormComponent, ResetPasswordComponent],
  templateUrl: './user-list.component.html',
})
export class UserListComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly userService = inject(UserService);
  private readonly departmentService = inject(DepartmentService);
  private readonly roleService = inject(RoleService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly categoryLabels = CATEGORY_LABELS;
  protected readonly categories: RoleCategory[] = ['STAFF', 'STUDENT'];
  protected readonly roleOptions = signal<RoleSummary[]>([]);
  protected readonly showDepartmentFilter = this.auth.scope('USER') === 'ALL';

  protected readonly page = signal<Page<User> | null>(null);
  protected readonly departments = signal<Department[]>([]);
  protected readonly loading = signal(true);
  protected readonly busyId = signal<number | null>(null);
  protected readonly formOpen = signal(false);
  protected readonly editing = signal<User | null>(null);
  protected readonly resetting = signal<User | null>(null);

  protected search = '';
  protected roleId: number | null = null;
  protected category: RoleCategory | '' = '';
  protected departmentId: number | null = null;
  protected status: '' | 'active' | 'inactive' = '';
  protected pageIndex = 0;
  private readonly searchChanges = new Subject<void>();

  protected readonly rangeLabel = computed(() => {
    const page = this.page();
    if (!page || page.totalElements === 0) {
      return '0 users';
    }
    const start = page.page * page.size + 1;
    const end = start + page.content.length - 1;
    return `${start}–${end} of ${page.totalElements}`;
  });

  ngOnInit(): void {
    this.searchChanges.pipe(debounceTime(300), takeUntilDestroyed(this.destroyRef)).subscribe(() => this.applyFilters());
    this.departmentService.list().subscribe({ next: (departments) => this.departments.set(departments) });
    this.loadRoleOptions();
    this.load();
  }

  protected onSearch(): void {
    this.searchChanges.next();
  }

  protected applyFilters(): void {
    this.pageIndex = 0;
    this.load();
  }

  protected goToPage(index: number): void {
    this.pageIndex = index;
    this.load();
  }

  protected openCreate(): void {
    this.editing.set(null);
    this.formOpen.set(true);
  }

  protected openEdit(user: User): void {
    this.editing.set(user);
    this.formOpen.set(true);
  }

  protected onSaved(): void {
    this.formOpen.set(false);
    this.load();
  }

  protected async toggleStatus(user: User): Promise<void> {
    const activate = !user.active;
    const confirmed = await this.confirm.ask({
      title: activate ? 'Activate user?' : 'Deactivate user?',
      message: activate
        ? `${user.fullName} will be able to sign in again.`
        : `${user.fullName} will be signed out and won't be able to sign in until reactivated.`,
      confirmText: activate ? 'Activate' : 'Deactivate',
      danger: !activate,
    });
    if (!confirmed) return;

    this.busyId.set(user.id);
    this.userService.setStatus(user.id, activate).subscribe({
      next: () => {
        this.toast.success(`${user.fullName} ${activate ? 'activated' : 'deactivated'}.`);
        this.busyId.set(null);
        this.load();
      },
      error: (error) => this.fail(error),
    });
  }

  protected resetPassword(user: User): void {
    this.resetting.set(user);
  }

  protected onPasswordReset(): void {
    this.resetting.set(null);
    this.load();
  }

  protected async remove(user: User): Promise<void> {
    const confirmed = await this.confirm.ask({
      title: 'Delete user?',
      message: `${user.fullName} will be permanently deleted. This cannot be undone. Consider deactivating instead.`,
      confirmText: 'Delete',
      danger: true,
    });
    if (!confirmed) return;

    this.busyId.set(user.id);
    this.userService.delete(user.id).subscribe({
      next: () => {
        this.toast.success(`${user.fullName} deleted.`);
        this.busyId.set(null);
        if (this.page()?.content.length === 1 && this.pageIndex > 0) {
          this.pageIndex--;
        }
        this.load();
      },
      error: (error) => this.fail(error),
    });
  }

  /** Badge colour by rank: Admin, one-per-department heads (HOD), other staff, students. */
  protected roleBadge(user: User): string {
    const role = user.role;
    if (role.level === 1) return 'badge bg-slate-800 text-white';
    if (role.onePerDepartment) return 'badge bg-primary text-white';
    return role.category === 'STAFF' ? 'badge bg-accent text-primary-dark' : 'badge bg-slate-100 text-slate-700';
  }

  protected hasAnyAction(user: User): boolean {
    return (
      this.canSeeAttendance(user) ||
      (['USER_UPDATE', 'USER_STATUS', 'USER_RESET_PASSWORD', 'USER_DELETE'] as const).some((p) => this.auth.canManage(p, user))
    );
  }

  /** Attendance is kept for everyone except the Admin (top-level) role. */
  protected canSeeAttendance(user: User): boolean {
    return user.role.level > 1 && this.auth.covers('ATTENDANCE', user);
  }

  private load(): void {
    this.loading.set(true);
    this.userService
      .list({
        search: this.search,
        roleId: this.roleId,
        category: this.category,
        departmentId: this.departmentId,
        active: this.status === '' ? null : this.status === 'active',
        page: this.pageIndex,
        size: 10,
      })
      .subscribe({
        next: (page) => {
          this.page.set(page);
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.toast.error(apiErrorMessage(error, 'Unable to load users.'));
        },
      });
  }

  /** The full role list needs ROLE_ALL; user managers can at least filter by the roles they assign. */
  private loadRoleOptions(): void {
    const roles = this.auth.can('ROLE_ALL')
      ? this.roleService.list()
      : this.auth.hasAny('USER_CREATE', 'USER_UPDATE')
        ? this.roleService.assignable()
        : null;
    roles?.subscribe({ next: (list) => this.roleOptions.set(list) });
  }

  private fail(error: unknown): void {
    this.busyId.set(null);
    this.toast.error(apiErrorMessage(error));
  }
}
