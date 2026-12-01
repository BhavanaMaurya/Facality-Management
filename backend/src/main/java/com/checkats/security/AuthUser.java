package com.checkats.security;

import com.checkats.entity.enums.Permission;

import java.security.Principal;
import java.util.Set;

/**
 * The authenticated user, rebuilt from the database on every request, so role and permission changes apply at once.
 *
 * @param roleLevel   level of the user's role, used by the rank rule (smaller outranks larger)
 * @param permissions the role's permissions, including implied lower scopes
 */
public record AuthUser(
        Long id,
        String mobile,
        String fullName,
        Long roleId,
        int roleLevel,
        Long departmentId,
        boolean mustChangePassword,
        Set<Permission> permissions
) implements Principal {

    @Override
    public String getName() {
        return mobile;
    }

    public boolean has(Permission permission) {
        return permissions.contains(permission);
    }
}
