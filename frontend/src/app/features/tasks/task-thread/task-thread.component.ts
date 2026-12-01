import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  TASK_FILE_ACCEPT,
  TASK_STATUS_BADGES,
  TASK_STATUS_LABELS,
  TaskActivity,
  TaskAssignment,
  TaskAttachment,
  fileSize,
  taskFileError,
} from '../../../core/models/task.model';
import { AuthService } from '../../../core/services/auth.service';
import { ConfirmService } from '../../../core/services/confirm.service';
import { TaskService } from '../../../core/services/task.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { showFile } from '../task-utils';

/** One assignee's submitted files and the activity (comments and status changes) between them and the assigner. */
@Component({
  selector: 'app-task-thread',
  imports: [FormsModule, DatePipe],
  templateUrl: './task-thread.component.html',
})
export class TaskThreadComponent {
  protected readonly auth = inject(AuthService);
  private readonly taskService = inject(TaskService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);

  readonly assignment = input.required<TaskAssignment>();
  /** Files changed; the parent reloads the task. */
  readonly changed = output<void>();

  protected readonly statusLabels = TASK_STATUS_LABELS;
  protected readonly statusBadges = TASK_STATUS_BADGES;
  protected readonly accept = TASK_FILE_ACCEPT;
  protected readonly fileSize = fileSize;

  protected readonly activity = signal<TaskActivity[]>([]);
  protected readonly loading = signal(true);
  protected readonly posting = signal(false);
  protected readonly uploading = signal(false);
  protected comment = '';

  constructor() {
    // Reload whenever the assignment changes (another assignee, or a new status).
    effect(() => this.load(this.assignment().id));
  }

  protected post(): void {
    const body = this.comment.trim();
    if (!body) return;
    this.posting.set(true);
    this.taskService.comment(this.assignment().id, body).subscribe({
      next: (entry) => {
        this.activity.update((list) => [...list, entry]);
        this.comment = '';
        this.posting.set(false);
      },
      error: (error) => {
        this.posting.set(false);
        this.toast.error(apiErrorMessage(error));
      },
    });
  }

  protected upload(event: Event): void {
    const inputEl = event.target as HTMLInputElement;
    const file = inputEl.files?.[0];
    inputEl.value = '';
    if (!file) return;
    const error = taskFileError(file);
    if (error) {
      this.toast.error(error);
      return;
    }
    this.uploading.set(true);
    this.taskService.addSubmissionFile(this.assignment().id, file).subscribe({
      next: () => {
        this.uploading.set(false);
        this.toast.success('File added.');
        this.changed.emit();
      },
      error: (e) => {
        this.uploading.set(false);
        this.toast.error(apiErrorMessage(e));
      },
    });
  }

  protected open(file: TaskAttachment): void {
    this.taskService.downloadFile(file.id).subscribe({
      next: (blob) => showFile(blob, file),
      error: (error) => this.toast.error(apiErrorMessage(error, 'Unable to open the file.')),
    });
  }

  protected async remove(file: TaskAttachment): Promise<void> {
    const confirmed = await this.confirm.ask({
      title: 'Remove file?',
      message: `${file.fileName} will be deleted.`,
      confirmText: 'Remove',
      danger: true,
    });
    if (!confirmed) return;
    this.taskService.deleteFile(file.id).subscribe({
      next: () => {
        this.toast.success('File removed.');
        this.changed.emit();
      },
      error: (error) => this.toast.error(apiErrorMessage(error)),
    });
  }

  private load(id: number): void {
    this.loading.set(true);
    this.taskService.activity(id).subscribe({
      next: (entries) => {
        this.activity.set(entries);
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.toast.error(apiErrorMessage(error, 'Unable to load the activity.'));
      },
    });
  }
}
