# EduSphere — Development Phases (Frontend & Backend)

Breaks the roadmap in [REQUIREMENTS.md §11](REQUIREMENTS.md#11-roadmap) into backend (BE) and frontend (FE) work per phase.
Section numbers (§) refer to REQUIREMENTS.md.

**Stack:** BE = Spring Boot 4.1 / Java 21 / PostgreSQL / Flyway / JWT. FE = Angular 21 (standalone, signals) / Tailwind 4.

## Conventions for every phase

- **BE:** one Flyway migration per phase (`V<n>__<phase>.sql`); entity → repository → service (interface + `impl`) → controller; request/response DTOs + mapper; permission checks only through `PermissionService`, never by role name; scope filtering (`_ALL` / `_DEPARTMENT` / `_SELF`) inside the service query; errors via `ApiException` → `GlobalExceptionHandler`.
- **FE:** feature folder under `src/app/features/<module>/` with list + form components; service + model under `core/`; lazy route guarded by `permissionGuard(<scope permission>)`; sidebar item and buttons shown from the user's permission list; Teal Fresh shared classes (`.card`, `.btn-*`, `.form-*`).
- **Definition of done:** migration applies on a clean DB, service unit tests for scope + rank rules, endpoints listed in §7, screens work on phone and desktop, REQUIREMENTS.md updated.

## Overview

| Phase | Module | Depends on | Status |
|---|---|---|---|
| 1 | Auth, users, departments, dashboard, theme | — | Done |
| 1.1 | Custom roles + permission catalogue | 1 | Done |
| 2 | Leave management + notifications (monthly accrual + Loss of pay added) | 1.1 | Done |
| 3 | Attendance + reports/exports | 1.1, 2 | Done |
| 4 | Task assignment | 1.1, 2 (notifications) | Done |
| 5 | Event management | 1.1, 2 (notifications) | Next |
| 6 | Real-time chat (WebSocket/STOMP) | 1.1, 2 | Planned |
| 7 | Salary + payslips | 1.1, 2 (unpaid leave) | Planned |
| 8 | Audit log | 1.1 (can start any time) | Planned |

---

## Phase 1 — Foundation (done)

| Backend | Frontend |
|---|---|
| `V1__init_schema.sql`: users, departments, role_permissions | Login, change password (first-login forced) |
| JWT login, `/auth/me`, change password, `PasswordChangeRequiredFilter` | `authGuard`, `guestGuard`, `passwordChangedGuard`, `permissionGuard` |
| Users CRUD, status, reset password, delete (rank rule) | User list (search, filters, pagination) + user form |
| Departments CRUD + status | Department list/cards + form |
| Super Admin seeding (`AdminSeeder`) | Dashboard, layout/sidebar, toast, modal, confirm dialog |
| Fixed `Role` enum + `Permission` enum (`USER_VIEW`, `DEPARTMENT_VIEW`, …) | Auth + error interceptors, Teal Fresh theme |

---

## Phase 1.1 — Custom roles & permission catalogue (§2, §3, §6.8) (done)

**Goal:** roles become data; access comes only from the role's permissions with `_ALL` / `_DEPARTMENT` / `_SELF` scopes.

### Backend
1. **Migration `V2__roles_and_permissions.sql`** (§8): create `roles`, `permissions`; seed the 4 roles (§2.2) and the full catalogue incl. planned modules (§3.4); rebuild `role_permissions (role_id, permission, granted_by, granted_at)` with implied scopes (§3.5); fill `users.role_id` from the enum; drop old column and table.
2. **Entities:** `Role` entity (replaces enum), `PermissionDef` entity, `RolePermission` rework; `User.role` → `@ManyToOne Role`.
3. **PermissionService:** load user → role → permissions per request; `effectiveScope(module)` returns ALL/DEPARTMENT/SELF/NONE; rank rule by `role.level`.
4. **Replace** `USER_VIEW` / `DEPARTMENT_VIEW` checks with scope permissions; update user/department queries to filter by scope.
5. **Role rules:** `requiresDepartment`, `onePerDepartment` (replaces hard-coded HOD check), inactive roles not assignable.
6. **Role API** (`/api/roles`): list, get, create, update, status, delete (blocked while users exist), `GET/PUT /{id}/permissions` (adds implied scopes, rejects actions without scope, rejects permissions the editor lacks — §3.6), `GET /api/permissions` catalogue grouped by module.
7. `/auth/login` and `/auth/me` return `user.role = {id, code, name, level}` and the expanded permission list.
8. **Tests:** migration keeps everyone's access identical; scope filtering; rank rule; implied scopes; role delete guard.

### Frontend
1. Models: `Role`, `PermissionDef`, `ModulePermissions`; update `User` / `AuthResponse` (`role` is now an object).
2. Replace `USER_VIEW` / `DEPARTMENT_VIEW` in routes, sidebar and buttons with scope checks (`hasAny('USER_ALL','USER_DEPARTMENT','USER_SELF')`); add a `hasScope(module)` helper in `AuthService`.
3. **Roles screen** (`features/roles/`): list (name, code, level, category, user count, active), create/edit form, activate/deactivate, delete.
4. **Permissions tab:** per module a *None / Self / Department / All* choice + action checkboxes; auto-tick implied scopes; disable actions when scope is None; disable options the editor can't grant; confirm shows affected user count.
5. User form: role dropdown from `/api/roles` (active, ranked below caller); department field required only when the role requires it.
6. Dashboard counts per role category (STAFF / STUDENT).

### As built
- `GET /users` also accepts `category=STAFF|STUDENT`; department cards show `staffCount` / `studentCount`, and the HOD is the active holder of the department's one-per-department role.
- `permissions` carries `requires_scope` (DEPARTMENT_MANAGE → DEPARTMENT_ALL, SALARY_MANAGE → SALARY_ALL) and `sort_order`.
- PUT `/roles/{id}/permissions`: a lower scope missing from the request is added back automatically, unless the role already held both it and the higher scope — that is a removal and returns 400.
- Sessions stored by the Phase 1 frontend are discarded, so users log in once after the upgrade. The layout refreshes `/auth/me` on load so role changes reach the menu.

---

## Phase 2 — Leave management + notifications (§6.1, §6.7) (done)

### Backend
- **Migration:** `leave_types` (name, quota per role), `leave_requests` (user, type, from, to, half_day, reason, attachment, status, approver, decided_at), `leave_balances` (user, type, year, used), `notifications` (user, type, title, body, link, read_at).
- Leave types CRUD (Admin). Apply (`LEAVE_APPLY`), cancel while `PENDING`, approve/reject (`LEAVE_APPROVE` + covering scope + higher rank).
- Balance calculation per year; deduct on approval, restore on cancel of approved leave (if allowed).
- File upload for attachments (local storage dir, configurable via env var).
- **NotificationService** (persisted, polled via REST for now; pushed over WebSocket in Phase 6). API: list, unread count, mark read / mark all read.

### Frontend
- *My leave*: apply form (type, dates, half-day, reason, attachment), my requests with status, cancel, balance cards.
- *Leave approvals*: pending list within scope, approve/reject with remark.
- Leave types admin screen.
- **Notification bell** in the header: unread badge, dropdown list, mark read (polling every ~30 s until Phase 6).

### As built
- Migration `V3__leave_and_notifications.sql`; quotas live in `leave_type_quotas` (per role, §10 Q3). New permission `LEAVE_TYPE_MANAGE` (requires `LEAVE_ALL`) guards leave-type CRUD, like `DEPARTMENT_MANAGE`.
- Days are calendar days, from/to inclusive; half day = 0.5 (single day only). Requests can't span two years, overlap pending/approved leave, or exceed `quota − used − pending`; approval re-checks `quota − used` under a row lock. Only pending leave can be cancelled, so no balance restore is needed.
- Applying fails when nobody can approve (e.g. the Admin). Notifications go to department approvers, falling back to institution-wide ones (Student → Teacher+HOD, HOD → Admin).
- `leave_requests.version` (optimistic lock) stops two approvers deciding at once (409).
- Uploads: `UPLOAD_DIR` (default `./uploads`), PDF/PNG/JPG, 5 MB.
- FE routes: `/leave` (My leave), `/leave/requests` (tabs *Awaiting my approval* / *All requests*), `/leave/types`.
- FR-LV-07 (approved leave → attendance *On leave*) is done in Phase 3.

### Change: monthly accrual + Loss of pay (`V4__leave_monthly_accrual.sql`)
- Leave types are master data with a **credit per role per month** (0.5–31, whole or half days) instead of a yearly quota. Existing quotas became yearly ÷ 12 rounded to the nearest half day (CL 1, SL 1, EL 1.5, OD 1.5 / students 0.5).
- `users.joining_date` (user form field; defaults to today; existing users get their creation date). Credit accrues from the joining month, or January for earlier joiners; resets every January (no carry-forward).
- Paid leave must fit in `credited by the leave's end month − used − pending`; approval re-checks `credited − used` under the row lock. The error suggests Loss of pay; the apply form offers a switch.
- **Unpaid types** (Loss of pay) have no credits: open to every non-Admin role with no balance check; approved unpaid days are still recorded in `leave_balances.used` for payroll (Phase 7).
- Balance response: `perMonth`, `quota` (year), `credited` (so far), `used`, `pending`, `available` (null when `unlimited`).
- Pure accrual maths lives in `LeaveAccrual` (unit-tested).

### Change: leave rules (`V6__leave_rules.sql`)
- `leave_types.carry_forward_max` (0 = reset each January) and `use_before_unpaid` (seeded for CL, EL). Both ignored for unpaid types.
- Carry-forward is computed (no stored ledger): `LeaveAccrual.carriedInto` walks the years from the later of joining and the type's creation, capping unused days each year. Apply/approve/balances all use `carried + credited − used − pending`.
- Unpaid apply is refused while a `use_before_unpaid` type still has days available by the leave's end month.
- `GET /api/leaves/ledger` + FE `LeaveLedgerComponent` (month-wise table on *My leave*); approve/reject dialog shows the applicant's balance (`GET /leaves/balances?userId=`).

---

## Phase 3 — Attendance + reports (§6.2) (done)

### Backend
- **Migration:** `attendance_records` (user, date, status PRESENT/ABSENT/LATE/ON_LEAVE, check_in, check_out, marked_by), unique (user, date).
- Bulk mark for students in scope (`ATTENDANCE_MARK`); staff check-in/check-out; auto `ON_LEAVE` from approved leave (Phase 2).
- Reports: attendance %, absentees, monthly summary — filters by date range, department, role, user, scoped.
- Exports (`ATTENDANCE_REPORT`): CSV, Excel (Apache POI), PDF (OpenPDF).

### Frontend
- *Mark attendance*: pick department/date → student grid with status toggles, bulk "all present", save.
- Staff check-in/check-out widget on the dashboard.
- *My attendance* calendar view (`_SELF`).
- *Reports*: filters, summary table, % bars, export buttons.

> Open question to settle first: class / semester / section grouping (§10 Q1). *Settled for now: attendance is marked per department; groups can be added later as a sheet filter.*

### As built
- Migration `V5__attendance.sql`: `attendance_records` (unique user + date, `leave_request_id`, `remark`), back-fills approved leave as `ON_LEAVE`. Attendance module marked available in the permission editor.
- `AttendanceService` / `AttendanceController` at `/api/attendance` (see REQUIREMENTS.md §7): `today`, `check-in`, `check-out`, `sheet` (GET/PUT), `calendar`, `records`, `reports/summary`, `reports/monthly`, `reports/export`.
- Marking = `ATTENDANCE_MARK` + `_DEPARTMENT`/`_ALL` scope + rank rule (only people ranked below; never yourself); no future dates. `_ALL` markers pick a department.
- Check-in for `STAFF` roles only; `LATE` after `ATTENDANCE_LATE_AFTER` (09:30) in `APP_TIME_ZONE` (Asia/Kolkata), via an injected `Clock`.
- Leave approval calls `AttendanceService.recordApprovedLeave`: full days → locked `ON_LEAVE`; half days don't override an existing mark.
- Attendance % = (present + late) / (present + late + absent); leave and unmarked days excluded. Reports cover active non-system users; ranges ≤ 366 days; exports ≤ 5000 rows. Exports via `report/TableExporter` (CSV with BOM and formula escaping, POI `.xlsx`, OpenPDF landscape PDF).
- FE: `/attendance` (calendar; `?userId=&month=` for people in scope), `/attendance/mark`, `/attendance/reports` (Summary / Monthly / Absentees tabs, CSV / Excel / PDF buttons); check-in card on the dashboard; `core/utils/dates.ts` shared date helpers.
- Absence notification (`ATTENDANCE_ABSENT`) when someone is newly marked absent. Dashboard *marked today* card (`AttendanceTodayCardComponent`); user list *Attendance* link (`AuthService.covers`). *My attendance* follows its `?userId=&month=` query params, so notification links work in place.
- Tests: `AttendanceServiceImplTest` (check-in cut-off, staff only, scope, rank, future date, leave lock, approved leave), `TableExporterTest`, accrual/LOP cases in `LeaveServiceImplTest`.

---

## Phase 4 — Task assignment (§6.3) (done)

### Backend
- **Migration:** `tasks` (title, description, due_date, priority, created_by), `task_assignees` (task, user, status), `task_comments`, `task_attachments`.
- Assign to users / whole department / role (expanded to users at creation) — lower rank and within scope only.
- Status workflow `TODO → IN_PROGRESS → SUBMITTED → COMPLETED | REOPENED` with transition guards (assignee vs. assigner).
- Overdue query; notifications on assign and status change.

### Frontend
- *Tasks* list with tabs **Assigned to me / Assigned by me**, filters (status, priority, overdue), overdue highlighting.
- Task form (assignee picker: users / department / role), task detail with status actions, comments thread, attachments.
- Optional Kanban board by status.

### As built
- Migration `V7__tasks.sql` (see REQUIREMENTS.md §8). Comments and status changes share `task_comments` (one activity thread per assignee); task files and submitted files share `task_attachments` (`assignee_id` null = task file). Task module marked available in the permission editor.
- **Status is per assignee** (`task_assignees.status`), so a task given to a whole class tracks each student. Moves live on `TaskStatus.assigneeMoves()` / `assignerMoves()`; the API returns `allowedStatuses` per assignment so the FE only renders valid buttons. Reopen needs a remark. Optimistic lock (`version`) on assignments → 409 on a race.
- Assigning = `TASK_ASSIGN` + `_DEPARTMENT`/`_ALL` scope + rank rule; department/role targets are expanded at creation (`target_department_id` / `target_role_id` kept for display). Only the creator manages a task. `_DEPARTMENT` overseers see department tasks read-only.
- Comments only between assignee and creator. Task files: `FileStorageService.storeTaskFile` (PDF, images, Office, txt, zip — never HTML/SVG); PDFs/images served inline, others as attachments with `nosniff`. `max-request-size` raised to 26 MB.
- `TaskReminderJob` (`@EnableScheduling`): overdue reminders daily at `TASK_OVERDUE_CRON` (08:00, `APP_TIME_ZONE`) and at start-up; `overdue_notified_at` stops repeats and is cleared when the due date moves or work is reopened.
- Delete task / remove assignee use bulk JPQL deletes (DB `ON DELETE CASCADE`), then delete stored files.
- API `/api/tasks` (REQUIREMENTS.md §7). FE: `features/tasks/` — `task-list` (tabs, filters, list/board), `task-detail`, `task-form` (create/edit), `assignee-picker` (people or department/role with live count), `add-assignees`, `task-thread` (files + activity + comments), `task-stats-card` on the dashboard; sidebar *Tasks*; notification links open `/tasks/{id}` (`?assignment=` opens that thread).
- Tests: `TaskServiceImplTest` (15: rank, scope, self-scope, past due, group expansion, role rank, assignee/creator moves, reopen remark, third parties, comments, overseer visibility, reminders).

---

## Phase 5 — Event management (§6.5)

### Backend
- **Migration:** `events` (title, description, start/end, venue, banner, scope INSTITUTION/DEPARTMENT, department_id, created_by), `event_audience` (role / department), `event_registrations`.
- CRUD (`EVENT_MANAGE`, institution-wide needs `EVENT_ALL`); visibility by scope + audience; RSVP; banner upload; notify audience.

### Frontend
- Events list + month calendar view, event detail, create/edit form with audience selector and banner upload, RSVP button.
- *Upcoming events* widget on the dashboard.

---

## Phase 6 — Real-time chat (§6.6)

### Backend
- `spring-boot-starter-websocket`; STOMP endpoint `/ws` with SockJS; JWT validated on `CONNECT` (`ChannelInterceptor`, same checks as REST).
- **Migration:** `conversations` (DIRECT / GROUP, department_id), `conversation_members`, `messages` (sender, body, attachment, sent_at), `message_reads`.
- Topics: `/user/queue/messages`, `/topic/department.{id}`, `/user/queue/notifications` — move Phase 2 notifications to push.
- REST for history (paginated), conversation list with unread counts; presence + typing events; group management (`CHAT_GROUP_MANAGE`).

### Frontend
- STOMP client service (`@stomp/rx-stomp` + SockJS) with reconnect and token on connect.
- Chat page: conversation list (unread badges, online dots), message pane with infinite scroll up, typing indicator, read receipts, file/image send.
- Switch notification bell from polling to the WebSocket queue.

---

## Phase 7 — Salary + payslips (§6.4)

### Backend
- **Migration:** `salary_structures` (user, basic, effective_from), `salary_components` (ALLOWANCE/DEDUCTION, name, amount or %), `payroll_runs` (month, status), `payslips` (user, run, gross, deductions, net, breakdown JSON).
- Only `STAFF`-category roles, never Admin; `SALARY_MANAGE` requires `SALARY_ALL`.
- Payroll run for a month: compute from structure + unpaid leave days (Phase 2); lock run; generate payslip PDF.

### Frontend
- Salary structure editor per staff member (components table).
- Payroll run screen: select month → preview → confirm/lock.
- *My payslips* (`SALARY_SELF`): list + PDF download.

> Open question: statutory PF/ESI/TDS rules vs. simple components (§10 Q4).

---

## Phase 8 — Audit log (§9)

### Backend
- **Migration:** `audit_logs` (actor, action, entity_type, entity_id, before JSON, after JSON, ip, at).
- Record user create/update/status/reset/delete, role and role-permission changes, department changes (service-layer `AuditService` or Spring events).
- `GET /api/audit-logs` (`AUDIT_ALL`) with filters and pagination.

### Frontend
- Audit log screen: filters (actor, action, entity, date range), table, before/after diff view.

> Can be built in parallel with any phase after 1.1; earlier is better so more history is captured.

---

## Cross-cutting tasks (any time)

- Integration tests with Testcontainers PostgreSQL; FE unit tests (Vitest) for guards and services.
- Dockerfiles for BE and FE + full `docker-compose.yml` (db + backend + frontend).
- CI: build, test, lint on every push.
- Forgot-password via OTP (§10 Q2) once a provider is chosen.
