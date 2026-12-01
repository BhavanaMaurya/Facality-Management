import { Component, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Permission } from '../../../core/models/auth.model';
import { AuthService } from '../../../core/services/auth.service';
import { LogoComponent } from '../logo/logo.component';
import { NotificationBellComponent } from '../notification-bell/notification-bell.component';

interface NavItem {
  label: string;
  path?: string;
  /** Shown when the role holds any of these. */
  anyOf?: Permission[];
  icon: string;
  /** Active only on this exact path, not on its children (e.g. /leave vs /leave/requests). */
  exact?: boolean;
}

@Component({
  selector: 'app-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, LogoComponent, NotificationBellComponent],
  templateUrl: './layout.component.html',
})
export class LayoutComponent {
  protected readonly auth = inject(AuthService);
  protected readonly sidebarOpen = signal(false);
  protected readonly menuOpen = signal(false);

  private readonly navItems: NavItem[] = [
    { label: 'Dashboard', path: '/dashboard', icon: 'M3 12l9-9 9 9M5 10v10h5v-6h4v6h5V10' },
    { label: 'Users', path: '/users', anyOf: ['USER_ALL', 'USER_DEPARTMENT', 'USER_SELF'], icon: 'M16 19v-1a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v1M9 10a4 4 0 1 0 0-8 4 4 0 0 0 0 8zm13 9v-1a4 4 0 0 0-3-3.87M16 2.13a4 4 0 0 1 0 7.75' },
    { label: 'Departments', path: '/departments', anyOf: ['DEPARTMENT_ALL', 'DEPARTMENT_SELF'], icon: 'M3 21h18M5 21V7l7-4 7 4v14M9 21v-6h6v6M9 10h.01M15 10h.01' },
    { label: 'My leave', path: '/leave', exact: true, anyOf: ['LEAVE_ALL', 'LEAVE_DEPARTMENT', 'LEAVE_SELF'], icon: 'M8 2v4M16 2v4M3 10h18M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zm4 11 2 2 4-4' },
    { label: 'Leave requests', path: '/leave/requests', anyOf: ['LEAVE_ALL', 'LEAVE_DEPARTMENT'], icon: 'M9 5H7a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-2M9 5a2 2 0 0 0 2 2h2a2 2 0 0 0 2-2M9 5a2 2 0 0 1 2-2h2a2 2 0 0 1 2 2m-6 9 2 2 4-4' },
    { label: 'Leave types', path: '/leave/types', anyOf: ['LEAVE_TYPE_MANAGE'], icon: 'M4 6h16M4 12h16M4 18h10' },
    { label: 'My attendance', path: '/attendance', exact: true, anyOf: ['ATTENDANCE_ALL', 'ATTENDANCE_DEPARTMENT', 'ATTENDANCE_SELF'], icon: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zm0-13v4l3 2' },
    { label: 'Mark attendance', path: '/attendance/mark', anyOf: ['ATTENDANCE_MARK'], icon: 'M9 11l3 3 8-8M20 12v6a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h9' },
    { label: 'Attendance reports', path: '/attendance/reports', anyOf: ['ATTENDANCE_REPORT'], icon: 'M3 3v18h18M7 15l4-4 3 3 5-6' },
    { label: 'Tasks', path: '/tasks', anyOf: ['TASK_ALL', 'TASK_DEPARTMENT', 'TASK_SELF'], icon: 'M9 11l3 3L22 4M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11' },
    { label: 'Roles', path: '/roles', anyOf: ['ROLE_ALL'], icon: 'M12 2l8 4v6c0 5-3.5 8.5-8 10-4.5-1.5-8-5-8-10V6l8-4zM9 12l2 2 4-4' },
  ];

  /** Planned modules from REQUIREMENTS.md, shown so users know what is coming. */
  protected readonly upcoming = ['Salary', 'Events', 'Chat'];

  protected readonly visibleNav = computed(() => {
    this.auth.user();
    return this.navItems.filter((item) => !item.anyOf || this.auth.hasAny(...item.anyOf));
  });

  protected readonly initials = computed(() =>
    (this.auth.user()?.fullName ?? '?')
      .split(/\s+/)
      .slice(0, 2)
      .map((part) => part[0]?.toUpperCase() ?? '')
      .join(''),
  );

  constructor() {
    // Role permissions may have changed since login; the backend applies them at once, so refresh the menu too.
    this.auth.refreshProfile().subscribe({ error: () => undefined });
    inject(Router)
      .events.pipe(
        filter((event) => event instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => {
        this.sidebarOpen.set(false);
        this.menuOpen.set(false);
      });
  }
}
