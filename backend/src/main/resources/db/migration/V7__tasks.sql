-- Phase 4: task assignment.
-- A task is created once and assigned to users; a whole department or a role is expanded to its users at creation.
-- Every assignee has their own status, comments and submitted files.

CREATE TABLE tasks (
    id                   BIGSERIAL PRIMARY KEY,
    title                VARCHAR(150)  NOT NULL,
    description          VARCHAR(4000),
    due_date             DATE          NOT NULL,
    priority             VARCHAR(10)   NOT NULL DEFAULT 'MEDIUM',
    created_by           BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- How the assignees were chosen (both null = picked one by one). Display only.
    target_department_id BIGINT REFERENCES departments (id) ON DELETE SET NULL,
    target_role_id       BIGINT REFERENCES roles (id) ON DELETE SET NULL,
    version              BIGINT        NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT chk_tasks_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'URGENT'))
);

CREATE INDEX idx_tasks_created_by ON tasks (created_by, created_at DESC);
CREATE INDEX idx_tasks_due_date ON tasks (due_date);

CREATE TABLE task_assignees (
    id                  BIGSERIAL PRIMARY KEY,
    task_id             BIGINT      NOT NULL REFERENCES tasks (id) ON DELETE CASCADE,
    user_id             BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status              VARCHAR(20) NOT NULL DEFAULT 'TODO',
    status_changed_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    submitted_at        TIMESTAMPTZ,
    completed_at        TIMESTAMPTZ,
    -- Set when the overdue reminder was sent; cleared when the due date moves or the task is reopened.
    overdue_notified_at TIMESTAMPTZ,
    version             BIGINT      NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_task_assignees UNIQUE (task_id, user_id),
    CONSTRAINT chk_task_assignees_status
        CHECK (status IN ('TODO', 'IN_PROGRESS', 'SUBMITTED', 'COMPLETED', 'REOPENED'))
);

CREATE INDEX idx_task_assignees_user ON task_assignees (user_id, status);

-- Activity of one assignment: comments and status changes (a status change may carry a remark in body).
CREATE TABLE task_comments (
    id          BIGSERIAL PRIMARY KEY,
    assignee_id BIGINT        NOT NULL REFERENCES task_assignees (id) ON DELETE CASCADE,
    author_id   BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    body        VARCHAR(2000),
    status      VARCHAR(20),
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT chk_task_comments_content CHECK (body IS NOT NULL OR status IS NOT NULL)
);

CREATE INDEX idx_task_comments_assignee ON task_comments (assignee_id, created_at);

-- Files of the task (assignee_id null, added by the creator) or submitted by one assignee.
CREATE TABLE task_attachments (
    id           BIGSERIAL PRIMARY KEY,
    task_id      BIGINT       NOT NULL REFERENCES tasks (id) ON DELETE CASCADE,
    assignee_id  BIGINT REFERENCES task_assignees (id) ON DELETE CASCADE,
    uploaded_by  BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    stored_name  VARCHAR(255) NOT NULL,
    file_name    VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    size_bytes   BIGINT       NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_task_attachments_task ON task_attachments (task_id);
