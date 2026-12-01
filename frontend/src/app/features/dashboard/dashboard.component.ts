import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { CATEGORY_LABELS, RoleCategory } from '../../core/models/role.model';
import { AuthService } from '../../core/services/auth.service';
import { DepartmentService } from '../../core/services/department.service';
import { UserService } from '../../core/services/user.service';
import { AttendanceTodayCardComponent } from '../attendance/attendance-today-card/attendance-today-card.component';
import { CheckInCardComponent } from '../attendance/check-in-card/check-in-card.component';
import { TaskStatsCardComponent } from '../tasks/task-stats-card/task-stats-card.component';

interface Stat {
  label: string;
  value: number;
  hint: string;
}

@Component({
  selector: 'app-dashboard',
  imports: [RouterLink, DatePipe, CheckInCardComponent, AttendanceTodayCardComponent, TaskStatsCardComponent],
  templateUrl: './dashboard.component.html',
})
export class DashboardComponent implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly userService = inject(UserService);
  private readonly departmentService = inject(DepartmentService);

  protected readonly stats = signal<Stat[]>([]);
  protected readonly loading = signal(true);
  /** Users module with more than the own record. */
  protected readonly canBrowseUsers = ['ALL', 'DEPARTMENT'].includes(this.auth.scope('USER') ?? '');

  ngOnInit(): void {
    const count = (category: RoleCategory) =>
      this.canBrowseUsers ? this.userService.list({ category, active: true, size: 1 }) : of(null);

    forkJoin({
      departments: this.auth.scope('DEPARTMENT') === 'ALL' ? this.departmentService.list() : of(null),
      staff: count('STAFF'),
      students: count('STUDENT'),
    }).subscribe({
      next: ({ departments, staff, students }) => {
        const stats: Stat[] = [];
        if (departments) {
          stats.push({ label: 'Departments', value: departments.length, hint: `${departments.filter((d) => d.active).length} active` });
        }
        const hint = this.auth.scope('USER') === 'ALL' ? 'Active, across all departments' : 'Active, in your department';
        if (staff) {
          stats.push({ label: CATEGORY_LABELS.STAFF, value: staff.totalElements, hint });
        }
        if (students) {
          stats.push({ label: `${CATEGORY_LABELS.STUDENT}s`, value: students.totalElements, hint });
        }
        this.stats.set(stats);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }
}
