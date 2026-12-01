package com.checkats.dto.response;

import java.time.Instant;

public record DepartmentResponse(
        Long id,
        String name,
        String code,
        String description,
        boolean active,
        /** Active holder of the department's one-per-department role (HOD); null when unassigned. */
        Long hodId,
        String hodName,
        long staffCount,
        long studentCount,
        Instant createdAt
) {
}
