package com.checkats.entity.enums;

public enum NotificationType {
    LEAVE_SUBMITTED,
    LEAVE_APPROVED,
    LEAVE_REJECTED,
    LEAVE_CANCELLED,
    /** Marked absent on the attendance sheet. */
    ATTENDANCE_ABSENT,
    /** A task was assigned to you. */
    TASK_ASSIGNED,
    /** A task assigned to you was changed or removed. */
    TASK_UPDATED,
    /** Someone submitted, completed or reopened a task. */
    TASK_STATUS_CHANGED,
    TASK_COMMENTED,
    /** A task assigned to you passed its due date. */
    TASK_OVERDUE
}
