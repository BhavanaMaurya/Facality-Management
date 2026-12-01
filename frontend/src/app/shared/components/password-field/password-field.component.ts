import { Component, input, OnInit, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';

type Mode = 'generate' | 'manual';

const UPPER = 'ABCDEFGHJKLMNPQRSTUVWXYZ';
const LOWER = 'abcdefghijkmnpqrstuvwxyz';
const DIGITS = '23456789';
const SPECIAL = '@#$%&*!?';

/** Password picker for admins: generate a strong temporary password, or type one manually. */
@Component({
  selector: 'app-password-field',
  imports: [ReactiveFormsModule],
  templateUrl: './password-field.component.html',
})
export class PasswordFieldComponent implements OnInit {
  readonly control = input.required<FormControl<string>>();
  readonly serverError = input<string | undefined>();

  protected readonly mode = signal<Mode>('generate');
  protected readonly visible = signal(true);
  protected readonly copied = signal(false);

  protected readonly rules = [
    { label: '8+ characters', test: (v: string) => v.length >= 8 },
    { label: 'Uppercase', test: (v: string) => /[A-Z]/.test(v) },
    { label: 'Lowercase', test: (v: string) => /[a-z]/.test(v) },
    { label: 'Number', test: (v: string) => /\d/.test(v) },
    { label: 'Special character', test: (v: string) => /[^A-Za-z0-9]/.test(v) },
  ];

  ngOnInit(): void {
    this.generate();
  }

  protected setMode(mode: Mode): void {
    this.mode.set(mode);
    this.copied.set(false);
    if (mode === 'generate') {
      this.generate();
    } else {
      this.control().reset('');
      this.visible.set(false);
    }
  }

  protected generate(): void {
    const pick = (chars: string) => chars[crypto.getRandomValues(new Uint32Array(1))[0] % chars.length];
    const all = UPPER + LOWER + DIGITS + SPECIAL;
    const chars = [pick(UPPER), pick(LOWER), pick(DIGITS), pick(SPECIAL)];
    while (chars.length < 12) chars.push(pick(all));
    for (let i = chars.length - 1; i > 0; i--) {
      const j = crypto.getRandomValues(new Uint32Array(1))[0] % (i + 1);
      [chars[i], chars[j]] = [chars[j], chars[i]];
    }
    this.control().setValue(chars.join(''));
    this.control().markAsTouched();
    this.visible.set(true);
    this.copied.set(false);
  }

  protected async copy(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.control().value);
      this.copied.set(true);
    } catch {
      this.copied.set(false);
    }
  }

  protected invalid(): boolean {
    const control = this.control();
    return (control.invalid && control.touched) || !!this.serverError();
  }
}
