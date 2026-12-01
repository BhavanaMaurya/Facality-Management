/** A date as yyyy-MM-dd in the browser's time zone, the format of date inputs and the API. */
export function isoDate(date: Date): string {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 10);
}

/** Today as yyyy-MM-dd. */
export function todayIso(): string {
  return isoDate(new Date());
}

/** The current month as yyyy-MM, the format of month inputs and the API. */
export function currentMonthIso(): string {
  return todayIso().slice(0, 7);
}

/** yyyy-MM-dd shifted by a number of days. */
export function addDays(iso: string, days: number): string {
  const [y, m, d] = iso.split('-').map(Number);
  return isoDate(new Date(y, m - 1, d + days));
}

/** yyyy-MM shifted by a number of months. */
export function addMonths(month: string, months: number): string {
  const [y, m] = month.split('-').map(Number);
  return isoDate(new Date(y, m - 1 + months, 1)).slice(0, 7);
}

/** Saves a downloaded blob under the given file name. */
export function saveBlob(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 60_000);
}
