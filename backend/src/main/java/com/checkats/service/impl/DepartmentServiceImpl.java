package com.checkats.service.impl;

import com.checkats.dto.request.DepartmentRequest;
import com.checkats.dto.response.DepartmentResponse;
import com.checkats.entity.Department;
import com.checkats.entity.User;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.PermissionModule;
import com.checkats.entity.enums.PermissionScope;
import com.checkats.entity.enums.RoleCategory;
import com.checkats.exception.ApiException;
import com.checkats.mapper.DepartmentMapper;
import com.checkats.repository.DepartmentRepository;
import com.checkats.repository.UserRepository;
import com.checkats.security.AuthUser;
import com.checkats.service.DepartmentService;
import com.checkats.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class DepartmentServiceImpl implements DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final PermissionService permissionService;

    @Override
    @Transactional(readOnly = true)
    public List<DepartmentResponse> list(AuthUser actor) {
        PermissionScope scope = permissionService.requireScope(actor, PermissionModule.DEPARTMENT);
        List<Department> departments = scope == PermissionScope.ALL
                ? departmentRepository.findAll(Sort.by("name"))
                : departmentRepository.findById(actor.departmentId() == null ? -1L : actor.departmentId()).stream().toList();
        return toResponses(departments);
    }

    @Override
    @Transactional(readOnly = true)
    public DepartmentResponse get(AuthUser actor, Long id) {
        permissionService.checkDepartmentInScope(actor, PermissionModule.DEPARTMENT, id);
        return toResponses(List.of(load(id))).getFirst();
    }

    @Override
    public DepartmentResponse create(AuthUser actor, DepartmentRequest request) {
        requireManage(actor);
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (departmentRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw ApiException.conflict("A department with this name already exists");
        }
        if (departmentRepository.existsByCodeIgnoreCase(code)) {
            throw ApiException.conflict("A department with this code already exists");
        }
        Department department = new Department();
        apply(department, request, code);
        department.setActive(true);
        return toResponses(List.of(departmentRepository.save(department))).getFirst();
    }

    @Override
    public DepartmentResponse update(AuthUser actor, Long id, DepartmentRequest request) {
        requireManage(actor);
        Department department = load(id);
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (departmentRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw ApiException.conflict("A department with this name already exists");
        }
        if (departmentRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw ApiException.conflict("A department with this code already exists");
        }
        apply(department, request, code);
        return toResponses(List.of(department)).getFirst();
    }

    @Override
    public DepartmentResponse setStatus(AuthUser actor, Long id, boolean active) {
        requireManage(actor);
        Department department = load(id);
        department.setActive(active);
        return toResponses(List.of(department)).getFirst();
    }

    @Override
    public void delete(AuthUser actor, Long id) {
        requireManage(actor);
        Department department = load(id);
        if (userRepository.existsByDepartmentId(id)) {
            throw ApiException.conflict("Department still has users. Move or delete them first, or deactivate the department.");
        }
        departmentRepository.delete(department);
    }

    /** DEPARTMENT_MANAGE only works together with DEPARTMENT_ALL. */
    private void requireManage(AuthUser actor) {
        permissionService.require(actor, Permission.DEPARTMENT_MANAGE);
        if (permissionService.requireScope(actor, PermissionModule.DEPARTMENT) != PermissionScope.ALL) {
            throw ApiException.forbidden("You do not have permission to manage departments");
        }
    }

    private Department load(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Department not found"));
    }

    private static void apply(Department department, DepartmentRequest request, String code) {
        department.setName(request.name().trim());
        department.setCode(code);
        department.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);
    }

    private List<DepartmentResponse> toResponses(List<Department> departments) {
        // Heads come sorted by rank, so the first holder per department wins.
        Map<Long, User> hods = userRepository.findDepartmentHeads().stream()
                .collect(Collectors.toMap(hod -> hod.getDepartment().getId(), Function.identity(), (a, b) -> a));
        Map<Long, Map<RoleCategory, Long>> counts = new HashMap<>();
        for (Object[] row : userRepository.countGroupedByDepartmentAndCategory()) {
            counts.computeIfAbsent((Long) row[0], k -> new HashMap<>()).put((RoleCategory) row[1], (Long) row[2]);
        }
        return departments.stream()
                .map(department -> {
                    Map<RoleCategory, Long> byCategory = counts.getOrDefault(department.getId(), Map.of());
                    return DepartmentMapper.toResponse(department, hods.get(department.getId()),
                            byCategory.getOrDefault(RoleCategory.STAFF, 0L), byCategory.getOrDefault(RoleCategory.STUDENT, 0L));
                })
                .toList();
    }
}
