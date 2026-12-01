import { Component, computed, input } from '@angular/core';

/** EduSphere mark: a sphere with an orbit and an open book. Use `inverse` on primary-coloured backgrounds. */
@Component({
  selector: 'app-logo',
  templateUrl: './logo.component.html',
  host: { class: 'inline-block shrink-0' },
})
export class LogoComponent {
  readonly size = input(40);
  readonly inverse = input(false);

  protected readonly colors = computed(() =>
    this.inverse()
      ? { tile: '#FFFFFF', sphere: 'var(--color-primary)', book: '#FFFFFF', orbit: 'var(--color-primary-dark)' }
      : { tile: 'var(--color-primary)', sphere: '#FFFFFF', book: 'var(--color-primary)', orbit: '#99F6E4' },
  );
}
