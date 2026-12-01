package com.checkats.service;

import com.checkats.entity.PermissionDef;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.PermissionKind;
import com.checkats.entity.enums.PermissionModule;
import com.checkats.entity.enums.PermissionScope;
import com.checkats.security.AuthUser;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * The Phase 1.1, Phase 2 (leave), Phase 3 (attendance) and Phase 4 (tasks) part of the catalogue seeded by the Flyway migrations.
 */
public final class TestCatalog {

    private TestCatalog() {
    }

    public static List<PermissionDef> definitions() {
        List<PermissionDef> defs = new ArrayList<>();
        defs.add(scope(Permission.USER_ALL, PermissionModule.USER, PermissionScope.ALL));
        defs.add(scope(Permission.USER_DEPARTMENT, PermissionModule.USER, PermissionScope.DEPARTMENT));
        defs.add(scope(Permission.USER_SELF, PermissionModule.USER, PermissionScope.SELF));
        defs.add(action(Permission.USER_CREATE, PermissionModule.USER, null));
        defs.add(action(Permission.USER_UPDATE, PermissionModule.USER, null));
        defs.add(action(Permission.USER_STATUS, PermissionModule.USER, null));
        defs.add(action(Permission.USER_RESET_PASSWORD, PermissionModule.USER, null));
        defs.add(action(Permission.USER_DELETE, PermissionModule.USER, null));
        defs.add(scope(Permission.DEPARTMENT_ALL, PermissionModule.DEPARTMENT, PermissionScope.ALL));
        defs.add(scope(Permission.DEPARTMENT_SELF, PermissionModule.DEPARTMENT, PermissionScope.SELF));
        defs.add(action(Permission.DEPARTMENT_MANAGE, PermissionModule.DEPARTMENT, Permission.DEPARTMENT_ALL));
        defs.add(scope(Permission.ROLE_ALL, PermissionModule.ROLE, PermissionScope.ALL));
        defs.add(action(Permission.ROLE_MANAGE, PermissionModule.ROLE, null));
        defs.add(scope(Permission.LEAVE_ALL, PermissionModule.LEAVE, PermissionScope.ALL));
        defs.add(scope(Permission.LEAVE_DEPARTMENT, PermissionModule.LEAVE, PermissionScope.DEPARTMENT));
        defs.add(scope(Permission.LEAVE_SELF, PermissionModule.LEAVE, PermissionScope.SELF));
        defs.add(action(Permission.LEAVE_APPLY, PermissionModule.LEAVE, null));
        defs.add(action(Permission.LEAVE_APPROVE, PermissionModule.LEAVE, null));
        defs.add(action(Permission.LEAVE_TYPE_MANAGE, PermissionModule.LEAVE, Permission.LEAVE_ALL));
        defs.add(scope(Permission.ATTENDANCE_ALL, PermissionModule.ATTENDANCE, PermissionScope.ALL));
        defs.add(scope(Permission.ATTENDANCE_DEPARTMENT, PermissionModule.ATTENDANCE, PermissionScope.DEPARTMENT));
        defs.add(scope(Permission.ATTENDANCE_SELF, PermissionModule.ATTENDANCE, PermissionScope.SELF));
        defs.add(action(Permission.ATTENDANCE_MARK, PermissionModule.ATTENDANCE, null));
        defs.add(action(Permission.ATTENDANCE_REPORT, PermissionModule.ATTENDANCE, null));
        defs.add(scope(Permission.TASK_ALL, PermissionModule.TASK, PermissionScope.ALL));
        defs.add(scope(Permission.TASK_DEPARTMENT, PermissionModule.TASK, PermissionScope.DEPARTMENT));
        defs.add(scope(Permission.TASK_SELF, PermissionModule.TASK, PermissionScope.SELF));
        defs.add(action(Permission.TASK_ASSIGN, PermissionModule.TASK, null));
        defs.add(action(Permission.TASK_UPDATE_STATUS, PermissionModule.TASK, null));
        for (int i = 0; i < defs.size(); i++) {
            ReflectionTestUtils.setField(defs.get(i), "sortOrder", i);
        }
        return defs;
    }

    public static AuthUser actor(Long id, int roleLevel, Long departmentId, Permission... permissions) {
        EnumSet<Permission> set = EnumSet.noneOf(Permission.class);
        set.addAll(List.of(permissions));
        return new AuthUser(id, "9000000000", "Test", 100L + roleLevel, roleLevel, departmentId, false, set);
    }

    /** Every permission of the test catalogue, like the Admin. */
    public static AuthUser admin() {
        return actor(1L, 1, null, definitions().stream().map(PermissionDef::getCode).toArray(Permission[]::new));
    }

    private static PermissionDef scope(Permission code, PermissionModule module, PermissionScope level) {
        return def(code, module, PermissionKind.SCOPE, level, null);
    }

    private static PermissionDef action(Permission code, PermissionModule module, Permission requiresScope) {
        return def(code, module, PermissionKind.ACTION, null, requiresScope);
    }

    private static PermissionDef def(Permission code, PermissionModule module, PermissionKind kind,
                                     PermissionScope level, Permission requiresScope) {
        PermissionDef def = new PermissionDef();
        ReflectionTestUtils.setField(def, "code", code);
        ReflectionTestUtils.setField(def, "module", module);
        ReflectionTestUtils.setField(def, "kind", kind);
        ReflectionTestUtils.setField(def, "scopeLevel", level);
        ReflectionTestUtils.setField(def, "requiresScope", requiresScope);
        ReflectionTestUtils.setField(def, "description", code.name());
        return def;
    }
}
