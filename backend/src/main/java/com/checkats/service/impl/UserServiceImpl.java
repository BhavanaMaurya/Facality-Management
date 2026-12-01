package com.checkats.service.impl;

import com.checkats.dto.request.CreateUserRequest;
import com.checkats.dto.request.UpdateUserRequest;
import com.checkats.dto.response.MessageResponse;
import com.checkats.dto.response.PageResponse;
import com.checkats.dto.response.UserResponse;
import com.checkats.entity.Department;
import com.checkats.entity.Role;
import com.checkats.entity.User;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.PermissionModule;
import com.checkats.entity.enums.PermissionScope;
import com.checkats.entity.enums.RoleCategory;
import com.checkats.exception.ApiException;
import com.checkats.mapper.UserMapper;
import com.checkats.repository.DepartmentRepository;
import com.checkats.repository.RoleRepository;
import com.checkats.repository.UserRepository;
import com.checkats.security.AuthUser;
import com.checkats.service.PermissionService;
import com.checkats.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Transactional
public class UserServiceImpl implements UserService {

    private static final String RANK_MESSAGE = "You can only manage users with a role ranked below your own";

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final RoleRepository roleRepository;
    private final PermissionService permissionService;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(AuthUser actor, Long roleId, RoleCategory category, Long departmentId,
                                           Boolean active, String search, Pageable pageable) {
        List<Specification<User>> filters = new ArrayList<>();
        switch (permissionService.requireScope(actor, PermissionModule.USER)) {
            case ALL, NONE -> {
            }
            case DEPARTMENT -> filters.add((root, query, cb) -> cb.or(
                    cb.equal(root.get("department").get("id"), actor.departmentId()),
                    cb.equal(root.get("id"), actor.id())));
            case SELF -> filters.add((root, query, cb) -> cb.equal(root.get("id"), actor.id()));
        }
        if (roleId != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("role").get("id"), roleId));
        }
        if (category != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("role").get("category"), category));
        }
        if (departmentId != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("department").get("id"), departmentId));
        }
        if (active != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("active"), active));
        }
        if (StringUtils.hasText(search)) {
            String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
            filters.add((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("fullName")), like),
                    cb.like(root.get("mobile"), like),
                    cb.like(cb.lower(root.get("email")), like)));
        }
        return PageResponse.of(userRepository.findAll(Specification.allOf(filters), pageable).map(UserMapper::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse get(AuthUser actor, Long id) {
        User user = loadUser(id);
        permissionService.checkUserInScope(actor, PermissionModule.USER, user);
        return UserMapper.toResponse(user);
    }

    @Override
    public UserResponse create(AuthUser actor, CreateUserRequest request) {
        permissionService.require(actor, Permission.USER_CREATE);
        PermissionScope scope = permissionService.requireScope(actor, PermissionModule.USER);
        Role role = loadAssignableRole(actor, request.roleId());
        Department department = resolveDepartment(role, request.departmentId(), null);
        checkDepartmentAllowed(actor, scope, department);
        String email = normalizeEmail(request.email());
        if (userRepository.existsByMobile(request.mobile())) {
            throw ApiException.conflict("A user with this mobile number already exists");
        }
        if (email != null && userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("A user with this email already exists");
        }
        ensureSingleHolder(role, department, null);

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setMobile(request.mobile());
        user.setEmail(email);
        user.setRole(role);
        user.setDepartment(department);
        user.setJoiningDate(request.joiningDate() != null ? request.joiningDate() : LocalDate.now());
        user.setActive(true);
        applyTemporaryPassword(user, request.password());
        user.setCreatedBy(actor.id());
        return UserMapper.toResponse(userRepository.save(user));
    }

    @Override
    public UserResponse update(AuthUser actor, Long id, UpdateUserRequest request) {
        User user = loadManageableUser(actor, Permission.USER_UPDATE, id);
        PermissionScope scope = permissionService.effectiveScope(actor, PermissionModule.USER);
        // Keeping the current role is allowed even if it has since been deactivated; holders keep inactive roles.
        Role role = Objects.equals(user.getRole().getId(), request.roleId())
                ? user.getRole()
                : loadAssignableRole(actor, request.roleId());
        Department department = resolveDepartment(role, request.departmentId(), user.getDepartment());
        checkDepartmentAllowed(actor, scope, department);

        String email = normalizeEmail(request.email());
        if (userRepository.existsByMobileAndIdNot(request.mobile(), id)) {
            throw ApiException.conflict("A user with this mobile number already exists");
        }
        if (email != null && userRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw ApiException.conflict("A user with this email already exists");
        }
        if (user.isActive()) {
            ensureSingleHolder(role, department, id);
        }

        user.setFullName(request.fullName().trim());
        user.setMobile(request.mobile());
        user.setEmail(email);
        user.setRole(role);
        user.setDepartment(department);
        if (request.joiningDate() != null) {
            user.setJoiningDate(request.joiningDate());
        }
        return UserMapper.toResponse(user);
    }

    @Override
    public UserResponse setStatus(AuthUser actor, Long id, boolean active) {
        User user = loadManageableUser(actor, Permission.USER_STATUS, id);
        if (active) {
            ensureSingleHolder(user.getRole(), user.getDepartment(), id);
        }
        user.setActive(active);
        return UserMapper.toResponse(user);
    }

    @Override
    public MessageResponse resetPassword(AuthUser actor, Long id, String password) {
        User user = loadManageableUser(actor, Permission.USER_RESET_PASSWORD, id);
        applyTemporaryPassword(user, password);
        return new MessageResponse("Password reset. " + user.getFullName() + " must change it at next login.");
    }

    @Override
    public void delete(AuthUser actor, Long id) {
        userRepository.delete(loadManageableUser(actor, Permission.USER_DELETE, id));
    }

    /** Action permission + target inside the caller's user scope + rank rule (which also excludes self and Admin). */
    private User loadManageableUser(AuthUser actor, Permission permission, Long id) {
        permissionService.require(actor, permission);
        User user = loadUser(id);
        permissionService.checkUserInScope(actor, PermissionModule.USER, user);
        permissionService.checkOutranks(actor, user.getRole(), RANK_MESSAGE);
        return user;
    }

    private Role loadAssignableRole(AuthUser actor, Long roleId) {
        Role role = roleRepository.findById(roleId).orElseThrow(() -> ApiException.notFound("Role not found"));
        if (role.isSystem()) {
            throw ApiException.forbidden("The " + role.getName() + " role cannot be assigned");
        }
        permissionService.checkOutranks(actor, role, "You can only assign roles ranked below your own");
        if (!role.isActive()) {
            throw ApiException.badRequest("Role " + role.getName() + " is inactive");
        }
        return role;
    }

    /** Department is mandatory when the role requires one; a changed or new department must be active. */
    private Department resolveDepartment(Role role, Long departmentId, Department current) {
        if (departmentId == null) {
            if (role.isRequiresDepartment()) {
                throw ApiException.badRequest("Role " + role.getName() + " requires a department");
            }
            return null;
        }
        if (current != null && Objects.equals(current.getId(), departmentId)) {
            return current;
        }
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> ApiException.notFound("Department not found"));
        if (!department.isActive()) {
            throw ApiException.badRequest("Department " + department.getName() + " is inactive");
        }
        return department;
    }

    /** With department scope users can only be placed in the caller's own department. */
    private static void checkDepartmentAllowed(AuthUser actor, PermissionScope scope, Department department) {
        if (scope == PermissionScope.ALL) {
            return;
        }
        if (department == null || !Objects.equals(department.getId(), actor.departmentId())) {
            throw ApiException.forbidden("You can only add users to your own department");
        }
    }

    private void ensureSingleHolder(Role role, Department department, Long excludeUserId) {
        if (!role.isOnePerDepartment() || department == null) {
            return;
        }
        Long exclude = excludeUserId != null ? excludeUserId : -1L;
        if (userRepository.existsByDepartmentIdAndRoleIdAndActiveTrueAndIdNot(department.getId(), role.getId(), exclude)) {
            throw ApiException.conflict("This department already has an active " + role.getName());
        }
    }

    /** Admin-chosen passwords are temporary: the user must replace it, and existing tokens are revoked. */
    private void applyTemporaryPassword(User user, String password) {
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setMustChangePassword(true);
        user.setPasswordChangedAt(Instant.now().truncatedTo(ChronoUnit.MILLIS));
    }

    private User loadUser(Long id) {
        return userRepository.findDetailedById(id)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private static String normalizeEmail(String email) {
        return StringUtils.hasText(email) ? email.trim().toLowerCase(Locale.ROOT) : null;
    }
}
