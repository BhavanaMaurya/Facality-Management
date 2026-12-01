package com.checkats.service.impl;

import com.checkats.dto.request.RoleRequest;
import com.checkats.dto.response.PermissionModuleResponse;
import com.checkats.dto.response.RolePermissionsResponse;
import com.checkats.dto.response.RoleResponse;
import com.checkats.dto.response.RoleSummaryResponse;
import com.checkats.entity.PermissionDef;
import com.checkats.entity.Role;
import com.checkats.entity.RolePermission;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.PermissionModule;
import com.checkats.entity.enums.PermissionScope;
import com.checkats.exception.ApiException;
import com.checkats.mapper.RoleMapper;
import com.checkats.repository.RolePermissionRepository;
import com.checkats.repository.RoleRepository;
import com.checkats.repository.UserRepository;
import com.checkats.security.AuthUser;
import com.checkats.service.PermissionService;
import com.checkats.service.RoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class RoleServiceImpl implements RoleService {

    private static final Sort ROLE_ORDER = Sort.by("level", "name");

    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserRepository userRepository;
    private final PermissionService permissionService;

    @Override
    @Transactional(readOnly = true)
    public List<PermissionModuleResponse> catalogue(AuthUser actor) {
        permissionService.requireScope(actor, PermissionModule.ROLE);
        Map<PermissionModule, List<PermissionModuleResponse.Item>> scopes = new EnumMap<>(PermissionModule.class);
        Map<PermissionModule, List<PermissionModuleResponse.Item>> actions = new EnumMap<>(PermissionModule.class);
        for (PermissionDef definition : permissionService.catalogue()) {
            PermissionModuleResponse.Item item = new PermissionModuleResponse.Item(definition.getCode(),
                    definition.getScopeLevel(), definition.getRequiresScope(), definition.getDescription());
            (definition.isScope() ? scopes : actions)
                    .computeIfAbsent(definition.getModule(), k -> new ArrayList<>()).add(item);
        }
        List<PermissionModuleResponse> modules = new ArrayList<>();
        for (PermissionModule module : PermissionModule.values()) {
            if (scopes.containsKey(module)) {
                modules.add(new PermissionModuleResponse(module, module.getLabel(), module.isAvailable(),
                        scopes.get(module), actions.getOrDefault(module, List.of())));
            }
        }
        return modules;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleResponse> list(AuthUser actor, Boolean active) {
        permissionService.requireScope(actor, PermissionModule.ROLE);
        List<Role> roles = active == null ? roleRepository.findAll(ROLE_ORDER) : roleRepository.findByActive(active, ROLE_ORDER);
        Map<Long, Long> userCounts = new HashMap<>();
        for (Object[] row : userRepository.countGroupedByRole()) {
            userCounts.put((Long) row[0], (Long) row[1]);
        }
        return roles.stream()
                .map(role -> RoleMapper.toResponse(role, userCounts.getOrDefault(role.getId(), 0L),
                        permissionService.permissionsOf(role)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleSummaryResponse> assignable(AuthUser actor) {
        if (!actor.has(Permission.USER_CREATE) && !actor.has(Permission.USER_UPDATE)) {
            throw ApiException.forbidden("You do not have permission to perform this action");
        }
        return roleRepository.findByActiveTrueAndSystemFalseAndLevelGreaterThanOrderByLevelAscNameAsc(actor.roleLevel())
                .stream().map(RoleMapper::toSummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RoleResponse get(AuthUser actor, Long id) {
        permissionService.requireScope(actor, PermissionModule.ROLE);
        return toResponse(load(id));
    }

    @Override
    public RoleResponse create(AuthUser actor, RoleRequest request) {
        requireManage(actor);
        checkLevel(actor, request.level());
        String code = normalizeCode(request.code());
        if (roleRepository.existsByCodeIgnoreCase(code)) {
            throw ApiException.conflict("A role with this code already exists");
        }
        if (roleRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw ApiException.conflict("A role with this name already exists");
        }
        Set<Permission> permissions = resolvePermissions(actor, EnumSet.noneOf(Permission.class),
                request.permissions() != null ? request.permissions() : List.of());

        Role role = new Role();
        apply(role, request, code);
        role.setActive(true);
        roleRepository.save(role);
        savePermissions(actor, role, permissions);
        return toResponse(role);
    }

    @Override
    public RoleResponse update(AuthUser actor, Long id, RoleRequest request) {
        Role role = loadManageable(actor, id);
        checkLevel(actor, request.level());
        String code = normalizeCode(request.code());
        if (roleRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw ApiException.conflict("A role with this code already exists");
        }
        if (roleRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw ApiException.conflict("A role with this name already exists");
        }
        if (request.requiresDepartment() && !role.isRequiresDepartment() && userRepository.existsByRoleIdAndDepartmentIsNull(id)) {
            throw ApiException.badRequest("Some users with this role have no department. Assign them one first.");
        }
        if (request.onePerDepartment() && !role.isOnePerDepartment()
                && !userRepository.findDepartmentsWithSeveralActiveHolders(id).isEmpty()) {
            throw ApiException.conflict("Some departments have more than one active user with this role");
        }
        Set<Permission> permissions = null;
        if (request.permissions() != null) {
            permissions = resolvePermissions(actor, permissionService.permissionsOf(role), request.permissions());
        }

        apply(role, request, code);
        if (permissions != null) {
            savePermissions(actor, role, permissions);
        }
        return toResponse(role);
    }

    @Override
    public RolePermissionsResponse setPermissions(AuthUser actor, Long id, List<String> requested) {
        Role role = loadManageable(actor, id);
        Set<Permission> permissions = resolvePermissions(actor, permissionService.permissionsOf(role), requested);
        savePermissions(actor, role, permissions);
        return new RolePermissionsResponse(List.copyOf(permissions), userRepository.countByRoleId(id));
    }

    @Override
    public RoleResponse setStatus(AuthUser actor, Long id, boolean active) {
        Role role = loadManageable(actor, id);
        role.setActive(active);
        return toResponse(role);
    }

    @Override
    public void delete(AuthUser actor, Long id) {
        Role role = loadManageable(actor, id);
        if (userRepository.countByRoleId(id) > 0) {
            throw ApiException.conflict("Users still have this role. Move them to another role first, or deactivate it.");
        }
        roleRepository.delete(role);
    }

    /**
     * Validates a requested permission set against the role's current one and returns the set to store:
     * <ul>
     *   <li>implied lower scopes are added; removing one while its higher scope stays on the role is rejected (400)</li>
     *   <li>every action needs a scope of its module, and some need one specific scope (400)</li>
     *   <li>the editor can only add permissions their own role holds (403)</li>
     * </ul>
     */
    Set<Permission> resolvePermissions(AuthUser actor, Set<Permission> current, Collection<String> codes) {
        Set<Permission> requested = EnumSet.noneOf(Permission.class);
        for (String code : codes) {
            requested.add(parse(code));
        }

        Set<Permission> result = EnumSet.copyOf(requested);
        for (Permission permission : requested) {
            PermissionDef definition = permissionService.definition(permission);
            if (!definition.isScope()) {
                continue;
            }
            for (PermissionDef lower : lowerScopes(definition)) {
                if (requested.contains(lower.getCode())) {
                    continue;
                }
                if (current.contains(permission) && current.contains(lower.getCode())) {
                    throw ApiException.badRequest(lower.getCode() + " cannot be removed while the role has " + permission);
                }
                result.add(lower.getCode());
            }
        }

        for (Permission permission : result) {
            PermissionDef definition = permissionService.definition(permission);
            if (definition.isScope()) {
                continue;
            }
            if (definition.getRequiresScope() != null && !result.contains(definition.getRequiresScope())) {
                throw ApiException.badRequest(permission + " requires " + definition.getRequiresScope());
            }
            if (permissionService.highestScope(result, definition.getModule()) == PermissionScope.NONE) {
                throw ApiException.badRequest(permission + " requires an access level for "
                        + definition.getModule().getLabel());
            }
        }

        for (Permission permission : result) {
            if (!current.contains(permission) && !actor.has(permission)) {
                throw ApiException.forbidden("You cannot add " + permission + " because your own role does not have it");
            }
        }
        return result;
    }

    private List<PermissionDef> lowerScopes(PermissionDef scope) {
        return permissionService.catalogue().stream()
                .filter(other -> other.isScope() && other.getModule() == scope.getModule()
                        && other.getScopeLevel().compareTo(scope.getScopeLevel()) < 0)
                .toList();
    }

    private void savePermissions(AuthUser actor, Role role, Set<Permission> target) {
        Set<Permission> kept = EnumSet.noneOf(Permission.class);
        for (RolePermission existing : rolePermissionRepository.findByRoleId(role.getId())) {
            if (target.contains(existing.getPermission())) {
                kept.add(existing.getPermission());
            } else {
                rolePermissionRepository.delete(existing);
            }
        }
        Instant now = Instant.now();
        for (Permission permission : target) {
            if (!kept.contains(permission)) {
                RolePermission granted = new RolePermission();
                granted.setRoleId(role.getId());
                granted.setPermission(permission);
                granted.setGrantedBy(actor.id());
                granted.setGrantedAt(now);
                rolePermissionRepository.save(granted);
            }
        }
    }

    private void requireManage(AuthUser actor) {
        permissionService.requireScope(actor, PermissionModule.ROLE);
        permissionService.require(actor, Permission.ROLE_MANAGE);
    }

    private Role loadManageable(AuthUser actor, Long id) {
        requireManage(actor);
        Role role = load(id);
        if (role.isSystem()) {
            throw ApiException.forbidden("The " + role.getName() + " role is a locked system role");
        }
        permissionService.checkOutranks(actor, role, "You can only manage roles ranked below your own");
        return role;
    }

    private void checkLevel(AuthUser actor, int level) {
        if (level <= actor.roleLevel()) {
            throw ApiException.forbidden("Level must be greater than your own role's level (" + actor.roleLevel() + ")");
        }
    }

    private Role load(Long id) {
        return roleRepository.findById(id).orElseThrow(() -> ApiException.notFound("Role not found"));
    }

    private RoleResponse toResponse(Role role) {
        return RoleMapper.toResponse(role, userRepository.countByRoleId(role.getId()), permissionService.permissionsOf(role));
    }

    private static Permission parse(String code) {
        try {
            return Permission.valueOf(code.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw ApiException.badRequest("Unknown permission: " + code);
        }
    }

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private static void apply(Role role, RoleRequest request, String code) {
        if (request.onePerDepartment() && !request.requiresDepartment()) {
            throw ApiException.badRequest("A one-per-department role must also require a department");
        }
        role.setName(request.name().trim());
        role.setCode(code);
        role.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);
        role.setLevel(request.level());
        role.setRequiresDepartment(request.requiresDepartment());
        role.setOnePerDepartment(request.onePerDepartment());
        role.setCategory(request.category());
    }
}
