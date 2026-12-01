package com.checkats.dto.response;

import com.checkats.entity.enums.Permission;

import java.time.Instant;
import java.util.List;

public record AuthResponse(
        String accessToken,
        String tokenType,
        Instant expiresAt,
        boolean mustChangePassword,
        UserResponse user,
        List<Permission> permissions
) {
}
