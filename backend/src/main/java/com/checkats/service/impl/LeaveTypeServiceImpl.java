package com.checkats.service.impl;

import com.checkats.dto.request.LeaveTypeRequest;
import com.checkats.dto.response.LeaveTypeResponse;
import com.checkats.entity.LeaveType;
import com.checkats.entity.Role;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.PermissionModule;
import com.checkats.entity.enums.PermissionScope;
import com.checkats.exception.ApiException;
import com.checkats.mapper.LeaveMapper;
import com.checkats.repository.LeaveRequestRepository;
import com.checkats.repository.LeaveTypeRepository;
import com.checkats.repository.RoleRepository;
import com.checkats.security.AuthUser;
import com.checkats.service.LeaveTypeService;
import com.checkats.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class LeaveTypeServiceImpl implements LeaveTypeService {

    private static final Sort TYPE_ORDER = Sort.by("name");

    private final LeaveTypeRepository leaveTypeRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final RoleRepository roleRepository;
    private final PermissionService permissionService;

    @Override
    @Transactional(readOnly = true)
    public List<LeaveTypeResponse> list(AuthUser actor, Boolean active) {
        permissionService.requireScope(actor, PermissionModule.LEAVE);
        List<LeaveType> types = active == null
                ? leaveTypeRepository.findAll(TYPE_ORDER)
                : leaveTypeRepository.findByActive(active, TYPE_ORDER);
        Map<Long, Role> roles = rolesById();
        return types.stream().map(type -> LeaveMapper.toResponse(type, roles)).toList();
    }

    @Override
    public LeaveTypeResponse create(AuthUser actor, LeaveTypeRequest request) {
        requireManage(actor);
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (leaveTypeRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw ApiException.conflict("A leave type with this name already exists");
        }
        if (leaveTypeRepository.existsByCodeIgnoreCase(code)) {
            throw ApiException.conflict("A leave type with this code already exists");
        }
        Map<Long, Role> roles = rolesById();
        LeaveType type = new LeaveType();
        apply(type, request, code, roles);
        type.setActive(true);
        return LeaveMapper.toResponse(leaveTypeRepository.save(type), roles);
    }

    @Override
    public LeaveTypeResponse update(AuthUser actor, Long id, LeaveTypeRequest request) {
        requireManage(actor);
        LeaveType type = load(id);
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (leaveTypeRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw ApiException.conflict("A leave type with this name already exists");
        }
        if (leaveTypeRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw ApiException.conflict("A leave type with this code already exists");
        }
        Map<Long, Role> roles = rolesById();
        apply(type, request, code, roles);
        return LeaveMapper.toResponse(type, roles);
    }

    @Override
    public LeaveTypeResponse setStatus(AuthUser actor, Long id, boolean active) {
        requireManage(actor);
        LeaveType type = load(id);
        type.setActive(active);
        return LeaveMapper.toResponse(type, rolesById());
    }

    @Override
    public void delete(AuthUser actor, Long id) {
        requireManage(actor);
        LeaveType type = load(id);
        if (leaveRequestRepository.existsByLeaveTypeId(id)) {
            throw ApiException.conflict("This leave type has been used in leave requests. Deactivate it instead.");
        }
        leaveTypeRepository.delete(type);
    }

    /** LEAVE_TYPE_MANAGE only works together with LEAVE_ALL. */
    private void requireManage(AuthUser actor) {
        permissionService.require(actor, Permission.LEAVE_TYPE_MANAGE);
        if (permissionService.requireScope(actor, PermissionModule.LEAVE) != PermissionScope.ALL) {
            throw ApiException.forbidden("You do not have permission to manage leave types");
        }
    }

    private static void apply(LeaveType type, LeaveTypeRequest request, String code, Map<Long, Role> roles) {
        Map<Long, BigDecimal> quotas = new HashMap<>();
        // Unpaid leave (Loss of pay) needs no balance, so it carries no monthly credit.
        List<LeaveTypeRequest.Quota> requested = request.paid() ? request.quotas() : List.of();
        for (LeaveTypeRequest.Quota quota : requested) {
            Role role = roles.get(quota.roleId());
            if (role == null) {
                throw ApiException.notFound("Role not found");
            }
            if (role.isSystem()) {
                throw ApiException.badRequest("The " + role.getName() + " role cannot take leave");
            }
            if (quota.days().remainder(new BigDecimal("0.5")).signum() != 0) {
                throw ApiException.badRequest("Use whole or half days for " + role.getName());
            }
            if (quotas.put(role.getId(), quota.days()) != null) {
                throw ApiException.badRequest("Role " + role.getName() + " is listed more than once");
            }
        }
        type.setName(request.name().trim());
        type.setCode(code);
        type.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);
        type.setPaid(request.paid());
        BigDecimal carry = request.paid() && request.carryForwardMax() != null ? request.carryForwardMax() : BigDecimal.ZERO;
        if (carry.remainder(new BigDecimal("0.5")).signum() != 0) {
            throw ApiException.badRequest("Use whole or half days for carry forward");
        }
        type.setCarryForwardMax(carry);
        type.setUseBeforeUnpaid(request.paid() && Boolean.TRUE.equals(request.useBeforeUnpaid()));
        type.getQuotas().clear();
        type.getQuotas().putAll(quotas);
    }

    private LeaveType load(Long id) {
        return leaveTypeRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Leave type not found"));
    }

    private Map<Long, Role> rolesById() {
        return roleRepository.findAll().stream().collect(Collectors.toMap(Role::getId, Function.identity()));
    }
}
