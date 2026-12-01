package com.checkats.service;

import com.checkats.entity.PermissionDef;
import com.checkats.entity.Role;
import com.checkats.entity.User;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.PermissionModule;
import com.checkats.entity.enums.PermissionScope;
import com.checkats.security.AuthUser;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Every access check goes through here. Checks read only the caller's permissions and role level, never role names.
 */
public interface PermissionService {

    /** The whole catalogue in display order. */
    List<PermissionDef> catalogue();

    PermissionDef definition(Permission permission);

    /** The role's permissions; a system role always holds the whole catalogue. */
    Set<Permission> permissionsOf(Role role);

    /** Highest scope among the permissions for the module, or NONE. */
    PermissionScope highestScope(Collection<Permission> permissions, PermissionModule module);

    /** The caller's effective scope for the module, or NONE. */
    PermissionScope effectiveScope(AuthUser actor, PermissionModule module);

    /** The caller's effective scope for the module; throws 403 if the role has none. */
    PermissionScope requireScope(AuthUser actor, PermissionModule module);

    /** Throws 403 unless the caller's role holds the permission. */
    void require(AuthUser actor, Permission permission);

    /** Throws 403 unless the target user falls inside the caller's scope for the module. */
    void checkUserInScope(AuthUser actor, PermissionModule module, User target);

    /** Throws 403 unless the department falls inside the caller's scope for the module. */
    void checkDepartmentInScope(AuthUser actor, PermissionModule module, Long departmentId);

    /** Rank rule: throws 403 unless the caller's role ranks above the given role. */
    void checkOutranks(AuthUser actor, Role role, String message);
}
