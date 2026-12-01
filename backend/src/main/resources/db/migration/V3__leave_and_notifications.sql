-- Phase 2: leave management and in-app notifications.

-- Leave types are managed by roles holding LEAVE_TYPE_MANAGE, which (like DEPARTMENT_MANAGE) needs the ALL scope.
INSERT INTO permissions (code, module, kind, scope_level, requires_scope, description, sort_order) VALUES
    ('LEAVE_TYPE_MANAGE', 'LEAVE', 'ACTION', NULL, 'LEAVE_ALL', 'Manage leave types and their yearly quotas', 412);

INSERT INTO role_permissions (role_id, permission)
SELECT r.id, 'LEAVE_TYPE_MANAGE' FROM roles r WHERE r.system
ON CONFLICT DO NOTHING;

CREATE TABLE leave_types (
    id          BIGSERIAL PRIMARY KEY,
    code        VARCHAR(20)  NOT NULL UNIQUE,
    name        VARCHAR(60)  NOT NULL UNIQUE,
    description VARCHAR(500),
    -- Unpaid leave feeds salary deductions (Phase 7).
    paid        BOOLEAN      NOT NULL DEFAULT TRUE,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Yearly quota of a leave type per role. A role without a row cannot take that type of leave.
CREATE TABLE leave_type_quotas (
    leave_type_id BIGINT       NOT NULL REFERENCES leave_types (id) ON DELETE CASCADE,
    role_id       BIGINT       NOT NULL REFERENCES roles (id) ON DELETE CASCADE,
    days_per_year NUMERIC(5,1) NOT NULL,
    PRIMARY KEY (leave_type_id, role_id),
    CONSTRAINT chk_leave_type_quotas_days CHECK (days_per_year > 0)
);

CREATE TABLE leave_requests (
    id                      BIGSERIAL PRIMARY KEY,
    user_id                 BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    leave_type_id           BIGINT       NOT NULL REFERENCES leave_types (id),
    from_date               DATE         NOT NULL,
    to_date                 DATE         NOT NULL,
    half_day                BOOLEAN      NOT NULL DEFAULT FALSE,
    days                    NUMERIC(5,1) NOT NULL,
    reason                  VARCHAR(1000) NOT NULL,
    attachment_path         VARCHAR(255),
    attachment_name         VARCHAR(255),
    attachment_content_type VARCHAR(100),
    status                  VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    decided_by              BIGINT REFERENCES users (id) ON DELETE SET NULL,
    decided_at              TIMESTAMPTZ,
    decision_remark         VARCHAR(500),
    version                 BIGINT       NOT NULL DEFAULT 0,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_leave_requests_dates CHECK (to_date >= from_date),
    CONSTRAINT chk_leave_requests_half_day CHECK (NOT half_day OR from_date = to_date),
    CONSTRAINT chk_leave_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'))
);

CREATE INDEX idx_leave_requests_user ON leave_requests (user_id, from_date);
CREATE INDEX idx_leave_requests_status ON leave_requests (status);

-- Days of approved leave per user, type and calendar year.
CREATE TABLE leave_balances (
    id            BIGSERIAL PRIMARY KEY,
    user_id       BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    leave_type_id BIGINT       NOT NULL REFERENCES leave_types (id) ON DELETE CASCADE,
    year          INTEGER      NOT NULL,
    used          NUMERIC(5,1) NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_leave_balances UNIQUE (user_id, leave_type_id, year)
);

CREATE TABLE notifications (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       VARCHAR(40)  NOT NULL,
    title      VARCHAR(150) NOT NULL,
    body       VARCHAR(500),
    link       VARCHAR(200),
    read_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_notifications_user ON notifications (user_id, created_at DESC);
CREATE INDEX idx_notifications_unread ON notifications (user_id) WHERE read_at IS NULL;

-- Default leave types and quotas for the seeded roles (quotas are per role, REQUIREMENTS.md §10 Q3).
INSERT INTO leave_types (code, name, description, paid) VALUES
    ('CL',  'Casual leave', 'Short personal leave.',                          TRUE),
    ('SL',  'Sick leave',   'Illness or medical appointments.',               TRUE),
    ('EL',  'Earned leave', 'Planned leave earned through service.',          TRUE),
    ('OD',  'On duty',      'Official work away from the institution.',       TRUE),
    ('LOP', 'Loss of pay',  'Unpaid leave once other balances are used up.',  FALSE);

INSERT INTO leave_type_quotas (leave_type_id, role_id, days_per_year)
SELECT t.id, r.id, seed.days
FROM (VALUES
    ('CL', 'HOD', 12), ('CL', 'TEACHER', 12), ('CL', 'STUDENT', 10),
    ('SL', 'HOD', 10), ('SL', 'TEACHER', 10), ('SL', 'STUDENT', 10),
    ('EL', 'HOD', 15), ('EL', 'TEACHER', 15),
    ('OD', 'HOD', 15), ('OD', 'TEACHER', 15), ('OD', 'STUDENT', 5),
    ('LOP', 'HOD', 30), ('LOP', 'TEACHER', 30), ('LOP', 'STUDENT', 30)
) AS seed (type_code, role_code, days)
JOIN leave_types t ON t.code = seed.type_code
JOIN roles r ON r.code = seed.role_code;
