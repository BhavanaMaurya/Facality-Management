package com.checkats.entity.enums;

public enum LeaveStatus {
    PENDING,
    APPROVED,
    REJECTED,
    /** Withdrawn by the applicant while still pending. */
    CANCELLED
}
