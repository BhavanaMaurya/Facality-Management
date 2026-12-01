import { Component, computed, inject, input, OnInit, output, signal } from '@angular/core';
import { TaskAssigneeOptions, TaskAssigneesPayload, TaskDetail } from '../../../core/models/task.model';
import { TaskService } from '../../../core/services/task.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { ModalComponent } from '../../../shared/components/modal/modal.component';
import { AssigneePickerComponent } from '../assignee-picker/assignee-picker.component';

@Component({
  selector: 'app-add-assignees',
  imports: [ModalComponent, AssigneePickerComponent],
  template: `
    <app-modal title="Add people" [subtitle]="'Give “' + task().title + '” to more people.'" size="lg" (closed)="closed.emit()">
      @if (errorMessage()) {
        <div class="mb-4 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700" role="alert">{{ errorMessage() }}</div>
      }
      @if (options(); as opts) {
        <app-assignee-picker [options]="opts" [existingIds]="existingIds()" [(value)]="assignees" />
      } @else {
        <div class="h-40 animate-pulse rounded-xl bg-slate-100"></div>
      }
      <div class="mt-5 flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
        <button type="button" class="btn-secondary" (click)="closed.emit()">Cancel</button>
        <button type="button" class="btn-primary" [disabled]="submitting() || !valid()" (click)="submit()">
          {{ submitting() ? 'Adding…' : 'Add' }}
        </button>
      </div>
    </app-modal>
  `,
})
export class AddAssigneesComponent implements OnInit {
  private readonly taskService = inject(TaskService);
  private readonly toast = inject(ToastService);

  readonly task = input.required<TaskDetail>();
  readonly saved = output<TaskDetail>();
  readonly closed = output<void>();

  protected readonly options = signal<TaskAssigneeOptions | null>(null);
  protected readonly assignees = signal<TaskAssigneesPayload>({});
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly existingIds = computed(() => this.task().assignments.map((a) => a.assignee.id));
  protected readonly valid = computed(() => {
    const a = this.assignees();
    return (a.userIds?.length ?? 0) > 0 || a.departmentId != null || a.roleId != null;
  });

  ngOnInit(): void {
    this.taskService.assigneeOptions().subscribe({
      next: (options) => this.options.set(options),
      error: (error) => this.errorMessage.set(apiErrorMessage(error)),
    });
  }

  protected submit(): void {
    this.submitting.set(true);
    this.errorMessage.set(null);
    const before = this.task().progress.total;
    this.taskService.addAssignees(this.task().id, this.assignees()).subscribe({
      next: (task) => {
        this.submitting.set(false);
        const added = task.progress.total - before;
        this.toast.success(`Added ${added} ${added === 1 ? 'person' : 'people'}.`);
        this.saved.emit(task);
      },
      error: (error) => {
        this.submitting.set(false);
        this.errorMessage.set(apiErrorMessage(error));
      },
    });
  }
}
