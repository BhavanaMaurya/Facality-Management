package com.checkats.mapper;

import com.checkats.dto.response.LeaveRequestResponse;
import com.checkats.dto.response.LeaveTypeResponse;
import com.checkats.entity.Department;
import com.checkats.entity.LeaveRequest;
import com.checkats.entity.LeaveType;
import com.checkats.entity.Role;
import com.checkats.entity.User;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class LeaveMapper {

    private LeaveMapper() {
    }

    /** @param roles roles by id, used to name each quota's role */
    public static LeaveTypeResponse toResponse(LeaveType type, Map<Long, Role> roles) {
        List<LeaveTypeResponse.Quota> quotas = type.getQuotas().entrySet().stream()
                .map(entry -> {
                    Role role = roles.get(entry.getKey());
                    return role == null ? null
                            : new LeaveTypeResponse.Quota(role.getId(), role.getName(), role.getLevel(), entry.getValue());
                })
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingInt(LeaveTypeResponse.Quota::roleLevel).thenComparing(LeaveTypeResponse.Quota::roleName))
                .toList();
        return new LeaveTypeResponse(
                type.getId(),
                type.getCode(),
                type.getName(),
                type.getDescription(),
                type.isPaid(),
                type.getCarryForwardMax(),
                type.isUseBeforeUnpaid(),
                type.isActive(),
                quotas,
                type.getCreatedAt());
    }

    public static LeaveRequestResponse toResponse(LeaveRequest request, boolean canDecide, boolean canCancel) {
        User user = request.getUser();
        Department department = user.getDepartment();
        User decidedBy = request.getDecidedBy();
        return new LeaveRequestResponse(
                request.getId(),
                new LeaveRequestResponse.Applicant(user.getId(), user.getFullName(), user.getRole().getName(),
                        department != null ? department.getId() : null,
                        department != null ? department.getName() : null),
                request.getLeaveType().getId(),
                request.getLeaveType().getCode(),
                request.getLeaveType().getName(),
                request.getFromDate(),
                request.getToDate(),
                request.isHalfDay(),
                request.getDays(),
                request.getReason(),
                request.getAttachmentName(),
                request.getStatus(),
                decidedBy != null ? decidedBy.getId() : null,
                decidedBy != null ? decidedBy.getFullName() : null,
                request.getDecidedAt(),
                request.getDecisionRemark(),
                request.getCreatedAt(),
                canDecide,
                canCancel);
    }
}
