import { Component, input, output } from '@angular/core';

@Component({
  selector: 'app-modal',
  templateUrl: './modal.component.html',
  host: { '(document:keydown.escape)': 'closed.emit()' },
})
export class ModalComponent {
  readonly title = input.required<string>();
  readonly subtitle = input<string>();
  /** 'lg' for wide content such as the permissions editor. */
  readonly size = input<'md' | 'lg'>('md');
  readonly closed = output<void>();
}
