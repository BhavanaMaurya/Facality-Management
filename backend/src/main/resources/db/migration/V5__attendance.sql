-- Phase 3: daily attendance.

CREATE TABLE attendance_records (
    id               BIGSERIAL PRIMARY KEY,
    user_id          BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    date             DATE         NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    -- Staff self check-in / check-out.
    check_in         TIMESTAMPTZ,
    check_out        TIMESTAMPTZ,
    -- Who last marked the record; the user themself for a check-in, NULL when it came from approved leave.
    marked_by        BIGINT REFERENCES users (id) ON DELETE SET NULL,
    -- Set when the record was created from an approved leave request.
    leave_request_id BIGINT REFERENCES leave_requests (id) ON DELETE SET NULL,
    remark           VARCHAR(255),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_attendance_user_date UNIQUE (user_id, date),
    CONSTRAINT chk_attendance_status CHECK (status IN ('PRESENT', 'ABSENT', 'LATE', 'ON_LEAVE')),
    CONSTRAINT chk_attendance_check_out CHECK (check_out IS NULL OR (check_in IS NOT NULL AND check_out >= check_in))
);

CREATE INDEX idx_attendance_date ON attendance_records (date, status);

-- Leave approved before this migration shows as On leave (FR-LV-07).
INSERT INTO attendance_records (user_id, date, status, leave_request_id, remark)
SELECT r.user_id, d::date, 'ON_LEAVE', r.id, CASE WHEN r.half_day THEN 'Half day leave' END
FROM leave_requests r
CROSS JOIN LATERAL generate_series(r.from_date, r.to_date, INTERVAL '1 day') AS d
WHERE r.status = 'APPROVED'
ON CONFLICT (user_id, date) DO NOTHING;
