package com.checkats.service.impl;

import com.checkats.entity.PermissionDef;
import com.checkats.entity.Role;
import com.checkats.entity.RolePermission;
import com.checkats.entity.User;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.PermissionModule;
import com.checkats.entity.enums.PermissionScope;
import com.checkats.exception.ApiException;
import com.checkats.repository.PermissionDefRepository;
import com.checkats.repository.RolePermissionRepository;
import com.checkats.security.AuthUser;
import com.checkats.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The catalogue is cached (it only changes with a migration). Role permissions are read from the database on every
 * request, so a role change applies to all its users on their next request.
 */
@Service
@RequiredArgsConstructor
public class PermissionServiceImpl implements PermissionService {

    private static final String NO_PERMISSION = "You do not have permission to perform this action";

    private final PermissionDefRepository permissionDefRepository;
    private final RolePermissionRepository rolePermissionRepository;

    private volatile Map<Permission, PermissionDef> definitions;

    @Override
    public List<PermissionDef> catalogue() {
        return definitions().values().stream()
                .sorted((a, b) -> Integer.compare(a.getSortOrder(), b.getSortOrder()))
                .toList();
    }

    @Override
    public PermissionDef definition(Permission permission) {
        PermissionDef definition = definitions().get(permission);
        if (definition == null) {
            throw new IllegalStateException("Permission " + permission + " is missing from the permissions table");
        }
        return definition;
    }

    @Override
    public Set<Permission> permissionsOf(Role role) {
        if (role.isSystem()) {
            return Collections.unmodifiableSet(EnumSet.copyOf(definitions().keySet()));
        }
        Set<Permission> permissions = EnumSet.noneOf(Permission.class);
        for (RolePermission rp : rolePermissionRepository.findByRoleId(role.getId())) {
            permissions.add(rp.getPermission());
        }
        return Collections.unmodifiableSet(permissions);
    }

    @Override
    public PermissionScope highestScope(Collection<Permission> permissions, PermissionModule module) {
        PermissionScope highest = PermissionScope.NONE;
        for (Permission permission : permissions) {
            PermissionDef definition = definition(permission);
            if (definition.isScope() && definition.getModule() == module
                    && definition.getScopeLevel().compareTo(highest) > 0) {
                highest = definition.getScopeLevel();
            }
        }
        return highest;
    }

    @Override
    public PermissionScope effectiveScope(AuthUser actor, PermissionModule module) {
        return highestScope(actor.permissions(), module);
    }

    @Override
    public PermissionScope requireScope(AuthUser actor, PermissionModule module) {
        PermissionScope scope = effectiveScope(actor, module);
        if (scope == PermissionScope.NONE) {
            throw ApiException.forbidden(NO_PERMISSION);
        }
        return scope;
    }

    @Override
    public void require(AuthUser actor, Permission permission) {
        if (!actor.has(permission)) {
            throw ApiException.forbidden(NO_PERMISSION);
        }
    }

    @Override
    public void checkUserInScope(AuthUser actor, PermissionModule module, User target) {
        boolean self = Objects.equals(target.getId(), actor.id());
        boolean allowed = switch (requireScope(actor, module)) {
            case ALL -> true;
            case DEPARTMENT -> self || (target.getDepartment() != null
                    && Objects.equals(target.getDepartment().getId(), actor.departmentId()));
            case SELF -> self;
            case NONE -> false;
        };
        if (!allowed) {
            throw ApiException.forbidden(NO_PERMISSION);
        }
    }

    @Override
    public void checkDepartmentInScope(AuthUser actor, PermissionModule module, Long departmentId) {
        boolean allowed = switch (requireScope(actor, module)) {
            case ALL -> true;
            case DEPARTMENT, SELF -> departmentId != null && Objects.equals(departmentId, actor.departmentId());
            case NONE -> false;
        };
        if (!allowed) {
            throw ApiException.forbidden(NO_PERMISSION);
        }
    }

    @Override
    public void checkOutranks(AuthUser actor, Role role, String message) {
        if (actor.roleLevel() >= role.getLevel()) {
            throw ApiException.forbidden(message);
        }
    }

    private Map<Permission, PermissionDef> definitions() {
        Map<Permission, PermissionDef> loaded = definitions;
        if (loaded == null) {
            loaded = new EnumMap<>(Permission.class);
            for (PermissionDef definition : permissionDefRepository.findAll(Sort.by("sortOrder"))) {
                loaded.put(definition.getCode(), definition);
            }
            loaded = Collections.unmodifiableMap(loaded);
            definitions = loaded;
        }
        return loaded;
    }
}
