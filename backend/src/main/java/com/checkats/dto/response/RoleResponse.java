package com.checkats.dto.response;

import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.RoleCategory;

import java.time.Instant;
import java.util.List;

public record RoleResponse(
        Long id,
        String code,
        String name,
        String description,
        int level,
        boolean requiresDepartment,
        boolean onePerDepartment,
        RoleCategory category,
        boolean active,
        boolean system,
        long userCount,
        List<Permission> permissions,
        Instant createdAt
) {
}
