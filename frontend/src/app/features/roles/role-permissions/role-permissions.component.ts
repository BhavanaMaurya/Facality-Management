import { Component, computed, inject, input, OnInit, output, signal } from '@angular/core';
import { Permission, PermissionScope, SCOPE_RANK } from '../../../core/models/auth.model';
import { PermissionItem, PermissionModuleDef, Role } from '../../../core/models/role.model';
import { AuthService } from '../../../core/services/auth.service';
import { ConfirmService } from '../../../core/services/confirm.service';
import { RoleService } from '../../../core/services/role.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { ModalComponent } from '../../../shared/components/modal/modal.component';

type ScopeChoice = PermissionScope | 'NONE';

const SCOPE_LABELS: Record<ScopeChoice, string> = { NONE: 'None', SELF: 'Self', DEPARTMENT: 'Department', ALL: 'All' };

/**
 * Per module: one access level (None / Self / Department / All) plus action checkboxes. Mirrors the backend rules:
 * a level includes the lower ones, actions need a level, and nobody can add what their own role does not hold.
 */
@Component({
  selector: 'app-role-permissions',
  imports: [ModalComponent],
  templateUrl: './role-permissions.component.html',
})
export class RolePermissionsComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly roleService = inject(RoleService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);

  readonly role = input.required<Role>();
  readonly catalogue = input.required<PermissionModuleDef[]>();
  readonly readonly = input(false);
  readonly saved = output<void>();
  readonly closed = output<void>();

  protected readonly scopeLabels = SCOPE_LABELS;
  protected readonly selected = signal<Set<Permission>>(new Set());
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  private original = new Set<Permission>();

  protected readonly dirty = computed(() => {
    const selected = this.selected();
    return selected.size !== this.original.size || [...selected].some((p) => !this.original.has(p));
  });

  ngOnInit(): void {
    this.original = new Set(this.role().permissions);
    this.selected.set(new Set(this.original));
  }

  protected scopeOptions(module: PermissionModuleDef): ScopeChoice[] {
    const levels = module.scopes.map((s) => s.scopeLevel!).sort((a, b) => SCOPE_RANK[a] - SCOPE_RANK[b]);
    return ['NONE', ...levels];
  }

  protected scopeOf(module: PermissionModuleDef): ScopeChoice {
    let best: ScopeChoice = 'NONE';
    for (const scope of module.scopes) {
      if (this.selected().has(scope.code) && (best === 'NONE' || SCOPE_RANK[scope.scopeLevel!] > SCOPE_RANK[best])) {
        best = scope.scopeLevel!;
      }
    }
    return best;
  }

  /** The chosen level and the levels it implies must all be either kept from before or held by the editor. */
  protected canChoose(module: PermissionModuleDef, choice: ScopeChoice): boolean {
    if (this.readonly()) return false;
    return this.scopesUpTo(module, choice).every((code) => this.addable(code));
  }

  protected chooseScope(module: PermissionModuleDef, choice: ScopeChoice): void {
    const next = new Set(this.selected());
    module.scopes.forEach((s) => next.delete(s.code));
    this.scopesUpTo(module, choice).forEach((code) => next.add(code));
    for (const action of module.actions) {
      if (choice === 'NONE' || (action.requiresScope && !next.has(action.requiresScope))) {
        next.delete(action.code);
      }
    }
    this.selected.set(next);
  }

  protected actionDisabled(module: PermissionModuleDef, action: PermissionItem): boolean {
    return (
      this.readonly() ||
      this.scopeOf(module) === 'NONE' ||
      (!!action.requiresScope && !this.selected().has(action.requiresScope)) ||
      !this.addable(action.code)
    );
  }

  protected actionHint(module: PermissionModuleDef, action: PermissionItem): string | null {
    if (action.requiresScope && !this.selected().has(action.requiresScope)) {
      return 'Needs access level All';
    }
    if (this.scopeOf(module) !== 'NONE' && !this.addable(action.code)) {
      return 'Your own role does not have this';
    }
    return null;
  }

  protected toggleAction(code: Permission): void {
    const next = new Set(this.selected());
    if (next.has(code)) {
      next.delete(code);
    } else {
      next.add(code);
    }
    this.selected.set(next);
  }

  protected async save(): Promise<void> {
    const role = this.role();
    const confirmed = await this.confirm.ask({
      title: 'Save permissions?',
      message:
        role.userCount === 0
          ? `No users have ${role.name} yet.`
          : `This change affects ${role.userCount} user${role.userCount === 1 ? '' : 's'} with ${role.name}. Their access changes on their next action.`,
      confirmText: 'Save permissions',
    });
    if (!confirmed) return;

    this.submitting.set(true);
    this.errorMessage.set(null);
    this.roleService.setPermissions(role.id, [...this.selected()]).subscribe({
      next: (response) => {
        this.submitting.set(false);
        this.toast.success(`Permissions of ${role.name} saved. ${response.affectedUsers} user(s) affected.`);
        this.saved.emit();
      },
      error: (error) => {
        this.submitting.set(false);
        this.errorMessage.set(apiErrorMessage(error, 'Unable to save permissions.'));
      },
    });
  }

  /** Permissions the role already has can be kept; new ones must be held by the editor. */
  private addable(code: Permission): boolean {
    return this.original.has(code) || this.auth.can(code);
  }

  private scopesUpTo(module: PermissionModuleDef, choice: ScopeChoice): Permission[] {
    if (choice === 'NONE') return [];
    return module.scopes.filter((s) => SCOPE_RANK[s.scopeLevel!] <= SCOPE_RANK[choice]).map((s) => s.code);
  }
}
