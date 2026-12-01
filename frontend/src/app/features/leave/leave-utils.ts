export { todayIso } from '../../core/utils/dates';

/** Calendar days from and to inclusive, like the backend; 0 when the range is invalid. */
export function leaveDays(from: string, to: string, halfDay: boolean): number {
  if (!from || !to || to < from) {
    return 0;
  }
  if (halfDay) {
    return 0.5;
  }
  return Math.round((Date.parse(to) - Date.parse(from)) / 86_400_000) + 1;
}

/** Opens a downloaded blob in a new tab. */
export function openBlob(blob: Blob): void {
  const url = URL.createObjectURL(blob);
  window.open(url, '_blank', 'noopener');
  setTimeout(() => URL.revokeObjectURL(url), 60_000);
}
