CREATE TABLE departments (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    code        VARCHAR(20)  NOT NULL UNIQUE,
    description VARCHAR(500),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE users (
    id                   BIGSERIAL PRIMARY KEY,
    full_name            VARCHAR(100) NOT NULL,
    mobile               VARCHAR(10)  NOT NULL UNIQUE,
    email                VARCHAR(150) UNIQUE,
    password_hash        VARCHAR(100) NOT NULL,
    role                 VARCHAR(20)  NOT NULL,
    department_id        BIGINT REFERENCES departments (id),
    active               BOOLEAN      NOT NULL DEFAULT TRUE,
    must_change_password BOOLEAN      NOT NULL DEFAULT TRUE,
    password_changed_at  TIMESTAMPTZ,
    last_login_at        TIMESTAMPTZ,
    created_by           BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_users_role CHECK (role IN ('ADMIN', 'HOD', 'TEACHER', 'STUDENT')),
    CONSTRAINT chk_users_department CHECK (role = 'ADMIN' OR department_id IS NOT NULL)
);

CREATE INDEX idx_users_department ON users (department_id);
CREATE INDEX idx_users_role ON users (role);

-- Which permission each role has and how far it reaches:
-- OVERALL = every department, DEPARTMENT = own department only, SELF = own record only.
CREATE TABLE role_permissions (
    id         BIGSERIAL PRIMARY KEY,
    role       VARCHAR(20) NOT NULL,
    permission VARCHAR(50) NOT NULL,
    scope      VARCHAR(20) NOT NULL,
    CONSTRAINT uq_role_permission UNIQUE (role, permission),
    CONSTRAINT chk_rp_scope CHECK (scope IN ('OVERALL', 'DEPARTMENT', 'SELF'))
);

INSERT INTO role_permissions (role, permission, scope) VALUES
    ('ADMIN', 'DEPARTMENT_VIEW',     'OVERALL'),
    ('ADMIN', 'DEPARTMENT_MANAGE',   'OVERALL'),
    ('ADMIN', 'USER_VIEW',           'OVERALL'),
    ('ADMIN', 'USER_CREATE',         'OVERALL'),
    ('ADMIN', 'USER_UPDATE',         'OVERALL'),
    ('ADMIN', 'USER_DELETE',         'OVERALL'),
    ('ADMIN', 'USER_STATUS',         'OVERALL'),
    ('ADMIN', 'USER_RESET_PASSWORD', 'OVERALL'),

    ('HOD', 'DEPARTMENT_VIEW',     'DEPARTMENT'),
    ('HOD', 'USER_VIEW',           'DEPARTMENT'),
    ('HOD', 'USER_CREATE',         'DEPARTMENT'),
    ('HOD', 'USER_UPDATE',         'DEPARTMENT'),
    ('HOD', 'USER_STATUS',         'DEPARTMENT'),
    ('HOD', 'USER_RESET_PASSWORD', 'DEPARTMENT'),

    ('TEACHER', 'DEPARTMENT_VIEW', 'DEPARTMENT'),
    ('TEACHER', 'USER_VIEW',       'DEPARTMENT'),

    ('STUDENT', 'DEPARTMENT_VIEW', 'DEPARTMENT'),
    ('STUDENT', 'USER_VIEW',       'SELF');
