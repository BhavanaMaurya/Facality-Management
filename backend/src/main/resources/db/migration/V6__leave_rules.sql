-- Phase 2 change: leave rules kept on the leave type (master data).

-- Unused paid days that move into the next year, at most this many (0 = credits reset every January).
ALTER TABLE leave_types ADD COLUMN carry_forward_max NUMERIC(5,1) NOT NULL DEFAULT 0;
ALTER TABLE leave_types ADD CONSTRAINT chk_leave_types_carry_forward CHECK (carry_forward_max >= 0 AND carry_forward_max <= 366);

-- Paid types that must be used up before unpaid leave (Loss of pay) can be taken.
ALTER TABLE leave_types ADD COLUMN use_before_unpaid BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE leave_types SET use_before_unpaid = TRUE WHERE code IN ('CL', 'EL') AND paid;
