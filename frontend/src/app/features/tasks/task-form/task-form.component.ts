import { Component, computed, inject, input, OnInit, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import {
  TASK_FILE_ACCEPT,
  TASK_MAX_FILES,
  TASK_PRIORITIES,
  TASK_PRIORITY_LABELS,
  TaskAssigneeOptions,
  TaskAssigneesPayload,
  TaskDetail,
  TaskPriority,
  fileSize,
  taskFileError,
} from '../../../core/models/task.model';
import { TaskService } from '../../../core/services/task.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage, apiFieldErrors } from '../../../core/utils/api-error';
import { todayIso } from '../../../core/utils/dates';
import { ModalComponent } from '../../../shared/components/modal/modal.component';
import { AssigneePickerComponent } from '../assignee-picker/assignee-picker.component';

type Field = 'title' | 'description' | 'dueDate' | 'priority';

/** Creates a task (with assignees and files) or edits an existing task's details. */
@Component({
  selector: 'app-task-form',
  imports: [ReactiveFormsModule, ModalComponent, AssigneePickerComponent],
  templateUrl: './task-form.component.html',
})
export class TaskFormComponent implements OnInit {
  private readonly taskService = inject(TaskService);
  private readonly toast = inject(ToastService);

  /** The task to edit; null to create one. */
  readonly task = input<TaskDetail | null>(null);
  readonly saved = output<TaskDetail>();
  readonly closed = output<void>();

  protected readonly priorities = TASK_PRIORITIES;
  protected readonly priorityLabels = TASK_PRIORITY_LABELS;
  protected readonly accept = TASK_FILE_ACCEPT;
  protected readonly maxFiles = TASK_MAX_FILES;
  protected readonly fileSize = fileSize;
  protected readonly today = todayIso();

  protected readonly options = signal<TaskAssigneeOptions | null>(null);
  protected readonly assignees = signal<TaskAssigneesPayload>({});
  protected readonly files = signal<File[]>([]);
  protected readonly fileError = signal<string | null>(null);
  protected readonly submitting = signal(false);
  protected readonly submitted = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});

  protected readonly editing = computed(() => this.task() != null);
  protected readonly hasAssignees = computed(() => {
    const a = this.assignees();
    return (a.userIds?.length ?? 0) > 0 || a.departmentId != null || a.roleId != null;
  });

  protected readonly form = inject(FormBuilder).nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(150)]],
    description: ['', Validators.maxLength(4000)],
    dueDate: [todayIso(), Validators.required],
    priority: ['MEDIUM' as TaskPriority, Validators.required],
  });

  ngOnInit(): void {
    const task = this.task();
    if (task) {
      this.form.setValue({
        title: task.title,
        description: task.description ?? '',
        dueDate: task.dueDate,
        priority: task.priority,
      });
      return;
    }
    this.taskService.assigneeOptions().subscribe({
      next: (options) => this.options.set(options),
      error: (error) => this.errorMessage.set(apiErrorMessage(error, 'Unable to load who you can assign tasks to.')),
    });
  }

  /** Editing may keep a past due date, but a new one must be today or later. */
  protected minDue(): string {
    const current = this.task()?.dueDate;
    return current && current < this.today ? current : this.today;
  }

  protected invalid(field: Field): boolean {
    const control = this.form.controls[field];
    return !!this.serverErrors()[field] || (control.invalid && (control.touched || this.submitted()));
  }

  protected error(field: Field, fallback: string): string {
    return this.serverErrors()[field] ?? fallback;
  }

  protected onFiles(event: Event): void {
    const inputEl = event.target as HTMLInputElement;
    const picked = Array.from(inputEl.files ?? []);
    inputEl.value = '';
    this.fileError.set(null);
    for (const file of picked) {
      const error = taskFileError(file);
      if (error) {
        this.fileError.set(error);
        return;
      }
    }
    const all = [...this.files(), ...picked];
    if (all.length > this.maxFiles) {
      this.fileError.set(`Attach at most ${this.maxFiles} files.`);
      return;
    }
    this.files.set(all);
  }

  protected removeFile(index: number): void {
    this.files.update((list) => list.filter((_, i) => i !== index));
  }

  protected submit(): void {
    this.submitted.set(true);
    this.serverErrors.set({});
    this.errorMessage.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const details = {
      title: value.title.trim(),
      description: value.description.trim() || null,
      dueDate: value.dueDate,
      priority: value.priority,
    };
    const task = this.task();
    if (!task && !this.hasAssignees()) {
      this.errorMessage.set('Choose who should do this task.');
      return;
    }
    this.submitting.set(true);
    const request = task
      ? this.taskService.update(task.id, details)
      : this.taskService.create({ ...details, ...this.assignees() }, this.files());
    request.subscribe({
      next: (saved) => {
        this.submitting.set(false);
        this.toast.success(task ? 'Task updated.' : `Task assigned to ${saved.progress.total} ${saved.progress.total === 1 ? 'person' : 'people'}.`);
        this.saved.emit(saved);
      },
      error: (error) => {
        this.submitting.set(false);
        this.serverErrors.set(apiFieldErrors(error));
        this.errorMessage.set(apiErrorMessage(error));
      },
    });
  }
}
