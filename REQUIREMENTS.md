# EduSphere — Institution Management System: Requirements

| | |
|---|---|
| **Status** | Phases 1, 1.1 (custom roles and permissions), 2 (leave with monthly accrual, notifications), 3 (attendance and reports) and 4 (task assignment) implemented. Events, chat, salary and audit log are planned (§11). |
| **Backend** | Java 21, Spring Boot 4.1, Spring Security (JWT, OAuth2 resource server), Spring Data JPA, Flyway, PostgreSQL |
| **Frontend** | Angular 21 (standalone components, signals, zoneless), Tailwind CSS 4 |
| **Last updated** | 2026-11-30 |

---

## 1. Overview

A web portal for an educational institution. A single **Super Admin** runs the system and creates every other account; there is **no public sign-up**. Users are organised **department-wise**: each department has one **HOD**, and **teachers** and **students** belong to that department under the HOD.

**Access to every module is decided by permissions, and permissions are attached to roles.** Roles are not hard-coded: the Admin **creates roles** (e.g. HOD, Teacher, Student, Lab Assistant, Librarian) and **adds permissions to each role**. Every user has exactly **one role**, and what they can open and do is exactly the permission set of that role. The code never checks a role name; it only checks permissions.

Each module has three **scope permissions**:

- **`<MODULE>_ALL`**: the whole institution (all departments).
- **`<MODULE>_DEPARTMENT`**: only the user's own department.
- **`<MODULE>_SELF`**: only the user's own records.

A higher scope always includes the lower ones: adding `_ALL` to a role also adds `_DEPARTMENT` and `_SELF`; adding `_DEPARTMENT` also adds `_SELF` (§3.3).

---

## 2. Roles and hierarchy

```
                Super Admin (ADMIN)          ← system role, one seeded account, manages everything
                       │
        ┌──────────────┼──────────────┐
   Department A   Department B   Department C
        │
       HOD                                   ← exactly one active HOD per department
        │
   ┌────┴─────┐
Teachers   Students   (+ any custom roles the Admin creates)
```

### 2.1 Roles are data

A role is a record managed from the *Roles* screen, with:

| Field | Meaning |
|---|---|
| Name / code | e.g. `Teacher` / `TEACHER`. Code is unique and upper-case. |
| Description | Free text. |
| **Level** | Position in the hierarchy. `1` is the highest (Admin). A smaller number outranks a larger one. Used by the rank rule (§2.3). |
| **Requires department** | If on, every user with this role must belong to a department. |
| **One per department** | If on, a department may have at most one *active* user with this role (used by HOD). |
| **Category** | `STAFF` or `STUDENT`. Used for dashboard counts and to decide who can have a salary (§6.4). |
| **Permissions** | The scope and action permissions the role carries (§3). |
| Active | An inactive role cannot be assigned to users. Users who already have it keep it. |
| System | System roles cannot be edited or deleted. Only `ADMIN` is a system role. |

### 2.2 Seeded roles

Flyway seeds these roles. Only `ADMIN` is locked; the other three are ordinary roles the Admin can rename, change permissions on, or deactivate.

| Role | Level | Requires department | One per department | Category | System |
|---|---|---|---|---|---|
| `ADMIN` | 1 | No | — | STAFF | Yes (locked, holds every permission) |
| `HOD` | 2 | Yes | Yes | STAFF | No |
| `TEACHER` | 3 | Yes | No | STAFF | No |
| `STUDENT` | 4 | Yes | No | STUDENT | No |

The Admin can add more roles at any level, e.g. `LAB_ASSISTANT` (level 3, staff) or `CLASS_REPRESENTATIVE` (level 4, student).

### 2.3 Rank rule

A user can only manage (create, edit, activate/deactivate, reset password, delete) users whose role has a **lower rank** (a larger level number) than their own role. Nobody can manage the Admin or themselves through user management. Users change their own password from *Change password*.

The same rule applies to roles: a user can only create, edit or assign roles ranked below their own.

---

## 3. Permission model

### 3.1 Two kinds of permission

| Kind | Naming | Purpose |
|---|---|---|
| **Scope permission** (module access) | `<MODULE>_ALL`, `<MODULE>_DEPARTMENT`, `<MODULE>_SELF` | Opens the module and limits **which records** the user sees: everything, their department, or only their own. If the user's role has no scope permission for a module, the user does not see that module at all (no menu item, API returns `403 FORBIDDEN`). |
| **Action permission** | `<MODULE>_<ACTION>`, e.g. `USER_CREATE` | Allows an operation (create, update, delete, approve…) **on the records within the user's scope** for that module. |

An action permission is useless without a scope permission for the same module, so an action can only be added to a role that already has at least one scope permission for that module.

**Example:** a role holding `USER_DEPARTMENT` + `USER_CREATE` + `USER_UPDATE` lets its users open *User management*, see users of their own department, and create and edit users there (subject to the rank rule). A role holding only `USER_SELF` lets its users see just their own record.

### 3.2 Permissions come only from the role

- A user's permissions are **exactly** the permissions of their role. There are no per-user additions or removals.
- To give one person different access, assign them a different role, or create a new role for them.
- Changing a role's permissions changes the access of **every user with that role** on their next request.

### 3.3 Scope hierarchy (implied permissions)

```
<MODULE>_ALL  ⊃  <MODULE>_DEPARTMENT  ⊃  <MODULE>_SELF
```

- Adding `<MODULE>_ALL` to a role automatically adds `<MODULE>_DEPARTMENT` and `<MODULE>_SELF`.
- Adding `<MODULE>_DEPARTMENT` automatically adds `<MODULE>_SELF`.
- The implied permissions are stored as real rows, so the role's permission list always shows them.
- A lower scope cannot be removed from a role while a higher scope of the same module is still on it. Removing a higher scope leaves the lower ones in place; they are removed separately if needed.
- The **effective scope** for a module is the highest scope the role holds.

For example, adding the *User* module to a role:

| Added | Role ends up with |
|---|---|
| `USER_ALL` | `USER_ALL`, `USER_DEPARTMENT`, `USER_SELF` |
| `USER_DEPARTMENT` | `USER_DEPARTMENT`, `USER_SELF` |
| `USER_SELF` | `USER_SELF` |

