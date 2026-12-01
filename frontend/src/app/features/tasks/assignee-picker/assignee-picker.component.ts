import { Component, computed, DestroyRef, effect, inject, input, model, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { debounceTime, Subject, switchMap } from 'rxjs';
import { TaskAssigneeOptions, TaskAssigneesPayload, TaskPerson } from '../../../core/models/task.model';
import { TaskService } from '../../../core/services/task.service';

type Mode = 'people' | 'group';

/**
 * Chooses who gets a task: people picked one by one, or everyone in a department and/or with a role.
 * Only people the user may assign to (ranked below, inside the task scope) are offered.
 */
@Component({
  selector: 'app-assignee-picker',
  imports: [FormsModule],
  templateUrl: './assignee-picker.component.html',
})
export class AssigneePickerComponent {
  private readonly taskService = inject(TaskService);

  readonly options = input.required<TaskAssigneeOptions>();
  /** Ids already on the task; shown as added and not selectable. */
  readonly existingIds = input<number[]>([]);
  readonly value = model<TaskAssigneesPayload>({});

  protected readonly mode = signal<Mode>('people');
  protected readonly search = signal('');
  protected readonly results = signal<TaskPerson[]>([]);
  protected readonly resultTotal = signal(0);
  protected readonly searching = signal(false);
  protected readonly selected = signal<TaskPerson[]>([]);
  protected readonly departmentId = signal<number | null>(null);
  protected readonly roleId = signal<number | null>(null);
  /** People matching the department/role choice; null while counting. */
  protected readonly groupCount = signal<number | null>(null);

  protected readonly selectedIds = computed(() => new Set(this.selected().map((p) => p.id)));
  protected readonly existing = computed(() => new Set(this.existingIds()));

  private readonly searches = new Subject<string>();
  private readonly groups = new Subject<{ departmentId: number | null; roleId: number | null }>();

  constructor() {
    const destroyRef = inject(DestroyRef);
    this.searches
      .pipe(
        debounceTime(250),
        switchMap((term) => this.taskService.assignableUsers(term)),
        takeUntilDestroyed(destroyRef),
      )
      .subscribe({
        next: (result) => {
          this.results.set(result.users);
          this.resultTotal.set(result.total);
          this.searching.set(false);
        },
        error: () => this.searching.set(false),
      });
    this.groups
      .pipe(
        debounceTime(150),
        switchMap((g) => this.taskService.assignableUsers('', g.departmentId, g.roleId)),
        takeUntilDestroyed(destroyRef),
      )
      .subscribe({ next: (result) => this.groupCount.set(result.total), error: () => this.groupCount.set(0) });

    // With a single department (department scope), it is the only choice.
    effect(() => {
      const departments = this.options().departments;
      if (departments.length === 1 && this.departmentId() == null) {
        this.departmentId.set(departments[0].id);
        this.emit();
      }
    });
    this.onSearch('');
  }

  protected setMode(mode: Mode): void {
    this.mode.set(mode);
    this.emit();
  }

  protected onSearch(term: string): void {
    this.search.set(term);
    this.searching.set(true);
    this.searches.next(term);
  }

  protected toggle(person: TaskPerson): void {
    if (this.existing().has(person.id)) return;
    this.selected.update((list) =>
      this.selectedIds().has(person.id) ? list.filter((p) => p.id !== person.id) : [...list, person],
    );
    this.emit();
  }

  /** Selects every result shown (at most 50). */
  protected selectAllShown(): void {
    const ids = this.selectedIds();
    const extra = this.results().filter((p) => !ids.has(p.id) && !this.existing().has(p.id));
    this.selected.update((list) => [...list, ...extra]);
    this.emit();
  }

  protected clearSelection(): void {
    this.selected.set([]);
    this.emit();
  }

  protected setDepartment(id: number | null): void {
    this.departmentId.set(id);
    this.emit();
  }

  protected setRole(id: number | null): void {
    this.roleId.set(id);
    this.emit();
  }

  private emit(): void {
    if (this.mode() === 'people') {
      this.value.set({ userIds: this.selected().map((p) => p.id) });
      return;
    }
    const departmentId = this.departmentId();
    const roleId = this.roleId();
    this.value.set({ departmentId, roleId });
    this.groupCount.set(null);
    if (departmentId != null || roleId != null) {
      this.groups.next({ departmentId, roleId });
    } else {
      this.groupCount.set(0);
    }
  }
}
