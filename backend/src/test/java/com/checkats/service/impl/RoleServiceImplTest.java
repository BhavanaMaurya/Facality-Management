package com.checkats.service.impl;

import com.checkats.dto.request.RoleRequest;
import com.checkats.entity.Role;
import com.checkats.entity.RolePermission;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.RoleCategory;
import com.checkats.exception.ApiException;
import com.checkats.repository.PermissionDefRepository;
import com.checkats.repository.RolePermissionRepository;
import com.checkats.repository.RoleRepository;
import com.checkats.repository.UserRepository;
import com.checkats.security.AuthUser;
import com.checkats.service.PermissionService;
import com.checkats.service.TestCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.checkats.service.TestCatalog.actor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RoleServiceImplTest {

    private RoleRepository roleRepository;
    private RolePermissionRepository rolePermissionRepository;
    private UserRepository userRepository;
    private RoleServiceImpl roleService;
    /** Rows of role 3 (Teacher), kept in memory. */
    private final List<RolePermission> teacherRows = new ArrayList<>();

    @BeforeEach
    void setUp() {
        PermissionDefRepository defRepository = mock(PermissionDefRepository.class);
        when(defRepository.findAll(any(Sort.class))).thenReturn(TestCatalog.definitions());
        roleRepository = mock(RoleRepository.class);
        rolePermissionRepository = mock(RolePermissionRepository.class);
        userRepository = mock(UserRepository.class);
        when(rolePermissionRepository.findByRoleId(3L)).thenAnswer(inv -> List.copyOf(teacherRows));
        when(rolePermissionRepository.save(any())).thenAnswer(inv -> {
            teacherRows.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        PermissionService permissionService = new PermissionServiceImpl(defRepository, rolePermissionRepository);
        roleService = new RoleServiceImpl(roleRepository, rolePermissionRepository, userRepository, permissionService);
    }

    @Test
    void addingAllScopeAddsTheImpliedLowerScopes() {
        Set<Permission> result = roleService.resolvePermissions(TestCatalog.admin(), EnumSet.noneOf(Permission.class),
                List.of("USER_ALL"));
        assertThat(result).containsExactlyInAnyOrder(Permission.USER_ALL, Permission.USER_DEPARTMENT, Permission.USER_SELF);
    }

    @Test
    void lowerScopeCannotBeRemovedWhileHigherScopeIsHeld() {
        Set<Permission> current = EnumSet.of(Permission.USER_DEPARTMENT, Permission.USER_SELF);
        assertThatThrownBy(() -> roleService.resolvePermissions(TestCatalog.admin(), current, List.of("USER_DEPARTMENT")))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void removingHigherScopeKeepsTheLowerOnes() {
        Set<Permission> current = EnumSet.of(Permission.USER_ALL, Permission.USER_DEPARTMENT, Permission.USER_SELF);
        Set<Permission> result = roleService.resolvePermissions(TestCatalog.admin(), current,
                List.of("USER_DEPARTMENT", "USER_SELF"));
        assertThat(result).containsExactlyInAnyOrder(Permission.USER_DEPARTMENT, Permission.USER_SELF);
    }

    @Test
    void actionNeedsAScopeOfItsModule() {
        assertThatThrownBy(() -> roleService.resolvePermissions(TestCatalog.admin(), EnumSet.noneOf(Permission.class),
                List.of("USER_CREATE")))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void departmentManageNeedsDepartmentAll() {
        assertThatThrownBy(() -> roleService.resolvePermissions(TestCatalog.admin(), EnumSet.noneOf(Permission.class),
                List.of("DEPARTMENT_SELF", "DEPARTMENT_MANAGE")))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void unknownCodeIsRejected() {
        assertThatThrownBy(() -> roleService.resolvePermissions(TestCatalog.admin(), EnumSet.noneOf(Permission.class),
                List.of("USER_EVERYTHING")))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void editorCannotAddAWiderScopeThanTheirOwn() {
        AuthUser hodWithRoleManage = actor(2L, 2, 10L, Permission.ROLE_ALL, Permission.ROLE_MANAGE,
                Permission.USER_DEPARTMENT, Permission.USER_SELF);
        assertThatThrownBy(() -> roleService.resolvePermissions(hodWithRoleManage, EnumSet.noneOf(Permission.class),
                List.of("USER_ALL")))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void editorMayKeepPermissionsTheyDoNotHold() {
        AuthUser hodWithRoleManage = actor(2L, 2, 10L, Permission.ROLE_ALL, Permission.ROLE_MANAGE, Permission.USER_SELF);
        Set<Permission> current = EnumSet.of(Permission.USER_DEPARTMENT, Permission.USER_SELF);
        assertThat(roleService.resolvePermissions(hodWithRoleManage, current, List.of("USER_DEPARTMENT", "USER_SELF")))
                .isEqualTo(current);
    }

    @Test
    void setPermissionsStoresImpliedScopesAndReportsAffectedUsers() {
        Role teacher = role(3L, 3, false);
        when(roleRepository.findById(3L)).thenReturn(Optional.of(teacher));
        when(userRepository.countByRoleId(3L)).thenReturn(12L);

        var response = roleService.setPermissions(TestCatalog.admin(), 3L, List.of("USER_ALL", "USER_CREATE"));

        assertThat(response.permissions()).containsExactlyInAnyOrder(Permission.USER_ALL, Permission.USER_DEPARTMENT,
                Permission.USER_SELF, Permission.USER_CREATE);
        assertThat(response.affectedUsers()).isEqualTo(12L);
        assertThat(teacherRows).allSatisfy(row -> assertThat(row.getGrantedBy()).isEqualTo(1L));
    }

    @Test
    void systemRoleIsLocked() {
        when(roleRepository.findById(1L)).thenReturn(Optional.of(role(1L, 1, true)));
        assertThatThrownBy(() -> roleService.setStatus(TestCatalog.admin(), 1L, false))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void rolesAtOrAboveTheEditorsRankCannotBeManaged() {
        AuthUser editor = actor(2L, 2, 10L, Permission.ROLE_ALL, Permission.ROLE_MANAGE);
        when(roleRepository.findById(5L)).thenReturn(Optional.of(role(5L, 2, false)));
        assertThatThrownBy(() -> roleService.setStatus(editor, 5L, false))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void newRoleLevelMustBeBelowTheEditor() {
        AuthUser editor = actor(2L, 2, 10L, Permission.ROLE_ALL, Permission.ROLE_MANAGE);
        RoleRequest request = new RoleRequest("Deputy", "DEPUTY", null, 2, true, false, RoleCategory.STAFF, List.of());
        assertThatThrownBy(() -> roleService.create(editor, request))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(roleRepository, never()).save(any());
    }

    @Test
    void roleWithUsersCannotBeDeleted() {
        Role teacher = role(3L, 3, false);
        when(roleRepository.findById(3L)).thenReturn(Optional.of(teacher));
        when(userRepository.countByRoleId(3L)).thenReturn(1L);
        assertThatThrownBy(() -> roleService.delete(TestCatalog.admin(), 3L))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(roleRepository, never()).delete(any());
    }

    @Test
    void manageNeedsRoleManage() {
        AuthUser viewer = actor(2L, 2, 10L, Permission.ROLE_ALL);
        assertThatThrownBy(() -> roleService.delete(viewer, 3L))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    private static Role role(Long id, int level, boolean system) {
        Role role = new Role();
        ReflectionTestUtils.setField(role, "id", id);
        role.setName("Role " + id);
        role.setLevel(level);
        role.setCategory(RoleCategory.STAFF);
        ReflectionTestUtils.setField(role, "system", system);
        return role;
    }
}