Some modules have no meaningful department level (e.g. *Salary*, *Roles*). They define only the levels that make sense; `_ALL` then implies `_SELF` where `_SELF` exists.

### 3.4 Permission catalogue

**Implemented modules (Phases 1–3)**

| Module | Scope permissions | Action permissions |
|---|---|---|
| User management | `USER_ALL`, `USER_DEPARTMENT`, `USER_SELF` | `USER_CREATE`, `USER_UPDATE`, `USER_STATUS` (activate/deactivate), `USER_RESET_PASSWORD`, `USER_DELETE` |
| Departments | `DEPARTMENT_ALL`, `DEPARTMENT_SELF` (own department) | `DEPARTMENT_MANAGE` (create/edit/activate/delete; requires `DEPARTMENT_ALL`) |
| Roles | `ROLE_ALL` (view roles and their permissions) | `ROLE_MANAGE` (create/edit/activate/delete roles and set their permissions) |
| Leave (Phase 2) | `LEAVE_ALL`, `LEAVE_DEPARTMENT`, `LEAVE_SELF` | `LEAVE_APPLY`, `LEAVE_APPROVE`, `LEAVE_TYPE_MANAGE` (leave types and monthly credits; requires `LEAVE_ALL`) |
| Attendance (Phase 3) | `ATTENDANCE_ALL`, `ATTENDANCE_DEPARTMENT`, `ATTENDANCE_SELF` | `ATTENDANCE_MARK` (mark people ranked below), `ATTENDANCE_REPORT` (reports and export) |

**Planned modules**

| Module | Scope permissions | Action permissions |
|---|---|---|
| Tasks | `TASK_ALL`, `TASK_DEPARTMENT`, `TASK_SELF` | `TASK_ASSIGN`, `TASK_UPDATE_STATUS` |
| Salary | `SALARY_ALL`, `SALARY_SELF` | `SALARY_MANAGE` (requires `SALARY_ALL`) |
| Events | `EVENT_ALL`, `EVENT_DEPARTMENT`, `EVENT_SELF` | `EVENT_MANAGE` |
| Chat | `CHAT_ALL`, `CHAT_DEPARTMENT` | `CHAT_DIRECT`, `CHAT_GROUP_MANAGE` |
| Audit log | `AUDIT_ALL` | — |

Module business rules still apply on top of permissions, e.g. only the assignee can move their task to `SUBMITTED`, and approvals follow the rank rule (a user whose role has `LEAVE_DEPARTMENT` + `LEAVE_APPROVE` can approve leave of lower-ranked users in their department only).

### 3.5 Seeded permissions of the seeded roles

Flyway gives the seeded roles the permissions below (implied lower scopes added as in §3.3). The Admin can change them afterwards for `HOD`, `TEACHER` and `STUDENT`; `ADMIN` always holds every permission.

| Permission | ADMIN | HOD | TEACHER | STUDENT |
|---|---|---|---|---|
| **User scope** | `USER_ALL` | `USER_DEPARTMENT` | `USER_DEPARTMENT` | `USER_SELF` |
| `USER_CREATE` | ✓ | ✓ | — | — |
| `USER_UPDATE` | ✓ | ✓ | — | — |
| `USER_STATUS` | ✓ | ✓ | — | — |
| `USER_RESET_PASSWORD` | ✓ | ✓ | — | — |
| `USER_DELETE` | ✓ | — | — | — |
| **Department scope** | `DEPARTMENT_ALL` | `DEPARTMENT_SELF` | `DEPARTMENT_SELF` | `DEPARTMENT_SELF` |
| `DEPARTMENT_MANAGE` | ✓ | — | — | — |
| **Role scope** | `ROLE_ALL` | — | — | — |
| `ROLE_MANAGE` | ✓ | — | — | — |
| **Leave scope** | `LEAVE_ALL` | `LEAVE_DEPARTMENT` | `LEAVE_DEPARTMENT` | `LEAVE_SELF` |
| `LEAVE_APPLY` | — | ✓ | ✓ | ✓ |
| `LEAVE_APPROVE` | ✓ | ✓ | ✓ | — |
| **Attendance scope** | `ATTENDANCE_ALL` | `ATTENDANCE_DEPARTMENT` | `ATTENDANCE_DEPARTMENT` | `ATTENDANCE_SELF` |
| `ATTENDANCE_MARK` | ✓ | ✓ | ✓ | — |
| `ATTENDANCE_REPORT` | ✓ | ✓ | ✓ | — |
| **Task scope** *(planned)* | `TASK_ALL` | `TASK_DEPARTMENT` | `TASK_DEPARTMENT` | `TASK_SELF` |
| `TASK_ASSIGN` | ✓ | ✓ | ✓ | — |
| `TASK_UPDATE_STATUS` | ✓ | ✓ | ✓ | ✓ |
| **Salary scope** *(planned)* | `SALARY_ALL` | `SALARY_SELF` | `SALARY_SELF` | — |
| `SALARY_MANAGE` | ✓ | — | — | — |
| **Event scope** *(planned)* | `EVENT_ALL` | `EVENT_DEPARTMENT` | `EVENT_DEPARTMENT` | `EVENT_DEPARTMENT` |
| `EVENT_MANAGE` | ✓ | ✓ | — | — |
| **Chat scope** *(planned)* | `CHAT_ALL` | `CHAT_DEPARTMENT` | `CHAT_DEPARTMENT` | `CHAT_DEPARTMENT` |
| `CHAT_DIRECT` | ✓ | ✓ | ✓ | ✓ |
| `CHAT_GROUP_MANAGE` | ✓ | ✓ | — | — |
| **Audit scope** *(planned)* | `AUDIT_ALL` | — | — | — |

With these seeded permissions the behaviour matches Phase 1:

- **Admin** creates departments, roles and HODs, and can manage everyone in every department.
- **HOD** adds, edits, activates/deactivates and resets passwords of **teachers and students in their own department only** (department scope + rank rule). HODs cannot delete users; they deactivate them instead.
- **Teacher** can view people in their department.
- **Student** can view only their own record.

Example of a custom role: the Admin creates `LAB_ASSISTANT` (level 3, staff, requires department) with `USER_DEPARTMENT`, `ATTENDANCE_DEPARTMENT` and `ATTENDANCE_MARK`. Lab assistants can then see their department's people and mark attendance, but cannot create users or approve leave.

