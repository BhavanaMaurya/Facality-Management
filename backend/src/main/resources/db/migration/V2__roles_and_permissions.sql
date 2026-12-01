-- Phase 1.1: roles become data and permissions come only from the user's role.
-- Replaces the users.role enum column and the old role_permissions (role, permission, scope) table.

CREATE TABLE roles (
    id                  BIGSERIAL PRIMARY KEY,
    code                VARCHAR(30)  NOT NULL UNIQUE,
    name                VARCHAR(60)  NOT NULL UNIQUE,
    description         VARCHAR(500),
    level               INTEGER      NOT NULL,
    requires_department BOOLEAN      NOT NULL DEFAULT TRUE,
    one_per_department  BOOLEAN      NOT NULL DEFAULT FALSE,
    category            VARCHAR(20)  NOT NULL,
    active              BOOLEAN      NOT NULL DEFAULT TRUE,
    system              BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_roles_level CHECK (level >= 1),
    CONSTRAINT chk_roles_category CHECK (category IN ('STAFF', 'STUDENT')),
    CONSTRAINT chk_roles_one_per_department CHECK (NOT one_per_department OR requires_department)
);

INSERT INTO roles (code, name, description, level, requires_department, one_per_department, category, system) VALUES
    ('ADMIN',   'Admin',   'Super Admin. Locked system role that holds every permission.', 1, FALSE, FALSE, 'STAFF',   TRUE),
    ('HOD',     'HOD',     'Head of Department.',                                          2, TRUE,  TRUE,  'STAFF',   FALSE),
    ('TEACHER', 'Teacher', 'Teaching staff.',                                              3, TRUE,  FALSE, 'STAFF',   FALSE),
    ('STUDENT', 'Student', 'Enrolled students.',                                           4, TRUE,  FALSE, 'STUDENT', FALSE);

-- Permission catalogue. Scope permissions open a module and limit its records; action permissions allow operations
-- on records inside the scope. requires_scope names the one scope an action needs (otherwise any scope of the module).
CREATE TABLE permissions (
    code           VARCHAR(50)  PRIMARY KEY,
    module         VARCHAR(30)  NOT NULL,
    kind           VARCHAR(10)  NOT NULL,
    scope_level    VARCHAR(20),
    requires_scope VARCHAR(50) REFERENCES permissions (code),
    description    VARCHAR(200) NOT NULL,
    sort_order     INTEGER      NOT NULL,
    CONSTRAINT chk_permissions_kind CHECK (kind IN ('SCOPE', 'ACTION')),
    CONSTRAINT chk_permissions_scope_level CHECK (scope_level IN ('ALL', 'DEPARTMENT', 'SELF')),
    CONSTRAINT chk_permissions_scope_kind CHECK ((kind = 'SCOPE') = (scope_level IS NOT NULL))
);

