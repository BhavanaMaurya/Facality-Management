import { Component, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AttendanceService } from '../../../core/services/attendance.service';
import { AuthService } from '../../../core/services/auth.service';
import { todayIso } from '../../../core/utils/dates';

interface Progress {
  marked: number;
  total: number;
  absent: number;
  label: string;
  link: string;
  action: string;
}

/**
 * How much of today's attendance is recorded: students of the department for department markers, everyone for
 * institution-wide reporters. Shows nothing for others.
 */
@Component({
  selector: 'app-attendance-today-card',
  imports: [RouterLink],
  templateUrl: './attendance-today-card.component.html',
})
export class AttendanceTodayCardComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly attendanceService = inject(AttendanceService);

  protected readonly progress = signal<Progress | null>(null);

  ngOnInit(): void {
    const scope = this.auth.scope('ATTENDANCE');
    const today = todayIso();
    if (scope === 'DEPARTMENT' && this.auth.can('ATTENDANCE_MARK')) {
      this.attendanceService.sheet(today, null, 'STUDENT').subscribe({
        next: (sheet) =>
          this.progress.set({
            marked: sheet.entries.filter((e) => e.status).length,
            total: sheet.entries.length,
            absent: sheet.entries.filter((e) => e.status === 'ABSENT').length,
            label: 'Students marked today',
            link: '/attendance/mark',
            action: 'Mark attendance',
          }),
        error: () => undefined,
      });
    } else if (scope === 'ALL' && this.auth.can('ATTENDANCE_REPORT')) {
      this.attendanceService.summary(today, today, {}, 0, 1).subscribe({
        next: (report) =>
          this.progress.set({
            marked: report.totals.recorded,
            total: report.rows.totalElements,
            absent: report.totals.absent,
            label: 'Attendance recorded today, all departments',
            link: '/attendance/reports',
            action: 'View reports',
          }),
        error: () => undefined,
      });
    }
  }

  protected percent(p: Progress): number {
    return p.total ? Math.round((p.marked / p.total) * 100) : 0;
  }
}