### 3.6 Managing roles and their permissions

- Only users whose role has `ROLE_MANAGE` can create, edit, activate/deactivate or delete roles and change role permissions (by default only the Admin).
- The rank rule applies: a user can only create or edit roles ranked **below** their own, and never their own role or `ADMIN`.
- A user cannot add to a role a permission their own role does not hold, nor a scope wider than their own (e.g. a user with `USER_DEPARTMENT` cannot add `USER_ALL`).
- Adding a scope adds its implied lower scopes (§3.3). Adding an action requires a scope permission for the same module (§3.1).
- A role that still has users cannot be deleted; deactivate it instead, or move its users to another role first.
- Changes take effect on the affected users' **next request**: the backend loads the user, their role and the role's permissions from the database on every request. The frontend picks up the new list on the next `GET /api/auth/me` or login.

---

## 4. Authentication & account security (implemented)

### 4.1 Login
- Users sign in with **mobile number + password**. There is no sign-up page.
- The backend returns a signed **JWT (HS256)** plus the user profile (including their role) and the role's permission list.
- The token is valid for `JWT_EXPIRATION_MINUTES` (default 480 = 8 hours).
- The JWT is sent as `Authorization: Bearer <token>` on every API call.
- Wrong mobile number or password → `401 INVALID_CREDENTIALS` (generic message, so it doesn't reveal which one was wrong).
- Deactivated account → `403 ACCOUNT_DEACTIVATED`.

### 4.2 Super Admin
- Seeded automatically on first startup by `AdminSeeder`, with the system role `ADMIN`:
  - **Mobile:** `9999999999`
  - **Password:** `Test@123`
- Configurable with `ADMIN_MOBILE`, `ADMIN_PASSWORD` and `ADMIN_FULL_NAME`. Seeding only happens when no user with that mobile exists, so a changed admin password survives restarts.
- The admin is **not** forced to change password on first login. They can change it any time from *Change password*.
- The `ADMIN` role cannot be edited, deactivated or deleted, and always holds every permission, so the system can never be left without someone holding `ROLE_MANAGE`.

### 4.3 First-time login (default password)
1. A user with `USER_CREATE` creates an account and picks its role. It gets the **default password** (`DEFAULT_USER_PASSWORD`, default `Welcome@123`) and `mustChangePassword = true`.
2. The user signs in with the default password.
3. Until they change it, the backend blocks **every** endpoint except `GET /api/auth/me` and `POST /api/auth/change-password` (`403 PASSWORD_CHANGE_REQUIRED`). The frontend sends them to the *Change password* screen and won't let them leave it, apart from logging out.
4. After a successful change, `mustChangePassword = false` and a fresh token is issued.

### 4.4 Change password (self)
- Requires current password, new password and confirmation.
- Password policy: 8–64 characters, with at least one uppercase letter, one lowercase letter, one number and one special character.
- The new password must differ from the current password and from the default password.
- **All previously issued tokens are invalidated**. Each JWT carries a password-version claim (`pwv`), which must match the user's `password_changed_at`.

### 4.5 Reset password (by permission)
- A user whose role has `USER_RESET_PASSWORD` can reset the password of users **within their user scope** who rank below them (by default: Admin for anyone, HOD for teachers and students in their department).
- The password is set back to the default password, `mustChangePassword = true`, and the user's existing sessions are invalidated immediately.
- **Forgot password:** there is no self-service flow yet. The login page tells users to ask their HOD or the administrator. OTP/email reset is a candidate for a later phase (see §10).

### 4.6 Activate / deactivate
- Requires `USER_STATUS`, within the user scope and the rank rule.
- A deactivated user cannot log in, and **existing tokens stop working immediately**, because the user is reloaded from the database on every request.
- Activating a user whose role is *one per department* (e.g. HOD) fails if the department already has another active user with that role.

---

## 5. Implemented modules (Phase 1)

### 5.1 User management
Visible to users whose role has any `USER_*` scope permission.

- List users with **search** (name, mobile, email), filters (role, department, status) and pagination. Results are automatically limited to the caller's **effective user scope**: `USER_ALL` → everyone, `USER_DEPARTMENT` → own department, `USER_SELF` → only themselves.
- **Create user** (`USER_CREATE`): full name, mobile (10 digits, starting 6–9, unique; used as the login), email (optional, unique), **role** (one, chosen from active roles ranked below the creator's), department (required when the role requires one).
  - With `USER_ALL`: any active department.
  - With `USER_DEPARTMENT`: **their own** department only.
  - Roles marked *one per department* allow only **one active user per department** (e.g. one active HOD).
- **Edit user** (`USER_UPDATE`), including changing their role to another role ranked below the editor; **activate/deactivate** (`USER_STATUS`); **reset password** (`USER_RESET_PASSWORD`); **delete** (`USER_DELETE`): each allowed only within the caller's scope and the rank rule.
- Buttons and menu items are shown or hidden from the caller's permission list.
- The list shows a *Default password* badge for users who haven't changed their password yet.

### 5.2 Department management
- `DEPARTMENT_ALL` → sees all departments; `DEPARTMENT_SELF` → sees only their own department.
- `DEPARTMENT_MANAGE` (with `DEPARTMENT_ALL`): create, edit, activate/deactivate, delete. A department that still has users can't be deleted; deactivate it instead.
- Department code is stored upper-case and must be unique. Name is unique.
- Each department card shows its HOD and the number of users per role category (staff, students).
- An inactive department keeps its existing users, but new users cannot be added to it.

### 5.3 Dashboard
- Welcome banner with the role and department.
- Counts of departments and of users per role within the user's scope.
- Quick actions (shown according to the user's permissions) and profile summary.

---

## 6. Modules from Phase 2 on

Every module follows the same model: a scope permission (`_ALL` / `_DEPARTMENT` / `_SELF`) on the user's role controls whether the module is visible and which records the user sees; action permissions control what they can do with those records (§3.4).

### 6.1 Leave management (Phase 2 — implemented)
- **Leave types (master data)** are configured by users with `LEAVE_TYPE_MANAGE` + `LEAVE_ALL` (the Admin by default): Casual, Sick, Earned, On-duty and Loss of pay are seeded.
  - **Paid types** carry a **monthly credit per role** (whole or half days, at most 31). A role without a credit cannot take that type.
  - **Unpaid types** (e.g. *Loss of pay*) carry no credit: every role except Admin may take them **without a balance**. They are what people apply for once their paid leave runs out, and payroll (Phase 7) deducts them.
  - **Carry forward** (paid types): the most unused days that move into the next year; `0` (default) resets the balance every January. Counted year by year from the later of the joining year and the year the leave type was created.
  - **Use before Loss of pay** (paid types; seeded on for Casual and Earned leave): while such a type still has days available (by the leave's end month), unpaid leave is refused with a message naming the remaining days. Apply for those first, then the rest as Loss of pay.
- **Monthly accrual:** every user's balance of a paid type grows by the role's monthly credit at the start of each month, from their **joining month** (or January for people who joined earlier), plus anything carried forward from last year. Each user has a *joining date* (set on the user form; defaults to the day the account is created).
- A paid request must fit in what is available **by the month the leave ends**: `carried forward + credited(by that month) − used − pending`. Booking December leave in March can use December's credit, but any leave booked counts against the whole year's balance. When it doesn't fit, the error suggests applying the rest as Loss of pay, and the apply form offers a one-click switch.
- Users whose role has `LEAVE_APPLY` apply for leave: type, from/to dates, half-day option, reason, optional attachment.
- **Approval:** a request goes to users who have `LEAVE_APPROVE`, a leave scope covering the applicant, and a higher rank. With the seeded roles this gives: Student → Teacher or HOD of their department; Teacher → HOD; HOD → Admin.
- Statuses: `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED` (cancel allowed while pending).
- **Who is notified:** approvers in the applicant's department when there are any, otherwise institution-wide approvers. Anyone eligible may still decide.
- Balances per user per type per calendar year: *per month*, *carried forward*, *credited so far*, *yearly total*, *used*, *pending*, *available*; unpaid types show days taken. *My leave* also shows a **month-wise balance** per type (credited, taken, pending and running balance for each month; leave counts in the month it falls in). Approvers see the applicant's balance of that type in the approve/reject dialog. Approval re-checks the credited balance under a row lock and records the days as used (unpaid days too). Days are calendar days (from/to inclusive), a half day is 0.5 and only allowed for a single day. A request may not span two years or overlap the applicant's pending/approved leave.
- Rejecting needs a remark. Attachments: PDF/PNG/JPG up to 5 MB, stored in `UPLOAD_DIR`.
- Approved leave is written to attendance as *On leave* (§6.2).
- Notifications to the approver and applicant: in-app, polled every 30 s; pushed over WebSocket from Phase 6.

### 6.2 Attendance & attendance reports (Phase 3 — implemented)
- One record per user per day: `PRESENT`, `ABSENT`, `LATE` or `ON_LEAVE`, with optional check-in/check-out times, remark and who marked it.
- **Marking** (`ATTENDANCE_MARK` with a `_DEPARTMENT` or `_ALL` attendance scope): pick a date (today or earlier) and, with `_ALL`, a department; the sheet lists active people of that department **ranked below the marker** (students, staff or everyone). Bulk *All present* / *Rest absent*, per-person remark, then save. With the seeded roles: Teacher/HOD mark students; HOD marks teachers; Admin marks HODs. Students are grouped by department only (§10 Q1).
- **Staff check-in / check-out** (roles of category `STAFF` with any attendance scope): from the dashboard or *My attendance*. A check-in after `ATTENDANCE_LATE_AFTER` (default 09:30, in `APP_TIME_ZONE`, default Asia/Kolkata) is `LATE`, otherwise `PRESENT`. One check-in and one check-out per day. A higher-ranked marker may also mark staff by hand.
- **Approved leave → *On leave*:** on approval every day of the leave is recorded as `ON_LEAVE`, overriding an earlier mark. A full day of approved leave is locked: marking skips it and check-in is refused. Half-day leave does not override an existing mark and can be marked over.
- **My attendance** (`_SELF` and up): month calendar with colour-coded days, counts and attendance %, day details (times, remark, marked by). People with a wider scope open someone's calendar from the reports.
- **Reports** (`ATTENDANCE_REPORT`, limited to the attendance scope), filtered by date range (≤ 366 days) or month, department, role (or staff/students), name:
  - *Summary*: per person present / late / absent / on leave and attendance %, plus totals.
  - *Monthly*: a day-by-day grid (P / L / A / LV) per person.
  - *Absentees*: every absence in the range.
  - **Export** each as CSV (UTF-8, formula-safe), Excel (.xlsx, Apache POI) or PDF (OpenPDF), up to 5000 rows.
- **Notifications:** a person marked absent gets an in-app notification (once per day, not again when the sheet is re-saved), linking to that month of *My attendance*.
- **Dashboard:** staff see the check-in card; department markers see how many students are marked today; institution-wide reporters see today's coverage across departments. The user list has an *Attendance* link for people inside the caller's attendance scope.
- **Attendance %** = (present + late) / (present + late + absent) × 100. Leave days are not counted against anyone; days with no record are not counted. Reports list active users; Admin is left out.

### 6.3 Task assignment (Phase 4 — implemented)
- Users with `TASK_ASSIGN` assign tasks to lower-ranked users within their task scope (with the seeded roles: Admin → HOD, HOD → Teacher, Teacher → Students in their department).
- Fields: title, description, assignees (users, a whole department, or a role), due date, priority, attachments.
- Workflow: `TODO` → `IN_PROGRESS` → `SUBMITTED` → `COMPLETED` (or `REOPENED`). `TASK_UPDATE_STATUS` lets assignees move their own tasks and assigners complete or reopen tasks they assigned.
- Comments on tasks; overdue highlighting; real-time notifications on assignment and status change.

**As implemented:**
- **Assigning** needs `TASK_ASSIGN` plus a `_DEPARTMENT` or `_ALL` task scope (`_SELF` roles only receive tasks). Assignees are active, non-system users ranked below the assigner, never the assigner; `_DEPARTMENT` reaches the assigner's department only. *Pick people* lists them by name; *Department / role* takes everyone matching a department and/or a role **at creation** (people who join later are not added). At most 1000 assignees.
- **Fields:** title (≤ 150), description (≤ 4000), due date (today or later; an edit may keep a past date), priority `LOW` / `MEDIUM` / `HIGH` / `URGENT`, up to 5 task files.
- **Each assignee has their own status**, activity thread and submitted files. Moves (each needs `TASK_UPDATE_STATUS`):
  - assignee: `TODO`/`REOPENED` → `IN_PROGRESS` → `SUBMITTED`;
  - creator: any open status or `SUBMITTED` → `COMPLETED` (work handed in outside the app); `SUBMITTED`/`COMPLETED` → `REOPENED` with a required remark.
- **Overdue** = `TODO`, `IN_PROGRESS` or `REOPENED` after the due date. Overdue rows are highlighted; a reminder (`TASK_OVERDUE`) goes to each assignee once, every morning at `TASK_OVERDUE_CRON` (default 08:00) and at start-up; it is sent again after the due date moves or the work is reopened.
- **Comments:** between the assignee and the creator only (each sees the other's). Status changes appear in the same thread with their remark.
- **Files:** PDF, PNG/JPG, Word, Excel, PowerPoint, text and zip, 5 MB each, 5 per task and 5 per assignee. Assignees add or remove their files only while their work is open. PDFs and images open in the browser; other types download.
- **Who sees what:** the creator and `_ALL` roles see every assignee; `_DEPARTMENT` roles see tasks created in, or assigned into, their department (only that department's assignees); everyone sees their own work. Only the creator edits, adds or removes assignees, adds files or deletes the task.
- **Notifications:** `TASK_ASSIGNED` (new assignees), `TASK_UPDATED` (details changed, task withdrawn or assignee removed — to open work only), `TASK_STATUS_CHANGED` (submitted → creator; completed/reopened → assignee), `TASK_COMMENTED` (to the other party), `TASK_OVERDUE`.
- **Screens:** *Tasks* (`/tasks`) with tabs *Assigned to me* (list or board), *Assigned by me* and *Department* / *All tasks*; filters for status, priority, overdue and title. Task page (`/tasks/{id}`) with *My work*, the assignee table with progress and actions, and each assignee's thread. A dashboard card shows open, overdue, due-in-3-days and to-review counts.

### 6.4 Salary management (users in `STAFF`-category roles, except Admin)
- Users with `SALARY_MANAGE` (requires `SALARY_ALL`) define the salary structure per staff member: basic pay, allowances (HRA, DA, …), deductions (PF, tax, leave without pay).
- Monthly payroll run generates payslips; unpaid leave from the leave module feeds deductions.
- Staff whose role has `SALARY_SELF` view and download **their own** payslips (PDF).
- There is no department-level salary scope, so HODs never see other staff's salary unless their role is given `SALARY_ALL`.

### 6.5 Event management
- Users with `EVENT_MANAGE` create events within their scope: `EVENT_ALL` → **institution-wide** events; `EVENT_DEPARTMENT` → **department** events.
- Fields: title, description, date/time, venue, audience (roles and/or departments), banner image.
- Institution-wide events are visible to everyone whose role has any event scope permission.
- Calendar and list views, with upcoming events on the dashboard.
- Optional RSVP/registration, with notifications to the target audience.

### 6.6 Real-time chat (WebSocket)
- **Spring WebSocket + STOMP**, with SockJS fallback, at `/ws`.
- **JWT authentication on the STOMP `CONNECT` frame.** The same token and validation as the REST API, so deactivated users and changed passwords are rejected.
- One-to-one chat (`CHAT_DIRECT`) with users inside the chat scope (`CHAT_DEPARTMENT` → own department; `CHAT_ALL` → anyone), plus department group chats managed by users with `CHAT_GROUP_MANAGE`.
- Messages are persisted in PostgreSQL, with history pagination, unread counts, read receipts and online/offline presence.
- Typing indicators; optional file/image sharing.
- Topics: `/user/queue/messages` (direct), `/topic/department.{id}` (group), `/user/queue/notifications` (leave/task/event notifications).

### 6.7 Notifications
- In-app notification centre (bell with unread badge, mark read / mark all read). Phase 2 polls it over REST; Phase 6 pushes it over the WebSocket connection.
- Optional email/SMS later.

### 6.8 Role management UI (Phase 1.1)
- *Roles* screen for users with `ROLE_ALL` (view) and `ROLE_MANAGE` (change).
- Role list: name, code, level, category, number of users, active status.
- Create / edit role: name, code, description, level, requires department, one per department, category.
- **Permissions tab:** permissions grouped by module. Each module shows its scope as a single choice (*None / Self / Department / All*) plus checkboxes for its action permissions.
  - Choosing a scope automatically ticks the implied lower scopes (§3.3); action checkboxes are disabled while the module's scope is *None*.
  - Options the editor is not allowed to add (§3.6) are disabled.
  - Saving shows how many users the change affects.
- Activate / deactivate; delete only when no users have the role.
- Changes are effective on the affected users' next request.

---

## 7. API reference

Base URL: `http://localhost:8080/api`. All endpoints except login require `Authorization: Bearer <token>`.

### Auth
| Method | Path | Description |
|---|---|---|
| POST | `/auth/login` | `{ mobile, password }` → `{ accessToken, tokenType, expiresAt, mustChangePassword, user, permissions[] }` (`user.role` = `{ id, code, name, level }`; `permissions` = the role's permissions, including implied scopes) |
| POST | `/auth/change-password` | `{ currentPassword, newPassword, confirmPassword }` → new auth response with a fresh token |
| GET | `/auth/me` | Current user profile + permissions |

### Users
Every endpoint first requires a `USER_*` scope permission; results and targets are limited to that scope and the rank rule.

| Method | Path | Permission | Description |
|---|---|---|---|
| GET | `/users?search=&roleId=&category=&departmentId=&active=&page=0&size=10` | any `USER_*` scope | Paged list within scope |
| GET | `/users/{id}` | any `USER_*` scope | Single user |
| POST | `/users` | `USER_CREATE` | `{ fullName, mobile, email?, roleId, departmentId?, joiningDate?, password }` (`joiningDate` defaults to today; leave accrues from its month) |
| PUT | `/users/{id}` | `USER_UPDATE` | Same body as create, without `password`; `joiningDate: null` keeps the current one |
| PATCH | `/users/{id}/status` | `USER_STATUS` | `{ active: true \| false }` |
| POST | `/users/{id}/reset-password` | `USER_RESET_PASSWORD` | Reset to default password |
| DELETE | `/users/{id}` | `USER_DELETE` | Permanently delete |

### Roles (Phase 1.1)
| Method | Path | Permission | Description |
|---|---|---|---|
| GET | `/permissions` | `ROLE_ALL` | Permission catalogue grouped by module (scopes + actions) |
| GET | `/roles?active=` | `ROLE_ALL` | All roles with level, category and user count |
| GET | `/roles/assignable` | `USER_CREATE` or `USER_UPDATE` | Active roles ranked below the caller (for the user form) |
| GET | `/roles/{id}` | `ROLE_ALL` | Role details + its permissions |
| POST | `/roles` | `ROLE_MANAGE` | `{ name, code, description?, level, requiresDepartment, onePerDepartment, category, permissions[] }` |
| PUT | `/roles/{id}` | `ROLE_MANAGE` | Same body as create |
| PUT | `/roles/{id}/permissions` | `ROLE_MANAGE` | `{ permissions: [] }` → replaces the set; implied scopes added automatically; returns the saved set and the number of affected users |
| PATCH | `/roles/{id}/status` | `ROLE_MANAGE` | `{ active }` |
| DELETE | `/roles/{id}` | `ROLE_MANAGE` | Only when no users have the role |

Invalid combinations (action without a scope, adding beyond the editor's own permissions, editing a role at or above the editor's rank, changing `ADMIN`) → `400 BAD_REQUEST` or `403 FORBIDDEN`.

### Departments
| Method | Path | Permission | Description |
|---|---|---|---|
| GET | `/departments` | `DEPARTMENT_ALL` or `DEPARTMENT_SELF` | List within scope, with HOD and counts |
| GET | `/departments/{id}` | `DEPARTMENT_ALL` or `DEPARTMENT_SELF` | Single department |
| POST | `/departments` | `DEPARTMENT_MANAGE` + `DEPARTMENT_ALL` | `{ name, code, description? }` |
| PUT | `/departments/{id}` | `DEPARTMENT_MANAGE` + `DEPARTMENT_ALL` | Same body as create |
| PATCH | `/departments/{id}/status` | `DEPARTMENT_MANAGE` + `DEPARTMENT_ALL` | `{ active }` |
| DELETE | `/departments/{id}` | `DEPARTMENT_MANAGE` + `DEPARTMENT_ALL` | Only when it has no users |

### Leave (Phase 2)
| Method | Path | Permission | Description |
|---|---|---|---|
| GET | `/leave-types?active=` | any leave scope | Leave types with quotas per role |
| POST | `/leave-types` | `LEAVE_TYPE_MANAGE` + `LEAVE_ALL` | `{ name, code, description?, paid, carryForwardMax?, useBeforeUnpaid?, quotas: [{ roleId, days }] }` — `days` = credit per month (0.5–31, whole or half); carry-forward 0–366 in half days; all three ignored for unpaid types |
| PUT | `/leave-types/{id}` | `LEAVE_TYPE_MANAGE` + `LEAVE_ALL` | Same body as create |
| PATCH | `/leave-types/{id}/status` | `LEAVE_TYPE_MANAGE` + `LEAVE_ALL` | `{ active }` |
| DELETE | `/leave-types/{id}` | `LEAVE_TYPE_MANAGE` + `LEAVE_ALL` | Only when no request uses it |
| GET | `/leaves?status=&leaveTypeId=&departmentId=&userId=&year=&search=&page=&size=` | any leave scope | Requests within scope; each has `canDecide` / `canCancel` |
| GET | `/leaves/pending-approvals` | `LEAVE_APPROVE` | Pending requests the caller may decide |
| GET | `/leaves/balances?userId=&year=` | any leave scope (other users: scope must cover them) | Per type: `perMonth`, `quota` (year), `credited` (so far), `used`, `pending`, `available`; unpaid types have `unlimited: true` and `available: null` |
| GET | `/leaves/ledger?leaveTypeId=&year=&userId=` | as balances | Month-wise `{ carriedForward, perMonth, months: [{ month, credited, taken, pending, balance }] }` (`balance` null for unpaid) |
| GET | `/leaves/{id}` | leave scope covering the applicant | Single request |
| POST | `/leaves` (multipart) | `LEAVE_APPLY` | Part `request`: `{ leaveTypeId, fromDate, toDate, halfDay, reason }`; optional part `attachment` |
| POST | `/leaves/{id}/cancel` | applicant only, while pending | |
| POST | `/leaves/{id}/approve` | `LEAVE_APPROVE` + scope covering applicant + higher rank | `{ remark? }` — deducts the balance |
| POST | `/leaves/{id}/reject` | same as approve | `{ remark }` (required) |
| GET | `/leaves/{id}/attachment` | leave scope covering the applicant | The file |

### Attendance (Phase 3)
| Method | Path | Permission | Description |
|---|---|---|---|
| GET | `/attendance/today` | any attendance scope | Own record today, `canCheckIn` (staff), `lateAfter` |
| POST | `/attendance/check-in` | any attendance scope, `STAFF` role | `PRESENT`, or `LATE` after the cut-off; 409 if already checked in; 400 on a full day of leave |
| POST | `/attendance/check-out` | same | Needs today's check-in |
| GET | `/attendance/sheet?date=&departmentId=&category=` | `ATTENDANCE_MARK` + `_DEPARTMENT`/`_ALL` | People the caller may mark (active, same department, ranked below) with their current record. `departmentId` required with `_ALL` |
| PUT | `/attendance/sheet` | same | `{ date, entries: [{ userId, status, remark? }] }` → `{ saved, skipped }` (full-day leave is skipped). No future dates |
| GET | `/attendance/calendar?userId=&month=yyyy-MM` | attendance scope covering the user | One person's month + counts |
| GET | `/attendance/records?from=&to=&status=&departmentId=&roleId=&category=&userId=&search=&page=&size=` | any attendance scope | Records within scope, newest first |
| GET | `/attendance/reports/summary?from=&to=&…filters&page=&size=` | `ATTENDANCE_REPORT` | `{ totals, rows: page of { user, counts } }` |
| GET | `/attendance/reports/monthly?month=&…filters&page=&size=` | `ATTENDANCE_REPORT` | `{ month, days, rows: page of { user, days[], counts } }` |
| GET | `/attendance/reports/export?report=SUMMARY\|MONTHLY\|ABSENTEES&format=CSV\|XLSX\|PDF&from=&to=&month=&…filters` | `ATTENDANCE_REPORT` | File download (`Content-Disposition: attachment`) |

`counts` = `{ present, late, absent, onLeave, recorded, percentage }`.

### Tasks (Phase 4)
| Method | Path | Permission | Description |
|---|---|---|---|
| GET | `/tasks/assigned-to-me?status=&priority=&overdue=&search=&page=&size=` | any task scope | Own work, by due date |
| GET | `/tasks?createdByMe=&status=&priority=&overdue=&departmentId=&search=&page=&size=` | any task scope | Tasks the caller created, or every task in scope; `status` = someone in that status; rows carry `progress` counts |
| GET | `/tasks/stats` | any task scope | `{ assignedOpen, assignedOverdue, dueSoon, toReview, createdOverdue }` |
| GET | `/tasks/assignee-options` | `TASK_ASSIGN` + `_DEPARTMENT`/`_ALL` | Departments and roles the caller may assign to |
| GET | `/tasks/assignable-users?search=&departmentId=&roleId=` | same | `{ total, users }` (first 50) |
| GET | `/tasks/{id}` | creator, assignee, or task scope | Task, files, visible assignments with `allowedStatuses`, `myAssignmentId`, `canManage` |
| POST | `/tasks` (multipart) | same as assignee-options | Part `request`: `{ title, description?, dueDate, priority, userIds? \| departmentId? + roleId? }`; parts `files` (≤ 5) |
| PUT | `/tasks/{id}` | creator + `TASK_ASSIGN` | `{ title, description?, dueDate, priority }` |
| DELETE | `/tasks/{id}` | same | Deletes the task, its threads and files |
| POST | `/tasks/{id}/assignees` | same | `{ userIds? \| departmentId? + roleId? }`; people already on the task are skipped |
| POST | `/tasks/{id}/files` (multipart `file`) | same | Adds a task file |
| DELETE | `/tasks/assignments/{assignmentId}` | same | Removes an assignee (not the last one) |
| POST | `/tasks/assignments/{assignmentId}/status` | `TASK_UPDATE_STATUS` + assignee or creator | `{ status, remark? }` — remark required for `REOPENED` |
| GET | `/tasks/assignments/{assignmentId}/activity` | creator, assignee, or scope covering the assignee | Comments and status changes, oldest first |
| POST | `/tasks/assignments/{assignmentId}/comments` | assignee or creator | `{ body }` |
| POST | `/tasks/assignments/{assignmentId}/files` (multipart `file`) | assignee, while open | Adds a submitted file |
| GET | `/tasks/files/{fileId}` | who can see the task / that assignment | The file |
| DELETE | `/tasks/files/{fileId}` | uploader (creator, or assignee while open) | |

### Notifications (Phase 2)
| Method | Path | Description |
|---|---|---|
| GET | `/notifications?unreadOnly=&page=&size=` | Own notifications, newest first |
| GET | `/notifications/unread-count` | `{ count }` |
| PATCH | `/notifications/{id}/read` | Mark one read |
| POST | `/notifications/read-all` | Mark all read; returns `{ count }` updated |

### Error format
```json
{
  "timestamp": "2026-10-28T04:49:40Z",
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "Please correct the highlighted fields",
  "path": "/api/users",
  "fieldErrors": { "mobile": "Mobile number must be 10 digits and start with 6-9" }
}
```
Codes: `INVALID_CREDENTIALS`, `ACCOUNT_DEACTIVATED`, `PASSWORD_CHANGE_REQUIRED`, `UNAUTHORIZED`, `FORBIDDEN`, `NOT_FOUND`, `CONFLICT`, `BAD_REQUEST`, `VALIDATION_FAILED`, `FILE_TOO_LARGE`, `INTERNAL_ERROR`.

---

## 8. Data model

```
departments                     users                                   roles
-----------                     -----                                   -----
id            PK                id                     PK               id                   PK
name          UNIQUE            full_name                               code                 UNIQUE
code          UNIQUE            mobile                 UNIQUE (login)   name                 UNIQUE
description                     email                  UNIQUE           description
active                          password_hash          (BCrypt)         level                (1 = highest)
created_at                      role_id                FK → roles       requires_department
updated_at                      department_id          FK → departments one_per_department
                                active                                  category             (STAFF | STUDENT)
                                must_change_password                    active
                                password_changed_at    (token version)  system               (true only for ADMIN)
                                last_login_at                           created_at, updated_at
                                created_by             FK → users
                                created_at, updated_at

permissions                                             role_permissions
-----------                                             ----------------
code          PK  (e.g. USER_DEPARTMENT)                role_id      FK → roles        ┐ PK
module            (USER, DEPARTMENT, ROLE, …)           permission   FK → permissions  ┘
kind              (SCOPE | ACTION)                      granted_by   FK → users
scope_level       (ALL | DEPARTMENT | SELF; NULL for actions)
description                                             granted_at
```

- `roles` holds the seeded and custom roles. `users.role_id` gives each user exactly one role.
- `permissions` is the catalogue (§3.4), seeded by Flyway.
- `role_permissions` holds each role's permissions, including implied lower scopes. **This is what the backend checks**, through the user's role.
- `users.department_id` must be set when the user's role has `requires_department`, and NULL for `ADMIN`.
- **Migration from Phase 1:** the existing `users.role` enum column and the old `role_permissions (role, permission, scope)` table are replaced. A Flyway migration creates `roles` and `permissions`, seeds the four roles and the catalogue, rebuilds `role_permissions` from the old table's rows (with implied scopes), sets `users.role_id` from the old enum value, then drops the old column and table. Nobody gains or loses access during the switch.

- **Phase 2 (`V3__leave_and_notifications.sql`):** `leave_types`, `leave_type_quotas (leave_type_id, role_id, days_per_year)`, `leave_requests` (user, type, from/to, half_day, days, reason, attachment, status, decided_by/at, remark, version), `leave_balances (user_id, leave_type_id, year, used)`, `notifications (user_id, type, title, body, link, read_at)`; adds `LEAVE_TYPE_MANAGE` to the catalogue.
- **Phase 2 change (`V4__leave_monthly_accrual.sql`):** `users.joining_date` (existing users: their creation date); `leave_type_quotas.days_per_year` → `days_per_month` (yearly ÷ 12, rounded to the nearest half day); credits removed from unpaid types.
- **Phase 2 change (`V6__leave_rules.sql`):** `leave_types.carry_forward_max` (default 0) and `leave_types.use_before_unpaid` (on for CL and EL).
- **Phase 4 (`V7__tasks.sql`):** `tasks (title, description, due_date, priority, created_by, target_department_id, target_role_id, version)`, `task_assignees (task_id, user_id, status, status_changed_at, submitted_at, completed_at, overdue_notified_at, version)` unique `(task_id, user_id)`, `task_comments (assignee_id, author_id, body, status)` (a comment or a status change), `task_attachments (task_id, assignee_id NULL = task file, uploaded_by, stored_name, file_name, content_type, size_bytes)`.
- **Phase 3 (`V5__attendance.sql`):** `attendance_records (user_id, date, status, check_in, check_out, marked_by, leave_request_id, remark)`, unique `(user_id, date)`; leave approved earlier is back-filled as `ON_LEAVE`.

The schema is managed by **Flyway** (`backend/src/main/resources/db/migration`). Hibernate only validates it (`ddl-auto: validate`).

---

## 9. Non-functional requirements

- **Security:** BCrypt password hashing; stateless JWT; CORS restricted to configured origins; tokens invalidated on deactivation, password change and reset; role permissions read from the database on every request so changes apply immediately; consistent JSON errors; no user enumeration on login.
- **Configuration:** everything sensitive comes from environment variables: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` (≥ 32 chars, **must** be changed in production), `JWT_EXPIRATION_MINUTES`, `DEFAULT_USER_PASSWORD`, `ADMIN_MOBILE`, `ADMIN_PASSWORD`, `ADMIN_FULL_NAME`, `CORS_ALLOWED_ORIGINS`, `SERVER_PORT`, `UPLOAD_DIR`, `APP_TIME_ZONE` (attendance "today", default `Asia/Kolkata`), `ATTENDANCE_LATE_AFTER` (default `09:30`), `TASK_OVERDUE_CRON` (default `0 0 8 * * *`).
- **UI:** responsive (phone, tablet, desktop), accessible labels, "Teal Fresh" theme (below).
- **Auditability (planned):** audit log of who created, changed, reset or deleted which user, who created or changed which role, and who added or removed which permission on a role, and when.

### Theme: Teal Fresh
Fresh, technical, approachable. Defined as Tailwind tokens in `frontend/src/tailwind.css`.

| Token | Hex | Tailwind class |
|---|---|---|
| Background | `#F8FAFC` | `bg-background` |
| Primary | `#0D9488` | `bg-primary`, `text-primary` |
| Primary hover | `#0F766E` | `bg-primary-hover` |
| Primary dark (sidebar) | `#134E4A` | `bg-primary-dark` |
| Cards | `#FFFFFF` | `bg-card` |
| Accent | `#CCFBF1` | `bg-accent` |

Shared component classes: `.card`, `.btn-primary`, `.btn-secondary`, `.btn-danger`, `.form-label`, `.form-input`, `.form-error`, `.badge`.

---

## 10. Assumptions & open questions

**Assumptions:**
1. Login identifier is the **mobile number**. Email is optional.
2. All new users and every reset share one configurable **default password** (`Welcome@123`), which must be changed at first login.
3. The seeded Super Admin is not forced to change `Test@123`. It is recommended to change it after the first login.
4. Only one Admin user exists; the `ADMIN` role cannot be assigned, edited or deleted from the UI.
5. Deleting a user is permanent; by default only the Admin role has `USER_DELETE`, and HODs deactivate instead.
6. By default teachers can view everyone in their department, including other teachers and the HOD.
7. Each user has exactly **one role**; access = that role's permissions. There are no per-user permission overrides.
8. Roles are created and edited by users with `ROLE_MANAGE` (by default only the Admin).
9. Adding a higher scope to a role stores the implied lower scopes as real rows; removing the higher scope does not remove them automatically.

**Open questions for upcoming phases:**
1. Do students need **class / semester / section** groupings, and teacher-to-subject mapping, for attendance and tasks? *(Phase 3 marks attendance per department; groups can be added later as a sheet filter.)*
2. Should there be a **self-service forgot-password** flow (OTP via SMS or email)? Which provider?
3. Should leave credits differ per department, or only per role? *(Implemented per role only.)*
4. Should leave count only working days (skip weekends/holidays) instead of calendar days? Is there a holiday calendar for attendance?
5. Leave **encashment** of unused days? *(Carry-forward is configurable per leave type; encashment is not built.)*
6. Which paid types must be used before *Loss of pay*? *(Configurable per leave type; seeded for Casual and Earned leave.)*
7. Salary: is statutory compliance (PF/ESI/TDS rules) required, or simple configurable components?
8. Chat: should students be able to message other students?
9. Should one person be allowed to belong to more than one department?
10. Should HOD-level roles ever receive `ROLE_MANAGE` (to create roles below them), or should it stay Admin-only?
11. Should removing a higher scope from a role also remove the implied lower scopes it added?
12. Should roles be institution-wide only, or can a department have its own roles?

---

## 11. Roadmap

| Phase | Scope | Status |
|---|---|---|
| 1 | Auth (login, first-login change, change/reset password), user management, departments, fixed-role permission table, theme | **Done** |
| 1.1 | Custom roles: role management (create/edit roles with level, category and department rules), permissions attached to roles with `_ALL` / `_DEPARTMENT` / `_SELF` scopes and implied lower scopes, permission catalogue, migration from the fixed role enum, Roles screen | **Done** |
| 2 | Leave management + notifications | **Done** |
| 3 | Attendance (marking, staff check-in, approved leave as *On leave*), reports and CSV/Excel/PDF exports; leave changed to monthly accrual with Loss of pay | **Done** |
| 4 | Task assignment: assign to people / a department / a role, per-assignee status workflow, comments, files, overdue reminders, board view | **Done** |
| 5 | Event management | Planned |
| 6 | Real-time chat (WebSocket/STOMP + JWT) | Planned |
| 7 | Salary management + payslips | Planned |
| 8 | Audit log | Planned |
