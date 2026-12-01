import { DatePipe } from '@angular/common';
import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import {
  ATTENDANCE_BADGES,
  ATTENDANCE_CODES,
  ATTENDANCE_FILLS,
  ATTENDANCE_LABELS,
  ATTENDANCE_STATUSES,
  AttendanceCalendar,
  AttendanceRecord,
} from '../../../core/models/attendance.model';
import { AttendanceService } from '../../../core/services/attendance.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';
import { addMonths, currentMonthIso, todayIso } from '../../../core/utils/dates';
import { CheckInCardComponent } from '../check-in-card/check-in-card.component';

interface Cell {
  /** yyyy-MM-dd; null for padding before the 1st. */
  date: string | null;
  day: number;
  record: AttendanceRecord | null;
}

const WEEKDAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

/** A month calendar of one person's attendance: the current user, or ?userId= for people in scope (from reports). */
@Component({
  selector: 'app-my-attendance',
  imports: [DatePipe, CheckInCardComponent],
  templateUrl: './my-attendance.component.html',
})
export class MyAttendanceComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly attendanceService = inject(AttendanceService);
  private readonly toast = inject(ToastService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly weekdays = WEEKDAYS;
  protected readonly statuses = ATTENDANCE_STATUSES;
  protected readonly labels = ATTENDANCE_LABELS;
  protected readonly codes = ATTENDANCE_CODES;
  protected readonly fills = ATTENDANCE_FILLS;
  protected readonly badges = ATTENDANCE_BADGES;
  protected readonly todayIso = todayIso();
  protected readonly thisMonth = currentMonthIso();

  protected readonly month = signal(this.thisMonth);
  protected readonly userId = signal<number | null>(null);
  protected readonly calendar = signal<AttendanceCalendar | null>(null);
  protected readonly loading = signal(true);
  protected readonly selected = signal<Cell | null>(null);

  protected readonly isSelf = computed(() => this.userId() == null || this.userId() === this.auth.user()?.id);

  protected readonly cells = computed<Cell[]>(() => {
    const [y, m] = this.month().split('-').map(Number);
    const first = new Date(y, m - 1, 1);
    const days = new Date(y, m, 0).getDate();
    const byDate = new Map((this.calendar()?.records ?? []).map((r) => [r.date, r]));
    const padding = (first.getDay() + 6) % 7; // Monday first
    const cells: Cell[] = Array.from({ length: padding }, () => ({ date: null, day: 0, record: null }));
    for (let day = 1; day <= days; day++) {
      const date = `${this.month()}-${String(day).padStart(2, '0')}`;
      cells.push({ date, day, record: byDate.get(date) ?? null });
    }
    return cells;
  });

  /** Records with something more to tell than the colour: times, remarks or who marked them. */
  protected readonly details = computed(() =>
    (this.calendar()?.records ?? []).filter((r) => r.checkIn || r.remark || r.markedByName).slice().reverse(),
  );

  ngOnInit(): void {
    // The URL holds the person and month, so notification links and reports can open a given month.
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      this.userId.set(Number(params.get('userId')) || null);
      const month = params.get('month');
      this.month.set(month && /^\d{4}-\d{2}$/.test(month) && month <= this.thisMonth ? month : this.thisMonth);
      this.selected.set(null);
      this.load();
    });
  }

  protected shiftMonth(months: number): void {
    const next = addMonths(this.month(), months);
    if (next > this.thisMonth) return;
    this.router.navigate([], { queryParams: { month: next }, queryParamsHandling: 'merge', replaceUrl: true });
  }

  protected load(): void {
    this.loading.set(true);
    this.attendanceService.calendar(this.month(), this.userId()).subscribe({
      next: (calendar) => {
        this.calendar.set(calendar);
        this.loading.set(false);
      },
      error: (error) => {
        this.loading.set(false);
        this.toast.error(apiErrorMessage(error, 'Unable to load attendance.'));
      },
    });
  }
}
