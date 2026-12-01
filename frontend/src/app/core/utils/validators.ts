import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

export const MOBILE_PATTERN = /^[6-9]\d{9}$/;

/** Mirrors the backend rule: 8-64 chars, upper, lower, digit and special character. */
export const STRONG_PASSWORD_PATTERN = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,64}$/;

export function matchFieldsValidator(field: string, confirmField: string): ValidatorFn {
  return (group: AbstractControl): ValidationErrors | null => {
    const value = group.get(field)?.value;
    const confirm = group.get(confirmField)?.value;
    return value && confirm && value !== confirm ? { mismatch: true } : null;
  };
}