INSERT INTO permissions (code, module, kind, scope_level, requires_scope, description, sort_order) VALUES
    ('USER_ALL',            'USER', 'SCOPE',  'ALL',        NULL, 'See users in every department',           100),
    ('USER_DEPARTMENT',     'USER', 'SCOPE',  'DEPARTMENT', NULL, 'See users in own department',             101),
    ('USER_SELF',           'USER', 'SCOPE',  'SELF',       NULL, 'See own profile only',                    102),
    ('USER_CREATE',         'USER', 'ACTION', NULL,         NULL, 'Create users',                            110),
    ('USER_UPDATE',         'USER', 'ACTION', NULL,         NULL, 'Edit users and change their role',        111),
    ('USER_STATUS',         'USER', 'ACTION', NULL,         NULL, 'Activate or deactivate users',            112),
    ('USER_RESET_PASSWORD', 'USER', 'ACTION', NULL,         NULL, 'Reset users to the default password',     113),
    ('USER_DELETE',         'USER', 'ACTION', NULL,         NULL, 'Permanently delete users',                114),

    ('DEPARTMENT_ALL',      'DEPARTMENT', 'SCOPE',  'ALL',  NULL, 'See every department',                    200),
    ('DEPARTMENT_SELF',     'DEPARTMENT', 'SCOPE',  'SELF', NULL, 'See own department only',                 201),
    ('DEPARTMENT_MANAGE',   'DEPARTMENT', 'ACTION', NULL,   'DEPARTMENT_ALL', 'Create, edit, activate and delete departments', 210),

    ('ROLE_ALL',            'ROLE', 'SCOPE',  'ALL', NULL, 'See roles and their permissions',                 300),
    ('ROLE_MANAGE',         'ROLE', 'ACTION', NULL,  NULL, 'Create, edit, activate and delete roles and set their permissions', 310),

    ('LEAVE_ALL',           'LEAVE', 'SCOPE',  'ALL',        NULL, 'See leave of everyone',                    400),
    ('LEAVE_DEPARTMENT',    'LEAVE', 'SCOPE',  'DEPARTMENT', NULL, 'See leave in own department',              401),
    ('LEAVE_SELF',          'LEAVE', 'SCOPE',  'SELF',       NULL, 'See own leave only',                       402),
    ('LEAVE_APPLY',         'LEAVE', 'ACTION', NULL,         NULL, 'Apply for leave',                          410),
    ('LEAVE_APPROVE',       'LEAVE', 'ACTION', NULL,         NULL, 'Approve or reject leave',                  411),

    ('ATTENDANCE_ALL',        'ATTENDANCE', 'SCOPE',  'ALL',        NULL, 'See attendance of everyone',        500),
    ('ATTENDANCE_DEPARTMENT', 'ATTENDANCE', 'SCOPE',  'DEPARTMENT', NULL, 'See attendance in own department',  501),
    ('ATTENDANCE_SELF',       'ATTENDANCE', 'SCOPE',  'SELF',       NULL, 'See own attendance only',           502),
    ('ATTENDANCE_MARK',       'ATTENDANCE', 'ACTION', NULL,         NULL, 'Mark attendance',                   510),
    ('ATTENDANCE_REPORT',     'ATTENDANCE', 'ACTION', NULL,         NULL, 'View and export attendance reports',511),

    ('TASK_ALL',            'TASK', 'SCOPE',  'ALL',        NULL, 'See tasks of everyone',                     600),
    ('TASK_DEPARTMENT',     'TASK', 'SCOPE',  'DEPARTMENT', NULL, 'See tasks in own department',               601),
    ('TASK_SELF',           'TASK', 'SCOPE',  'SELF',       NULL, 'See own tasks only',                        602),
    ('TASK_ASSIGN',         'TASK', 'ACTION', NULL,         NULL, 'Assign tasks',                              610),
    ('TASK_UPDATE_STATUS',  'TASK', 'ACTION', NULL,         NULL, 'Update task status',                        611),

    ('SALARY_ALL',          'SALARY', 'SCOPE',  'ALL',  NULL, 'See salaries of all staff',                     700),
    ('SALARY_SELF',         'SALARY', 'SCOPE',  'SELF', NULL, 'See own salary and payslips only',              701),
    ('SALARY_MANAGE',       'SALARY', 'ACTION', NULL,   'SALARY_ALL', 'Manage salary structures and payroll',  710),

    ('EVENT_ALL',           'EVENT', 'SCOPE',  'ALL',        NULL, 'See and target institution-wide events',  800),
    ('EVENT_DEPARTMENT',    'EVENT', 'SCOPE',  'DEPARTMENT', NULL, 'See events of own department',            801),
    ('EVENT_SELF',          'EVENT', 'SCOPE',  'SELF',       NULL, 'See events addressed to self',            802),
    ('EVENT_MANAGE',        'EVENT', 'ACTION', NULL,         NULL, 'Create and manage events',                810),

    ('CHAT_ALL',            'CHAT', 'SCOPE',  'ALL',        NULL, 'Chat with anyone',                          900),
    ('CHAT_DEPARTMENT',     'CHAT', 'SCOPE',  'DEPARTMENT', NULL, 'Chat within own department',                901),
    ('CHAT_DIRECT',         'CHAT', 'ACTION', NULL,         NULL, 'Send one-to-one messages',                  910),
    ('CHAT_GROUP_MANAGE',   'CHAT', 'ACTION', NULL,         NULL, 'Create and manage group chats',             911),

    ('AUDIT_ALL',           'AUDIT', 'SCOPE', 'ALL', NULL, 'See the audit log',                                1000);

-- Rebuild role_permissions keyed by role id. The old table is kept until its rows are copied.
ALTER TABLE role_permissions RENAME TO role_permissions_v1;
ALTER INDEX role_permissions_pkey RENAME TO role_permissions_v1_pkey;

CREATE TABLE role_permissions (
    role_id    BIGINT      NOT NULL REFERENCES roles (id) ON DELETE CASCADE,
    permission VARCHAR(50) NOT NULL REFERENCES permissions (code),
    granted_by BIGINT REFERENCES users (id) ON DELETE SET NULL,
    granted_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (role_id, permission)
);

-- Old rows: *_VIEW becomes the module's scope permission; every old action also keeps its module scope so nobody loses access.
INSERT INTO role_permissions (role_id, permission)
SELECT DISTINCT r.id, mapped.code
FROM role_permissions_v1 old
JOIN roles r ON r.code = old.role
CROSS JOIN LATERAL (
    SELECT CASE
               WHEN old.permission LIKE 'USER\_%' THEN 'USER_' || CASE old.scope WHEN 'OVERALL' THEN 'ALL' ELSE old.scope END
               ELSE CASE old.scope WHEN 'OVERALL' THEN 'DEPARTMENT_ALL' ELSE 'DEPARTMENT_SELF' END
           END AS code
    UNION
    SELECT old.permission WHERE old.permission NOT IN ('USER_VIEW', 'DEPARTMENT_VIEW')
) mapped
ON CONFLICT DO NOTHING;

