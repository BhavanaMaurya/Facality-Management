import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Page } from '../../../core/models/page.model';
import {
  MyTask,
  TASK_PRIORITIES,
  TASK_PRIORITY_BADGES,
  TASK_PRIORITY_LABELS,
  TASK_STATUS_BADGES,
  TASK_STATUS_LABELS,
  TASK_STATUSES,
  TaskDetail,
  TaskPriority,
  TaskStatus,
  TaskSummary,
} from '../../../core/models/task.model';
import { AuthService } from '../../../core/services/auth.service';
import { TaskService } from '../../../core/services/task.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { TaskFormComponent } from '../task-form/task-form.component';
import { dueLabel } from '../task-utils';

type Tab = 'mine' | 'created' | 'all';
type View = 'list' | 'board';

/** Board columns; reopened work sits with work to do. */
const BOARD: { title: string; statuses: TaskStatus[] }[] = [
  { title: 'To do', statuses: ['TODO', 'REOPENED'] },
  { title: 'In progress', statuses: ['IN_PROGRESS'] },
  { title: 'Submitted', statuses: ['SUBMITTED'] },
  { title: 'Completed', statuses: ['COMPLETED'] },
];

@Component({
  selector: 'app-task-list',
  imports: [FormsModule, DatePipe, RouterLink, TaskFormComponent],
  templateUrl: './task-list.component.html',
})
export class TaskListComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly taskService = inject(TaskService);
  private readonly toast = inject(ToastService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly statuses = TASK_STATUSES;
  protected readonly priorities = TASK_PRIORITIES;
  protected readonly statusLabels = TASK_STATUS_LABELS;
  protected readonly statusBadges = TASK_STATUS_BADGES;
  protected readonly priorityLabels = TASK_PRIORITY_LABELS;
  protected readonly priorityBadges = TASK_PRIORITY_BADGES;
  protected readonly dueLabel = dueLabel;
  protected readonly board = BOARD;

  /** Assigning needs TASK_ASSIGN and a scope that reaches other people. */
  protected readonly canAssign = computed(
    () => this.auth.can('TASK_ASSIGN') && ['ALL', 'DEPARTMENT'].includes(this.auth.scope('TASK') ?? ''),
  );
  protected readonly canOversee = computed(() => ['ALL', 'DEPARTMENT'].includes(this.auth.scope('TASK') ?? ''));

  protected readonly tab = signal<Tab>('mine');
  protected readonly view = signal<View>('list');
  protected readonly mine = signal<Page<MyTask> | null>(null);
  protected readonly tasks = signal<Page<TaskSummary> | null>(null);
  protected readonly loading = signal(true);
  protected readonly formOpen = signal(false);

  protected status: TaskStatus | '' = '';
  protected priority: TaskPriority | '' = '';
  protected overdue = false;
  protected search = '';
  protected pageIndex = 0;
  private searchTimer?: ReturnType<typeof setTimeout>;

  protected readonly columns = computed(() => {
    const rows = this.mine()?.content ?? [];
    return BOARD.map((column) => ({ ...column, rows: rows.filter((r) => column.statuses.includes(r.status)) }));
  });

  ngOnInit(): void {
    const params = this.route.snapshot.queryParamMap;
    const tab = params.get('tab') as Tab | null;
    if (tab === 'created' && this.canAssign()) this.tab.set('created');
    else if (tab === 'all' && this.canOversee()) this.tab.set('all');
    this.status = (params.get('status') as TaskStatus | null) ?? '';
    this.overdue = params.get('overdue') === 'true';
    this.load();
  }

  protected selectTab(tab: Tab): void {
    if (this.tab() === tab) return;
    this.tab.set(tab);
    this.status = '';
    this.overdue = false;
    this.pageIndex = 0;
    this.syncUrl();
    this.load();
  }

  protected setView(view: View): void {
    this.view.set(view);
    this.pageIndex = 0;
    this.load();
  }

  protected applyFilters(): void {
    this.pageIndex = 0;
    this.syncUrl();
    this.load();
  }

  protected onSearch(): void {
    clearTimeout(this.searchTimer);
    this.searchTimer = setTimeout(() => this.applyFilters(), 300);
  }

  protected goToPage(index: number): void {
    this.pageIndex = index;
    this.load();
  }

  protected onCreated(task: TaskDetail): void {
    this.formOpen.set(false);
    this.router.navigate(['/tasks', task.id]);
  }

  protected isPast(date: string): boolean {
    return dueLabel(date).endsWith('overdue');
  }

  /** Share of assignees in a state, for the progress bar. */
  protected percent(task: TaskSummary, count: number): number {
    return task.progress.total ? (count / task.progress.total) * 100 : 0;
  }

  private syncUrl(): void {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { tab: this.tab() === 'mine' ? null : this.tab(), status: this.status || null, overdue: this.overdue || null },
      replaceUrl: true,
    });
  }

  private load(): void {
    this.loading.set(true);
    const board = this.tab() === 'mine' && this.view() === 'board';
    const filters = {
      status: board ? '' as const : this.status,
      priority: this.priority,
      overdue: this.overdue,
      search: this.search,
      page: board ? 0 : this.pageIndex,
      size: board ? 100 : 10,
    };
    const error = (e: unknown) => {
      this.loading.set(false);
      this.toast.error(apiErrorMessage(e, 'Unable to load tasks.'));
    };
    if (this.tab() === 'mine') {
      this.taskService.assignedToMe(filters).subscribe({
        next: (page) => {
          this.mine.set(page);
          this.loading.set(false);
        },
        error,
      });
    } else {
      this.taskService.list(this.tab() === 'created', filters).subscribe({
        next: (page) => {
          this.tasks.set(page);
          this.loading.set(false);
        },
        error,
      });
    }
  }
}
