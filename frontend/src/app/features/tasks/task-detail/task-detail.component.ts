import { DatePipe } from '@angular/common';
import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import {
  TASK_FILE_ACCEPT,
  TASK_MAX_FILES,
  TASK_PRIORITY_BADGES,
  TASK_PRIORITY_LABELS,
  TASK_STATUS_ACTIONS,
  TASK_STATUS_BADGES,
  TASK_STATUS_LABELS,
  TASK_STATUSES,
  TaskAssignment,
  TaskAttachment,
  TaskDetail,
  TaskStatus,
  fileSize,
  taskFileError,
} from '../../../core/models/task.model';
import { ConfirmService } from '../../../core/services/confirm.service';
import { TaskService } from '../../../core/services/task.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { ModalComponent } from '../../../shared/components/modal/modal.component';
import { AddAssigneesComponent } from '../add-assignees/add-assignees.component';
import { TaskFormComponent } from '../task-form/task-form.component';
import { TaskThreadComponent } from '../task-thread/task-thread.component';
import { dueLabel, showFile } from '../task-utils';

interface StatusDialog {
  assignment: TaskAssignment;
  status: TaskStatus;
}

@Component({
  selector: 'app-task-detail',
  imports: [DatePipe, FormsModule, RouterLink, ModalComponent, TaskFormComponent, AddAssigneesComponent, TaskThreadComponent],
  templateUrl: './task-detail.component.html',
})
export class TaskDetailComponent implements OnInit {
  private readonly taskService = inject(TaskService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly statusLabels = TASK_STATUS_LABELS;
  protected readonly statusBadges = TASK_STATUS_BADGES;
  protected readonly statusActions = TASK_STATUS_ACTIONS;
  protected readonly priorityLabels = TASK_PRIORITY_LABELS;
  protected readonly priorityBadges = TASK_PRIORITY_BADGES;
  protected readonly statuses = TASK_STATUSES;
  protected readonly accept = TASK_FILE_ACCEPT;
  protected readonly maxFiles = TASK_MAX_FILES;
  protected readonly fileSize = fileSize;
  protected readonly dueLabel = dueLabel;

  protected readonly task = signal<TaskDetail | null>(null);
  protected readonly loading = signal(true);
  protected readonly notFound = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly editOpen = signal(false);
  protected readonly addOpen = signal(false);
  protected readonly uploading = signal(false);
  /** Assignment whose work is open in the side dialog (creator / overseer view). */
  protected readonly openId = signal<number | null>(null);
  protected readonly statusDialog = signal<StatusDialog | null>(null);
  protected readonly filter = signal<TaskStatus | 'OVERDUE' | ''>('');
  protected remark = '';

  protected readonly mine = computed(() => {
    const t = this.task();
    return t?.assignments.find((a) => a.id === t.myAssignmentId) ?? null;
  });
  /** Everyone else's work the user may see (creator, or overseer in scope). */
  protected readonly others = computed(() => {
    const t = this.task();
    return t ? t.assignments.filter((a) => a.id !== t.myAssignmentId) : [];
  });
  protected readonly filtered = computed(() => {
    const f = this.filter();
    return this.others().filter((a) => !f || (f === 'OVERDUE' ? a.overdue : a.status === f));
  });
  protected readonly opened = computed(() => this.task()?.assignments.find((a) => a.id === this.openId()) ?? null);

  ngOnInit(): void {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      this.task.set(null);
      this.load(Number(params.get('id')));
    });
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const id = Number(params.get('assignment'));
      if (id) this.openId.set(id);
    });
  }

  protected reload(): void {
    const t = this.task();
    if (t) this.load(t.id);
  }

  protected openWork(a: TaskAssignment): void {
    this.openId.set(a.id);
  }

  protected closeWork(): void {
    this.openId.set(null);
    if (this.route.snapshot.queryParamMap.has('assignment')) {
      this.router.navigate([], { relativeTo: this.route, queryParams: {}, replaceUrl: true });
    }
  }

  /** Submitting takes an optional note and reopening a required one; other moves happen at once. */
  protected move(assignment: TaskAssignment, status: TaskStatus): void {
    if (status === 'SUBMITTED' || status === 'REOPENED') {
      this.remark = '';
      this.statusDialog.set({ assignment, status });
      return;
    }
    this.changeStatus(assignment, status, null);
  }

  protected confirmStatus(): void {
    const dialog = this.statusDialog();
    if (!dialog) return;
    if (dialog.status === 'REOPENED' && !this.remark.trim()) return;
    this.changeStatus(dialog.assignment, dialog.status, this.remark.trim() || null);
  }

  protected async remove(a: TaskAssignment): Promise<void> {
    const confirmed = await this.confirm.ask({
      title: `Take ${a.assignee.fullName} off this task?`,
      message: 'Their status, comments and files for this task are deleted.',
      confirmText: 'Remove',
      danger: true,
    });
    if (!confirmed) return;
    this.taskService.removeAssignee(a.id).subscribe({
      next: (task) => {
        if (this.openId() === a.id) this.closeWork();
        this.task.set(task);
        this.toast.success(`${a.assignee.fullName} removed.`);
      },
      error: (error) => this.toast.error(apiErrorMessage(error)),
    });
  }

  protected async deleteTask(): Promise<void> {
    const t = this.task();
    if (!t) return;
    const confirmed = await this.confirm.ask({
      title: 'Delete this task?',
      message: `“${t.title}” and all its comments and files are deleted. People with open work are told.`,
      confirmText: 'Delete task',
      danger: true,
    });
    if (!confirmed) return;
    this.taskService.delete(t.id).subscribe({
      next: () => {
        this.toast.success('Task deleted.');
        this.router.navigate(['/tasks'], { queryParams: { tab: 'created' } });
      },
      error: (error) => this.toast.error(apiErrorMessage(error)),
    });
  }

  protected onSaved(task: TaskDetail): void {
    this.editOpen.set(false);
    this.addOpen.set(false);
    this.task.set(task);
  }

  protected uploadTaskFile(event: Event): void {
    const t = this.task();
    const inputEl = event.target as HTMLInputElement;
    const file = inputEl.files?.[0];
    inputEl.value = '';
    if (!t || !file) return;
    const error = taskFileError(file);
    if (error) {
      this.toast.error(error);
      return;
    }
    this.uploading.set(true);
    this.taskService.addTaskFile(t.id, file).subscribe({
      next: () => {
        this.uploading.set(false);
        this.reload();
      },
      error: (e) => {
        this.uploading.set(false);
        this.toast.error(apiErrorMessage(e));
      },
    });
  }

  protected openFile(file: TaskAttachment): void {
    this.taskService.downloadFile(file.id).subscribe({
      next: (blob) => showFile(blob, file),
      error: (error) => this.toast.error(apiErrorMessage(error, 'Unable to open the file.')),
    });
  }

  protected async deleteFile(file: TaskAttachment): Promise<void> {
    const confirmed = await this.confirm.ask({
      title: 'Remove file?',
      message: `${file.fileName} will be deleted.`,
      confirmText: 'Remove',
      danger: true,
    });
    if (!confirmed) return;
    this.taskService.deleteFile(file.id).subscribe({
      next: () => this.reload(),
      error: (error) => this.toast.error(apiErrorMessage(error)),
    });
  }

  protected percent(count: number): number {
    const total = this.task()?.progress.total ?? 0;
    return total ? (count / total) * 100 : 0;
  }

  protected actionClass(status: TaskStatus): string {
    return status === 'REOPENED' ? 'btn-secondary' : 'btn-primary';
  }

  private changeStatus(assignment: TaskAssignment, status: TaskStatus, remark: string | null): void {
    this.busy.set(true);
    this.taskService.changeStatus(assignment.id, status, remark).subscribe({
      next: () => {
        this.busy.set(false);
        this.statusDialog.set(null);
        this.toast.success(`Moved to ${TASK_STATUS_LABELS[status].toLowerCase()}.`);
        this.reload();
      },
      error: (error) => {
        this.busy.set(false);
        this.toast.error(apiErrorMessage(error));
        this.reload();
      },
    });
  }

  private load(id: number): void {
    this.loading.set(true);
    this.notFound.set(null);
    this.taskService.get(id).subscribe({
      next: (task) => {
        this.task.set(task);
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.notFound.set(apiErrorMessage(error, 'Unable to load the task.'));
      },
    });
  }
}
