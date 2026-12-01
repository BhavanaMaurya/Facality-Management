package com.checkats.mapper;

import com.checkats.dto.response.RoleResponse;
import com.checkats.dto.response.RoleSummaryResponse;
import com.checkats.entity.Role;
import com.checkats.entity.enums.Permission;

import java.util.Collection;
import java.util.List;

public final class RoleMapper {

    private RoleMapper() {
    }

    public static RoleSummaryResponse toSummary(Role role) {
        return new RoleSummaryResponse(
                role.getId(),
                role.getCode(),
                role.getName(),
                role.getLevel(),
                role.getCategory(),
                role.isRequiresDepartment(),
                role.isOnePerDepartment());
    }

    public static RoleResponse toResponse(Role role, long userCount, Collection<Permission> permissions) {
        return new RoleResponse(
                role.getId(),
                role.getCode(),
                role.getName(),
                role.getDescription(),
                role.getLevel(),
                role.isRequiresDepartment(),
                role.isOnePerDepartment(),
                role.getCategory(),
                role.isActive(),
                role.isSystem(),
                userCount,
                List.copyOf(permissions),
                role.getCreatedAt());
    }
}
