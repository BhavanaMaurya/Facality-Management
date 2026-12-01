import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, output, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ATTENDANCE_BADGES, ATTENDANCE_LABELS, AttendanceToday } from '../../../core/models/attendance.model';
import { AttendanceService } from '../../../core/services/attendance.service';
import { ToastService } from '../../../core/services/toast.service';
import { apiErrorMessage } from '../../../core/utils/api-error';

/** Staff check-in / check-out for today. Shows nothing for people who are marked by others (students). */
@Component({
  selector: 'app-check-in-card',
  imports: [DatePipe, RouterLink],
  templateUrl: './check-in-card.component.html',
})
export class CheckInCardComponent implements OnInit {
  private readonly attendanceService = inject(AttendanceService);
  private readonly toast = inject(ToastService);

  /** Emitted after a check-in or check-out. */
  readonly changed = output<void>();

  protected readonly labels = ATTENDANCE_LABELS;
  protected readonly badges = ATTENDANCE_BADGES;
  protected readonly today = signal<AttendanceToday | null>(null);
  protected readonly busy = signal(false);

  ngOnInit(): void {
    this.attendanceService.today().subscribe({ next: (today) => this.today.set(today), error: () => undefined });
  }

  protected checkIn(): void {
    this.run(this.attendanceService.checkIn(), (today) =>
      today.record?.status === 'LATE' ? 'Checked in (late).' : 'Checked in. Have a good day!',
    );
  }

  protected checkOut(): void {
    this.run(this.attendanceService.checkOut(), () => 'Checked out. See you tomorrow!');
  }

  /** "9:30 AM" from the backend's "09:30:00". */
  protected cutOff(time: string): string {
    const [h, m] = time.split(':').map(Number);
    return `${((h + 11) % 12) + 1}:${String(m).padStart(2, '0')} ${h < 12 ? 'AM' : 'PM'}`;
  }

  private run(request: ReturnType<AttendanceService['checkIn']>, message: (today: AttendanceToday) => string): void {
    this.busy.set(true);
    request.subscribe({
      next: (today) => {
        this.today.set(today);
        this.busy.set(false);
        this.toast.success(message(today));
        this.changed.emit();
      },
      error: (error) => {
        this.busy.set(false);
        this.toast.error(apiErrorMessage(error, 'Unable to update your attendance.'));
      },
    });
  }
}
