package com.checkats.dto.response;

import java.time.Instant;
import java.time.LocalDate;

public record UserResponse(
        Long id,
        String fullName,
        String mobile,
        String email,
        RoleSummaryResponse role,
        Long departmentId,
        String departmentName,
        boolean active,
        boolean mustChangePassword,
        LocalDate joiningDate,
        Instant lastLoginAt,
        Instant createdAt
) {
}
