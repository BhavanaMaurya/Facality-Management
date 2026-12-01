# EduSphere — Business Requirements Document (BRD)

| | |
|---|---|
| **Project** | EduSphere — Institution Management System |
| **Document** | Business Requirements Document (BRD) |
| **Version** | 1.0 |
| **Status** | Draft for review |
| **Date** | 2026-10-30 |
| **Companion document** | [Functional Requirements Document (FRD)](FRD.md) |
| **Source** | [REQUIREMENTS.md](../REQUIREMENTS.md) (last updated 2026-10-30) |

---

## Table of contents

1. [Document control](#1-document-control)
2. [Executive summary](#2-executive-summary)
3. [Business background and problem statement](#3-business-background-and-problem-statement)
4. [Business objectives and success metrics](#4-business-objectives-and-success-metrics)
5. [Scope](#5-scope)
6. [Stakeholders and user roles](#6-stakeholders-and-user-roles)
7. [Access control principle](#7-access-control-principle)
8. [Business requirements by module](#8-business-requirements-by-module)
    1. [Authentication and account security](#81-authentication-and-account-security-phase-1--done)
    2. [User management](#82-user-management-phase-1--done-permission-based-from-11)
    3. [Department management](#83-department-management-phase-1--done)
    4. [Role management](#84-role-management-phase-11--planned)
    5. [Dashboard](#85-dashboard-phase-1--done)
    6. [Leave management](#86-leave-management-phase-2--planned)
    7. [Attendance and reports](#87-attendance-and-reports-phase-3--planned)
    8. [Task assignment](#88-task-assignment-phase-4--planned)
    9. [Salary management](#89-salary-management-phase-7--planned)
    10. [Event management](#810-event-management-phase-5--planned)
    11. [Real-time chat](#811-real-time-chat-phase-6--planned)
    12. [Notifications](#812-notifications-with-phase-2)
    13. [Audit log](#813-audit-log-phase-8--planned)
9. [Business rules](#9-business-rules)
10. [Assumptions, constraints and dependencies](#10-assumptions-constraints-and-dependencies)
11. [Risks and mitigations](#11-risks-and-mitigations)
12. [Roadmap and release plan](#12-roadmap-and-release-plan)
13. [Open questions](#13-open-questions)
14. [Glossary and sign-off](#14-glossary-and-sign-off)

---

## 1. Document control

| Version | Date | Change |
|---|---|---|
| 1.0 | 2026-10-30 | First draft. Includes the move from role-based to permission-based module access. |
| 1.1 | 2026-10-30 | Replaced per-user permissions with custom roles: the Admin creates roles and adds permissions to each; one role per user. |

---

## 2. Executive summary

EduSphere is a web portal that lets one educational institution run its people, departments and day-to-day academic operations in one place. A single Super Admin creates every account; there is no public sign-up.

Users are organised by department. Each department has one Head of Department (HOD), with teachers and students under them. **The Admin creates roles and adds permissions to each role; every user has one role, and what they can open and do is exactly that role's permissions.** Each module has three access levels (whole institution, own department, or own records only), and a higher level always includes the lower ones.

Phase 1 (login, user management, departments) is live. The next release (Phase 1.1) adds custom roles managed by the Admin, each with its own permissions. Later phases add leave, attendance, tasks, events, chat and salary.

---

## 3. Business background and problem statement

*The current-state description below is assumed and should be confirmed with stakeholders.*

The institution today manages staff, students and department work through scattered spreadsheets, paper registers and messaging apps. That causes four problems:

- **No single source of truth** for who belongs to which department, who the HOD is, and who is active.
- **Weak access control.** Shared files expose data to people who should not see it, such as salaries or other departments' records.
- **Slow approvals.** Leave requests, task follow-ups and attendance corrections depend on manual chasing.
- **Rigid roles.** When roles and their access are hard-coded, the institution cannot add a new kind of user (for example, a lab assistant) or change what a role can do without a code change.

EduSphere solves these with a central, permission-controlled portal where every action is limited to the right people and the right records.

---

## 4. Business objectives and success metrics

The system must give the institution one controlled place to manage people and academic operations. Targets below are proposed and need sign-off.

| ID | Objective | Proposed success measure |
|---|---|---|
| BO-01 | Centralise all staff, student and department records | 100% of active users and departments held in EduSphere within 1 month of go-live |
| BO-02 | Ensure every user sees only the data they are allowed to see | Zero unauthorised data access incidents; every API call checked against the user's permissions |
| BO-03 | Let the institution define its own roles and what each role can do | Admin can create a role with its permissions, or change a role's permissions, in under 5 minutes with no code change |
| BO-04 | Secure accounts by default | 100% of new and reset accounts forced to change the default password at first login |
| BO-05 | Speed up leave approvals (Phase 2) | Average approval time under 24 hours |
| BO-06 | Digitise attendance and reporting (Phase 3) | Daily attendance marked in-app for all departments; monthly report exported in one click |
| BO-07 | Track work assigned across the hierarchy (Phase 4) | Every assigned task has an owner, due date and status |
| BO-08 | Improve communication (Phases 5–6) | Events and department messages delivered in-app in real time |

---

## 5. Scope

EduSphere covers one institution, its departments and four kinds of user (Admin, HOD, Teacher, Student), delivered in phases.

**In scope**

| Module | Phase | Status |
|---|---|---|
| Authentication and account security | 1 | Done |
| User management | 1 | Done |
| Department management | 1 | Done |
| Dashboard | 1 | Done |
| Custom roles and role permission management | 1.1 | Planned (next) |
| Leave management and notifications | 2 | Planned |
| Attendance and reports | 3 | Planned |
| Task assignment | 4 | Planned |
| Event management | 5 | Planned |
| Real-time chat | 6 | Planned |
| Salary management and payslips | 7 | Planned |
| Audit log | 8 | Planned |

**Out of scope**

- Public sign-up or self-registration.
- More than one institution (multi-tenant use).
- Self-service forgot-password (OTP or email), which is a candidate for a later phase.
- Fee collection, admissions, timetables, exams and grading.
- Native mobile apps (the web portal is responsive instead).
- Statutory payroll compliance (PF/ESI/TDS filings) unless confirmed (see Open questions).

---

## 6. Stakeholders and user roles

Four roles are seeded and the Admin can create more (for example Lab Assistant or Librarian); one seeded Super Admin sits above all departments.

```
                Super Admin (ADMIN)
                       │
        ┌──────────────┼──────────────┐
   Department A   Department B   Department C
        │
       HOD            ← one active HOD per department
        │
   ┌────┴─────┐
Teachers   Students
```

**User roles**

| Role | Who | Department | Main business need |
|---|---|---|---|
| Super Admin (`ADMIN`) | One seeded account | None | Set up departments, create all users, create roles and set what each role can do |
| Head of Department (`HOD`) | One active per department | Required | Manage teachers and students of their department, approve leave, run department events |
| Teacher (`TEACHER`) | Teaching staff | Required | View department colleagues and students, mark attendance, assign tasks to students |
| Student (`STUDENT`) | Enrolled students | Required | View own record, apply for leave, see tasks, attendance and events |

**Other stakeholders**

| Stakeholder | Interest |
|---|---|
| Institution management | Accurate records, controlled data access, reports |
| Accounts / payroll staff | Salary structures and payslips (Phase 7) |
| IT / system administrators | Hosting, configuration, backups, security |
| Development team | Clear, testable requirements |

---

## 7. Access control principle

Access to every module is decided by permissions, and permissions belong to roles. Roles are not fixed: the Admin creates roles (for example HOD, Teacher, Student, Lab Assistant) and adds permissions to each. Every user has exactly one role, and what they can open and do is exactly that role's permissions.

**What a role holds**

| Attribute | Meaning |
|---|---|
| Name and code | e.g. Teacher / `TEACHER` |
| Level | Position in the hierarchy; 1 is the highest (Admin). Used by the rank rule. |
| Requires department | Users with this role must belong to a department |
| One per department | Only one active user with this role per department (e.g. HOD) |
| Category | Staff or Student, used for counts, attendance and salary |
| Permissions | The access levels and actions the role carries |

**Seeded roles.** Four roles exist from day one: Admin (level 1, locked), HOD (level 2, one per department), Teacher (level 3) and Student (level 4). HOD, Teacher and Student can be renamed or have their permissions changed; Admin cannot.

**Three access levels per module**

| Permission | Who can be seen and acted on | Example |
|---|---|---|
| `<MODULE>_ALL` | Everyone in the institution | `USER_ALL`: see and manage users in every department |
| `<MODULE>_DEPARTMENT` | Only the user's own department | `USER_DEPARTMENT`: see and manage users in own department |
| `<MODULE>_SELF` | Only the user's own records | `USER_SELF`: see only own profile |

**Higher levels include lower ones.** Adding `USER_ALL` to a role also adds `USER_DEPARTMENT` and `USER_SELF`. Adding `USER_DEPARTMENT` also adds `USER_SELF`.

**Actions are separate.** The access level decides *which records* a role's users see. Action permissions (for example `USER_CREATE`, `USER_DELETE`, `LEAVE_APPROVE`) decide *what they can do* with those records.

**No per-user exceptions.** To give one person different access, assign them a different role or create a new one. Changing a role's permissions changes access for everyone with that role.

**Business example:** the Admin creates a Lab Assistant role (level 3, staff) with `USER_DEPARTMENT`, `ATTENDANCE_DEPARTMENT` and `ATTENDANCE_MARK`. Lab assistants can see their department's people and mark attendance, but cannot create users or approve leave, with no code change.

**Rank still matters.** A person can only manage users, and roles, ranked below their own role. Nobody manages the Admin or themselves through user management.

---

## 8. Business requirements by module

Each requirement has an ID (BR-xx) that the FRD traces to. Priority: **Must** = needed for the phase to go live; **Should** = important but can follow; **Could** = nice to have.

### 8.1 Authentication and account security (Phase 1 — Done)

| ID | Requirement | Priority |
|---|---|---|
| BR-01 | Users sign in with mobile number and password; there is no public sign-up. | Must |
| BR-02 | One Super Admin account is created automatically at first startup. | Must |
| BR-03 | New and reset accounts get a default password and must change it at first login before using anything else. | Must |
| BR-04 | Users can change their own password; passwords must meet a strength policy. | Must |
| BR-05 | Deactivating a user, resetting their password, or a password change ends their existing sessions at once. | Must |
| BR-06 | Login errors must not reveal whether the mobile number or the password was wrong. | Must |

### 8.2 User management (Phase 1 — Done; permission-based from 1.1)

| ID | Requirement | Priority |
|---|---|---|
| BR-07 | Authorised users can list and search users, limited to their access level (all, department, or self). | Must |
| BR-08 | Authorised users can create users within their access level and assign each exactly one role ranked below their own. | Must |
| BR-09 | Authorised users can edit, activate/deactivate and reset the password of users below them within their access level. | Must |
| BR-10 | Only users with the delete permission can permanently delete a user; others deactivate instead. | Must |
| BR-11 | Each department has at most one active HOD. | Must |
| BR-12 | Users still on the default password are clearly flagged in the list. | Should |

### 8.3 Department management (Phase 1 — Done)

| ID | Requirement | Priority |
|---|---|---|
| BR-13 | Authorised users can create, edit, activate/deactivate and delete departments. | Must |
| BR-14 | A department with users cannot be deleted, only deactivated; no new users can join an inactive department. | Must |
| BR-15 | Department name and code are unique. | Must |
| BR-16 | Each department shows its HOD and counts of teachers and students. | Should |
| BR-17 | Users with department-level access see only their own department. | Must |

### 8.4 Role management (Phase 1.1 — Planned)

| ID | Requirement | Priority |
|---|---|---|
| BR-18 | Authorised users can create, edit, activate/deactivate and delete roles without a code change. A role with users cannot be deleted. | Must |
| BR-19 | Each role has a name, a hierarchy level, a staff/student category, and rules for needing a department and allowing only one active holder per department. | Must |
| BR-20 | Permissions are added to roles. Every module offers ALL, DEPARTMENT and SELF access levels where meaningful. | Must |
| BR-21 | Adding a higher level to a role automatically adds the lower levels of the same module. | Must |
| BR-22 | Each user has exactly one role; their access is exactly that role's permissions, with no per-user overrides. | Must |
| BR-23 | Changing a role's permissions applies to all its users on their next action, with no restart; the screen shows how many users are affected. | Must |
| BR-24 | Only authorised users (Admin by default) manage roles, only roles ranked below their own, and never adding permissions they do not hold. The Admin role is locked. | Must |
| BR-25 | Existing users keep exactly their current access when the change goes live; HOD, Teacher and Student become editable roles. | Must |

### 8.5 Dashboard (Phase 1 — Done)

| ID | Requirement | Priority |
|---|---|---|
| BR-26 | Each user sees a welcome banner, profile summary and counts (departments and users per role) within their access level. | Should |
| BR-27 | Quick actions shown match the user's permissions. | Should |

### 8.6 Leave management (Phase 2 — Planned)

| ID | Requirement | Priority |
|---|---|---|
| BR-28 | Users can apply for leave by type, dates (with half-day), reason and optional attachment. | Must |
| BR-29 | Leave follows an approval chain: Student → Teacher or HOD; Teacher → HOD; HOD → Admin. | Must |
| BR-30 | Leave types and yearly quotas are configurable; balances are tracked per user per year. | Must |
| BR-31 | Pending leave can be cancelled; approved leave updates attendance automatically. | Should |
| BR-32 | Applicants and approvers are notified of new requests and decisions. | Should |

### 8.7 Attendance and reports (Phase 3 — Planned)

| ID | Requirement | Priority |
|---|---|---|
| BR-33 | Authorised staff mark daily student attendance (Present, Absent, Late, On leave). | Must |
| BR-34 | Staff attendance is recorded by check-in/check-out or marked by a manager. | Should |
| BR-35 | Reports show attendance %, absentees and monthly summaries, filtered by date, department, role and user. | Must |
| BR-36 | Reports export to CSV/Excel and PDF. | Should |

### 8.8 Task assignment (Phase 4 — Planned)

| ID | Requirement | Priority |
|---|---|---|
| BR-37 | Authorised users assign tasks downward (Admin → HOD → Teacher → Student) within their access level. | Must |
| BR-38 | Tasks have title, description, assignees, due date, priority and attachments. | Must |
| BR-39 | Tasks move through To do, In progress, Submitted, Completed (or Reopened). | Must |
| BR-40 | Tasks support comments, overdue highlighting and notifications. | Should |

### 8.9 Salary management (Phase 7 — Planned)

| ID | Requirement | Priority |
|---|---|---|
| BR-41 | Authorised users define each staff member's salary structure (basic, allowances, deductions). | Must |
| BR-42 | A monthly payroll run produces payslips; unpaid leave feeds deductions. | Must |
| BR-43 | Staff view and download only their own payslips. | Must |
| BR-44 | Salary has no department-level access, so HODs never see other staff's pay unless their role is given institution-wide salary access. | Must |

### 8.10 Event management (Phase 5 — Planned)

| ID | Requirement | Priority |
|---|---|---|
| BR-45 | Authorised users create institution-wide events (all access) or department events (department access). | Must |
| BR-46 | Events have title, description, date/time, venue, audience and banner image. | Must |
| BR-47 | Events appear in calendar and list views and on the dashboard. | Should |
| BR-48 | Events can take RSVPs and notify their audience. | Could |

### 8.11 Real-time chat (Phase 6 — Planned)

| ID | Requirement | Priority |
|---|---|---|
| BR-49 | Users chat one-to-one with people inside their chat access level. | Must |
| BR-50 | Authorised users manage department group chats. | Should |
| BR-51 | Messages are stored with history, unread counts, read receipts and online status. | Must |
| BR-52 | Chat uses the same login and session rules as the rest of the portal. | Must |

### 8.12 Notifications (with Phase 2)

| ID | Requirement | Priority |
|---|---|---|
| BR-53 | An in-app notification centre receives leave, task and event updates in real time. | Must |
| BR-54 | Email/SMS notifications may be added later. | Could |

### 8.13 Audit log (Phase 8 — Planned)

| ID | Requirement | Priority |
|---|---|---|
| BR-55 | Record who created, changed, reset or deleted which user, and when. | Should |
| BR-56 | Record who granted or revoked which permission for whom, and when. | Should |

---

## 9. Business rules

| ID | Rule |
|---|---|
| RULE-01 | There is exactly one Super Admin. The Admin role is a locked system role: it cannot be assigned, edited or deleted, and holds every permission. |
| RULE-02 | Every user has exactly one role. Users whose role requires a department belong to exactly one department; the Admin belongs to none. |
| RULE-03 | A role marked one-per-department (e.g. HOD) can have at most one active holder per department. |
| RULE-04 | A person can only manage users and roles ranked below their own role, never themselves or the Admin. |
| RULE-05 | Module access comes only from the permissions on the user's role. The system never checks a role's name. |
| RULE-06 | ALL includes DEPARTMENT and SELF; DEPARTMENT includes SELF. Lower levels are added to the role automatically and cannot be removed while a higher level is held. |
| RULE-07 | An action permission works only inside the role's access level for that module and cannot be added without one. |
| RULE-08 | Nobody can add to a role a permission their own role does not hold, or a wider access level than their own. |
| RULE-09 | Changing a role's permissions changes access for every user with that role. |
| RULE-10 | A role with users cannot be deleted; an inactive role cannot be assigned. |
| RULE-11 | All new users and every password reset use one configurable default password, which must be changed at first login. |
| RULE-12 | Deleting a user is permanent. By default only the Admin can delete; HODs deactivate instead. |
| RULE-13 | A department with users cannot be deleted; an inactive department accepts no new users. |
| RULE-14 | Leave goes to higher-ranked users with approval rights over the applicant (seeded roles: Student → Teacher/HOD, Teacher → HOD, HOD → Admin). |
| RULE-15 | Salary data is visible only to the employee (self) and to roles with institution-wide salary access. |

---

## 10. Assumptions, constraints and dependencies

**Assumptions**

1. The mobile number is the login ID; email is optional.
2. The default password for new and reset accounts is `Welcome@123` (configurable).
3. The seeded Admin is not forced to change their password, but should change it after first login.
4. By default, teachers can see everyone in their department, including other teachers and the HOD.
5. Each user has exactly one role, and their access is exactly that role's permissions; there are no per-user overrides. Adding a higher access level to a role stores the lower levels too; removing it leaves them in place.
6. One institution only; users belong to one department.

**Constraints**

- Technology: Java 21 with Spring Boot 4.1 and PostgreSQL on the server; Angular 21 with Tailwind CSS 4 in the browser.
- Secrets (database credentials, token signing key, default passwords) come from environment settings, never from code.
- The portal must work on phones, tablets and desktops.
- Visual theme: "Teal Fresh" (primary teal `#0D9488`).

**Dependencies**

- Phase 1.1 (custom roles and permissions) must ship before Phases 2–8, as every new module relies on it.
- Leave (Phase 2) feeds Attendance (Phase 3) and Salary deductions (Phase 7).
- Notifications and Chat share one real-time connection.
- Forgot-password by OTP would need an SMS or email provider (not yet chosen).

---

## 11. Risks and mitigations

| ID | Risk | Impact | Mitigation |
|---|---|---|---|
| R-01 | Users gain or lose access when switching from fixed roles to custom roles | High | Migration recreates the four existing roles with their current permissions and links every user to their role; test before go-live |
| R-02 | One role change silently widens access for every user holding that role | High | Only the Admin manages roles by default; the Roles screen shows how many users a change affects; audit log (Phase 8) |
| R-03 | Admin locked out or Admin account compromised | High | The Admin role is locked and cannot be edited; strong password recommended at first login; secrets kept in environment settings |
| R-04 | Shared default password misused before first login | Medium | Forced change at first login; all other features blocked until changed |
| R-05 | No self-service password reset increases load on HODs and Admin | Medium | Reset by HOD/Admin today; OTP reset considered later |
| R-06 | Unclear class/section structure delays attendance and tasks | Medium | Resolve open question 1 before Phase 3 design |
| R-07 | Salary data exposure | High | No department-level salary access; self-only by default |

---

## 12. Roadmap and release plan

Phase 1.1 is the next release and a prerequisite for every later module.

| Phase | Scope | Status |
|---|---|---|
| 1 | Auth (login, first-login change, change/reset password), user management, departments, fixed roles with a hard-coded permission table, theme | Done |
| 1.1 | Custom roles: Admin creates roles and adds permissions (ALL / DEPARTMENT / SELF levels) to each; migration from fixed roles; Roles screen | Planned (next) |
| 2 | Leave management + notifications | Planned |
| 3 | Attendance + reports/exports | Planned |
| 4 | Task assignment | Planned |
| 5 | Event management | Planned |
| 6 | Real-time chat | Planned |
| 7 | Salary management + payslips | Planned |
| 8 | Audit log | Planned |

Target dates for each phase are not yet set.

---

## 13. Open questions

| # | Question | Needed before |
|---|---|---|
| 1 | Do students need class / semester / section groupings, and teacher-to-subject mapping, for attendance and tasks? | Phase 3 |
| 2 | Should there be a self-service forgot-password flow (OTP via SMS or email)? Which provider? | Later phase |
| 3 | Should leave quotas differ per department, or only per role? | Phase 2 |
| 4 | Salary: is statutory compliance (PF/ESI/TDS) required, or simple configurable components? | Phase 7 |
| 5 | Chat: should students be able to message other students? | Phase 6 |
| 6 | Should one person be allowed to belong to more than one department? | Phase 1.1 |
| 7 | Should HOD-level roles ever be allowed to manage roles below them, or should role management stay Admin-only? | Phase 1.1 |
| 8 | Should removing a higher access level from a role also remove the lower levels it added? | Phase 1.1 |
| 9 | Are the proposed success measures in section 4 agreed? | Sign-off |
| 10 | Should roles be institution-wide only, or can a department have its own roles? | Phase 1.1 |

---

## 14. Glossary and sign-off

**Glossary**

| Term | Meaning |
|---|---|
| Access level (scope) | How far a module permission reaches: ALL (institution), DEPARTMENT (own department), SELF (own records) |
| Action permission | Permission to perform an operation (create, update, approve…) on records within the user's access level |
| Default password | Shared initial password for new and reset accounts; must be changed at first login |
| HOD | Head of Department |
| Rank rule | A user can only manage users and roles ranked below their own role (lower level number = higher rank) |
| Role | A named set of permissions created by the Admin, with a hierarchy level and category; each user has exactly one role |

**Sign-off**

| Name | Role | Decision | Date |
|---|---|---|---|
| | Institution management | | |
| | Product owner | | |
| | Technical lead | | |
