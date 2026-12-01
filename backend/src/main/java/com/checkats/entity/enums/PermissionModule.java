package com.checkats.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PermissionModule {
    USER("Users", true),
    DEPARTMENT("Departments", true),
    ROLE("Roles", true),
    LEAVE("Leave", true),
    ATTENDANCE("Attendance", true),
    TASK("Tasks", true),
    SALARY("Salary", false),
    EVENT("Events", false),
    CHAT("Chat", false),
    AUDIT("Audit log", false);

    private final String label;
    /** False for modules of later phases; their permissions can already be set on roles. */
    private final boolean available;
}
