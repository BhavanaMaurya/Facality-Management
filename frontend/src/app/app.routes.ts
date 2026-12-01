import { Routes } from '@angular/router';
import { authGuard, guestGuard, passwordChangedGuard, permissionGuard } from './core/guards/auth.guard';
import { LayoutComponent } from './shared/components/layout/layout.component';

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [guestGuard],
    title: 'Login · EduSphere',
    loadComponent: () => import('./features/auth/login/login.component').then((m) => m.LoginComponent),
  },
  {
    path: 'change-password',
    canActivate: [authGuard],
    title: 'Change password · EduSphere',
    loadComponent: () =>
      import('./features/auth/change-password/change-password.component').then((m) => m.ChangePasswordComponent),
  },
  {
    path: '',
    component: LayoutComponent,
    canActivate: [authGuard, passwordChangedGuard],
    canActivateChild: [passwordChangedGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      {
        path: 'dashboard',
        title: 'Dashboard · EduSphere',
        loadComponent: () => import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
      },
      {
        path: 'users',
        canActivate: [permissionGuard('USER_ALL', 'USER_DEPARTMENT', 'USER_SELF')],
        title: 'Users · EduSphere',
        loadComponent: () => import('./features/users/user-list/user-list.component').then((m) => m.UserListComponent),
      },
      {
        path: 'departments',
        canActivate: [permissionGuard('DEPARTMENT_ALL', 'DEPARTMENT_SELF')],
        title: 'Departments · EduSphere',
        loadComponent: () =>
          import('./features/departments/department-list/department-list.component').then(
            (m) => m.DepartmentListComponent,
          ),
      },
      {
        path: 'leave',
        canActivate: [permissionGuard('LEAVE_ALL', 'LEAVE_DEPARTMENT', 'LEAVE_SELF')],
        title: 'My leave · EduSphere',
        loadComponent: () => import('./features/leave/my-leave/my-leave.component').then((m) => m.MyLeaveComponent),
      },
      {
        path: 'leave/requests',
        canActivate: [permissionGuard('LEAVE_ALL', 'LEAVE_DEPARTMENT')],
        title: 'Leave requests · EduSphere',
        loadComponent: () =>
          import('./features/leave/leave-requests/leave-requests.component').then((m) => m.LeaveRequestsComponent),
      },
      {
        path: 'leave/types',
        canActivate: [permissionGuard('LEAVE_TYPE_MANAGE')],
        title: 'Leave types · EduSphere',
        loadComponent: () =>
          import('./features/leave/leave-type-list/leave-type-list.component').then((m) => m.LeaveTypeListComponent),
      },
      {
        path: 'attendance',
        canActivate: [permissionGuard('ATTENDANCE_ALL', 'ATTENDANCE_DEPARTMENT', 'ATTENDANCE_SELF')],
        title: 'Attendance · EduSphere',
        loadComponent: () =>
          import('./features/attendance/my-attendance/my-attendance.component').then((m) => m.MyAttendanceComponent),
      },
      {
        path: 'attendance/mark',
        canActivate: [permissionGuard('ATTENDANCE_MARK')],
        title: 'Mark attendance · EduSphere',
        loadComponent: () =>
          import('./features/attendance/mark-attendance/mark-attendance.component').then((m) => m.MarkAttendanceComponent),
      },
      {
        path: 'attendance/reports',
        canActivate: [permissionGuard('ATTENDANCE_REPORT')],
        title: 'Attendance reports · EduSphere',
        loadComponent: () =>
          import('./features/attendance/attendance-reports/attendance-reports.component').then(
            (m) => m.AttendanceReportsComponent,
          ),
      },
      {
        path: 'tasks',
        canActivate: [permissionGuard('TASK_ALL', 'TASK_DEPARTMENT', 'TASK_SELF')],
        title: 'Tasks · EduSphere',
        loadComponent: () => import('./features/tasks/task-list/task-list.component').then((m) => m.TaskListComponent),
      },
      {
        path: 'tasks/:id',
        canActivate: [permissionGuard('TASK_ALL', 'TASK_DEPARTMENT', 'TASK_SELF')],
        title: 'Task · EduSphere',
        loadComponent: () =>
          import('./features/tasks/task-detail/task-detail.component').then((m) => m.TaskDetailComponent),
      },
      {
        path: 'roles',
        canActivate: [permissionGuard('ROLE_ALL')],
        title: 'Roles · EduSphere',
        loadComponent: () => import('./features/roles/role-list/role-list.component').then((m) => m.RoleListComponent),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
