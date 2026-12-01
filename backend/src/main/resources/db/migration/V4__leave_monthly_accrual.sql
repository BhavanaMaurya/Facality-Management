-- Phase 2 change: leave is credited month by month instead of as a yearly quota, and unpaid leave (Loss of pay)
-- needs no balance.

-- Accrual starts in the month a user joins. Existing users joined when their account was created.
ALTER TABLE users ADD COLUMN joining_date DATE;
UPDATE users SET joining_date = (created_at AT TIME ZONE 'UTC')::date;
ALTER TABLE users ALTER COLUMN joining_date SET NOT NULL;

-- Quotas become a monthly credit per role, in whole or half days (yearly quota / 12, rounded to the nearest half day).
ALTER TABLE leave_type_quotas RENAME COLUMN days_per_year TO days_per_month;
UPDATE leave_type_quotas SET days_per_month = GREATEST(0.5, ROUND(days_per_month / 12 * 2) / 2);
ALTER TABLE leave_type_quotas DROP CONSTRAINT chk_leave_type_quotas_days;
ALTER TABLE leave_type_quotas ADD CONSTRAINT chk_leave_type_quotas_days CHECK (days_per_month > 0 AND days_per_month <= 31);

-- Unpaid types are open to every role without a balance, so they carry no credit.
DELETE FROM leave_type_quotas q USING leave_types t WHERE t.id = q.leave_type_id AND NOT t.paid;

UPDATE leave_types SET description = 'Unpaid leave, for when the other balances are used up.' WHERE code = 'LOP';