-- Role management and the planned modules for the seeded roles (REQUIREMENTS.md §3.5).
INSERT INTO role_permissions (role_id, permission)
SELECT r.id, seed.permission
FROM (VALUES
    ('HOD', 'LEAVE_DEPARTMENT'), ('HOD', 'LEAVE_APPLY'), ('HOD', 'LEAVE_APPROVE'),
    ('HOD', 'ATTENDANCE_DEPARTMENT'), ('HOD', 'ATTENDANCE_MARK'), ('HOD', 'ATTENDANCE_REPORT'),
    ('HOD', 'TASK_DEPARTMENT'), ('HOD', 'TASK_ASSIGN'), ('HOD', 'TASK_UPDATE_STATUS'),
    ('HOD', 'SALARY_SELF'),
    ('HOD', 'EVENT_DEPARTMENT'), ('HOD', 'EVENT_MANAGE'),
    ('HOD', 'CHAT_DEPARTMENT'), ('HOD', 'CHAT_DIRECT'), ('HOD', 'CHAT_GROUP_MANAGE'),

    ('TEACHER', 'LEAVE_DEPARTMENT'), ('TEACHER', 'LEAVE_APPLY'), ('TEACHER', 'LEAVE_APPROVE'),
    ('TEACHER', 'ATTENDANCE_DEPARTMENT'), ('TEACHER', 'ATTENDANCE_MARK'), ('TEACHER', 'ATTENDANCE_REPORT'),
    ('TEACHER', 'TASK_DEPARTMENT'), ('TEACHER', 'TASK_ASSIGN'), ('TEACHER', 'TASK_UPDATE_STATUS'),
    ('TEACHER', 'SALARY_SELF'),
    ('TEACHER', 'EVENT_DEPARTMENT'),
    ('TEACHER', 'CHAT_DEPARTMENT'), ('TEACHER', 'CHAT_DIRECT'),

    ('STUDENT', 'LEAVE_SELF'), ('STUDENT', 'LEAVE_APPLY'),
    ('STUDENT', 'ATTENDANCE_SELF'),
    ('STUDENT', 'TASK_SELF'), ('STUDENT', 'TASK_UPDATE_STATUS'),
    ('STUDENT', 'EVENT_DEPARTMENT'),
    ('STUDENT', 'CHAT_DEPARTMENT'), ('STUDENT', 'CHAT_DIRECT')
) AS seed (role, permission)
JOIN roles r ON r.code = seed.role
ON CONFLICT DO NOTHING;

-- ADMIN is a system role: the backend always grants it the whole catalogue; the rows are stored for completeness.
INSERT INTO role_permissions (role_id, permission)
SELECT r.id, p.code FROM roles r CROSS JOIN permissions p WHERE r.system
ON CONFLICT DO NOTHING;

-- Implied scopes: ALL adds DEPARTMENT and SELF, DEPARTMENT adds SELF (where the module defines them).
INSERT INTO role_permissions (role_id, permission)
SELECT DISTINCT rp.role_id, lower_scope.code
FROM role_permissions rp
JOIN permissions held ON held.code = rp.permission AND held.kind = 'SCOPE'
JOIN permissions lower_scope ON lower_scope.module = held.module AND lower_scope.kind = 'SCOPE'
WHERE (CASE lower_scope.scope_level WHEN 'ALL' THEN 3 WHEN 'DEPARTMENT' THEN 2 ELSE 1 END)
    < (CASE held.scope_level WHEN 'ALL' THEN 3 WHEN 'DEPARTMENT' THEN 2 ELSE 1 END)
ON CONFLICT DO NOTHING;

-- Drop actions the new rules don't allow: an action needs a scope of its module, and some need one specific scope.
DELETE FROM role_permissions rp
USING permissions action
WHERE action.code = rp.permission
  AND action.kind = 'ACTION'
  AND (
      (action.requires_scope IS NOT NULL AND NOT EXISTS (
          SELECT 1 FROM role_permissions x WHERE x.role_id = rp.role_id AND x.permission = action.requires_scope))
      OR NOT EXISTS (
          SELECT 1 FROM role_permissions x
          JOIN permissions s ON s.code = x.permission
          WHERE x.role_id = rp.role_id AND s.module = action.module AND s.kind = 'SCOPE'));

DROP TABLE role_permissions_v1;

-- Every user gets exactly one role, matching their old enum value.
ALTER TABLE users ADD COLUMN role_id BIGINT REFERENCES roles (id);
UPDATE users u SET role_id = r.id FROM roles r WHERE r.code = u.role;
ALTER TABLE users ALTER COLUMN role_id SET NOT NULL;

-- "Department required" now depends on the role's requires_department flag and is checked by the service layer.
ALTER TABLE users DROP CONSTRAINT chk_users_department;
ALTER TABLE users DROP CONSTRAINT chk_users_role;
DROP INDEX idx_users_role;
ALTER TABLE users DROP COLUMN role;
CREATE INDEX idx_users_role ON users (role_id);
