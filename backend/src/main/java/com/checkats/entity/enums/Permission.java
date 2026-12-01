package com.checkats.entity.enums;

/**
 * Codes of the permission catalogue (the {@code permissions} table). Module, kind and scope level of each code are
 * read from the catalogue; declaration order matches its display order.
 */
public enum Permission {
    USER_ALL,
    USER_DEPARTMENT,
    USER_SELF,
    USER_CREATE,
    USER_UPDATE,
    USER_STATUS,
    USER_RESET_PASSWORD,
    USER_DELETE,

    DEPARTMENT_ALL,
    DEPARTMENT_SELF,
    DEPARTMENT_MANAGE,

    ROLE_ALL,
    ROLE_MANAGE,

    LEAVE_ALL,
    LEAVE_DEPARTMENT,
    LEAVE_SELF,
    LEAVE_APPLY,
    LEAVE_APPROVE,
    LEAVE_TYPE_MANAGE,

    ATTENDANCE_ALL,
    ATTENDANCE_DEPARTMENT,
    ATTENDANCE_SELF,
    ATTENDANCE_MARK,
    ATTENDANCE_REPORT,

    TASK_ALL,
    TASK_DEPARTMENT,
    TASK_SELF,
    TASK_ASSIGN,
    TASK_UPDATE_STATUS,

    SALARY_ALL,
    SALARY_SELF,
    SALARY_MANAGE,

    EVENT_ALL,
    EVENT_DEPARTMENT,
    EVENT_SELF,
    EVENT_MANAGE,

    CHAT_ALL,
    CHAT_DEPARTMENT,
    CHAT_DIRECT,
    CHAT_GROUP_MANAGE,

    AUDIT_ALL
}
