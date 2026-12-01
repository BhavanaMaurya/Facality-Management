import { saveBlob, todayIso } from '../../core/utils/dates';
import { TaskAttachment } from '../../core/models/task.model';
import { openBlob } from '../leave/leave-utils';

const INLINE_TYPES = ['application/pdf', 'image/png', 'image/jpeg'];

/** PDFs and images open in a new tab; other files are downloaded. */
export function showFile(blob: Blob, file: TaskAttachment): void {
  if (INLINE_TYPES.includes(file.contentType)) {
    openBlob(blob);
  } else {
    saveBlob(blob, file.fileName);
  }
}

/** Whole days from today to the date; negative when past. */
export function daysUntil(date: string): number {
  return Math.round((Date.parse(date) - Date.parse(todayIso())) / 86_400_000);
}

/** "Due today", "Due tomorrow", "Due in 3 days", "2 days overdue". */
export function dueLabel(date: string, open = true): string {
  const days = daysUntil(date);
  if (!open || days > 7) return '';
  if (days === 0) return 'Due today';
  if (days === 1) return 'Due tomorrow';
  if (days > 1) return `Due in ${days} days`;
  return days === -1 ? '1 day overdue' : `${-days} days overdue`;
}
