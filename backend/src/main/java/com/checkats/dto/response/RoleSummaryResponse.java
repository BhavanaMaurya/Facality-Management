package com.checkats.dto.response;

import com.checkats.entity.enums.RoleCategory;

public record RoleSummaryResponse(
        Long id,
        String code,
        String name,
        int level,
        RoleCategory category,
        boolean requiresDepartment,
        boolean onePerDepartment
) {
}
