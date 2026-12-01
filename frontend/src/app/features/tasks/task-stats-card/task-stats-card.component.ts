import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TaskStats } from '../../../core/models/task.model';
import { AuthService } from '../../../core/services/auth.service';
import { TaskService } from '../../../core/services/task.service';

/** Dashboard summary: open and overdue work assigned to the user, and work waiting for their review. */
@Component({
  selector: 'app-task-stats-card',
  imports: [RouterLink],
  template: `
    @if (stats(); as s) {
      <section class="card p-5">
        <div class="flex items-center justify-between gap-3">
          <h2 class="text-base font-semibold text-slate-900">Tasks</h2>
          <a routerLink="/tasks" class="text-sm font-semibold text-primary hover:text-primary-hover">Open tasks</a>
        </div>
        <div class="mt-4 grid grid-cols-2 gap-3" [class.sm:grid-cols-4]="canAssign()" [class.sm:grid-cols-3]="!canAssign()">
          <a routerLink="/tasks" class="rounded-xl bg-background p-3 transition hover:bg-accent/50">
            <p class="text-2xl font-bold text-slate-900">{{ s.assignedOpen }}</p>
            <p class="text-xs text-slate-500">To do</p>
          </a>
          <a routerLink="/tasks" [queryParams]="{ overdue: true }" class="rounded-xl p-3 transition" [class]="s.assignedOverdue ? 'bg-red-50 hover:bg-red-100' : 'bg-background hover:bg-accent/50'">
            <p class="text-2xl font-bold" [class.text-red-600]="s.assignedOverdue" [class.text-slate-900]="!s.assignedOverdue">{{ s.assignedOverdue }}</p>
            <p class="text-xs text-slate-500">Overdue</p>
          </a>
          <a routerLink="/tasks" class="rounded-xl p-3 transition" [class]="s.dueSoon ? 'bg-amber-50 hover:bg-amber-100' : 'bg-background hover:bg-accent/50'">
            <p class="text-2xl font-bold text-slate-900">{{ s.dueSoon }}</p>
            <p class="text-xs text-slate-500">Due in 3 days</p>
          </a>
          @if (canAssign()) {
            <a routerLink="/tasks" [queryParams]="{ tab: 'created', status: 'SUBMITTED' }" class="rounded-xl p-3 transition" [class]="s.toReview ? 'bg-amber-50 hover:bg-amber-100' : 'bg-background hover:bg-accent/50'">
              <p class="text-2xl font-bold text-slate-900">{{ s.toReview }}</p>
              <p class="text-xs text-slate-500">To review{{ s.createdOverdue ? ' · ' + s.createdOverdue + ' overdue' : '' }}</p>
            </a>
          }
        </div>
      </section>
    }
  `,
})
export class TaskStatsCardComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly taskService = inject(TaskService);

  protected readonly stats = signal<TaskStats | null>(null);
  protected readonly canAssign = computed(
    () => this.auth.can('TASK_ASSIGN') && ['ALL', 'DEPARTMENT'].includes(this.auth.scope('TASK') ?? ''),
  );

  ngOnInit(): void {
    // A failed load only hides the card.
    this.taskService.stats().subscribe({ next: (stats) => this.stats.set(stats), error: () => undefined });
  }
}
