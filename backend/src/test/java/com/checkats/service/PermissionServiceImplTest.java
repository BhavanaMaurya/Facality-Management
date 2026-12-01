package com.checkats.service;

import com.checkats.entity.Department;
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
import com.checkats.service.impl.PermissionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static com.checkats.service.TestCatalog.actor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PermissionServiceImplTest {

    private RolePermissionRepository rolePermissionRepository;
    private PermissionServiceImpl permissionService;

    @BeforeEach
    void setUp() {
        PermissionDefRepository defRepository = mock(PermissionDefRepository.class);
        when(defRepository.findAll(any(Sort.class))).thenReturn(TestCatalog.definitions());
        rolePermissionRepository = mock(RolePermissionRepository.class);
        permissionService = new PermissionServiceImpl(defRepository, rolePermissionRepository);
    }

    @Test
    void effectiveScopeIsTheHighestHeld() {
        AuthUser hod = actor(2L, 2, 10L, Permission.USER_DEPARTMENT, Permission.USER_SELF, Permission.USER_CREATE);
        assertThat(permissionService.effectiveScope(hod, PermissionModule.USER)).isEqualTo(PermissionScope.DEPARTMENT);
        assertThat(permissionService.effectiveScope(hod, PermissionModule.ROLE)).isEqualTo(PermissionScope.NONE);
    }

    @Test
    void moduleWithoutScopeIsForbidden() {
        AuthUser teacher = actor(3L, 3, 10L, Permission.DEPARTMENT_SELF);
        assertThatThrownBy(() -> permissionService.requireScope(teacher, PermissionModule.USER))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void allScopeReachesEveryDepartment() {
        AuthUser admin = actor(1L, 1, null, Permission.USER_ALL);
        assertThatCode(() -> permissionService.checkUserInScope(admin, PermissionModule.USER, user(5L, 99L)))
                .doesNotThrowAnyException();
    }

    @Test
    void departmentScopeIsLimitedToOwnDepartmentAndSelf() {
        AuthUser hod = actor(2L, 2, 10L, Permission.USER_DEPARTMENT, Permission.USER_SELF);
        assertThatCode(() -> permissionService.checkUserInScope(hod, PermissionModule.USER, user(5L, 10L)))
                .doesNotThrowAnyException();
        assertThatCode(() -> permissionService.checkUserInScope(hod, PermissionModule.USER, user(2L, null)))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> permissionService.checkUserInScope(hod, PermissionModule.USER, user(6L, 11L)))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void selfScopeIsLimitedToOwnRecord() {
        AuthUser student = actor(7L, 4, 10L, Permission.USER_SELF);
        assertThatCode(() -> permissionService.checkUserInScope(student, PermissionModule.USER, user(7L, 10L)))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> permissionService.checkUserInScope(student, PermissionModule.USER, user(8L, 10L)))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void departmentSelfScopeSeesOnlyOwnDepartment() {
        AuthUser teacher = actor(3L, 3, 10L, Permission.DEPARTMENT_SELF);
        assertThatCode(() -> permissionService.checkDepartmentInScope(teacher, PermissionModule.DEPARTMENT, 10L))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> permissionService.checkDepartmentInScope(teacher, PermissionModule.DEPARTMENT, 11L))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void missingActionIsForbidden() {
        AuthUser teacher = actor(3L, 3, 10L, Permission.USER_DEPARTMENT, Permission.USER_SELF);
        assertThatThrownBy(() -> permissionService.require(teacher, Permission.USER_CREATE))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void rankRuleNeedsAStrictlyLowerRole() {
        AuthUser hod = actor(2L, 2, 10L);
        assertThatCode(() -> permissionService.checkOutranks(hod, role(3, false), "x")).doesNotThrowAnyException();
        assertThatThrownBy(() -> permissionService.checkOutranks(hod, role(2, false), "x")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> permissionService.checkOutranks(hod, role(1, true), "x")).isInstanceOf(ApiException.class);
    }

    @Test
    void permissionsComeFromTheRole() {
        RolePermission rp = new RolePermission();
        rp.setRoleId(4L);
        rp.setPermission(Permission.USER_SELF);
        when(rolePermissionRepository.findByRoleId(4L)).thenReturn(List.of(rp));
        assertThat(permissionService.permissionsOf(role(4, false))).containsExactly(Permission.USER_SELF);
    }

    @Test
    void systemRoleHoldsTheWholeCatalogue() {
        assertThat(permissionService.permissionsOf(role(1, true))).hasSize(TestCatalog.definitions().size());
    }

    static Role role(int level, boolean system) {
        Role role = new Role();
        ReflectionTestUtils.setField(role, "id", (long) level);
        role.setLevel(level);
        ReflectionTestUtils.setField(role, "system", system);
        return role;
    }

    private static User user(Long id, Long departmentId) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        if (departmentId != null) {
            Department department = new Department();
            ReflectionTestUtils.setField(department, "id", departmentId);
            user.setDepartment(department);
        }
        return user;
    }
}
