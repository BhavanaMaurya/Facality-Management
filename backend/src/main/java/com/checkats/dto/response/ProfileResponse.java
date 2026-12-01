package com.checkats.dto.response;

import com.checkats.entity.enums.Permission;

import java.util.List;

public record ProfileResponse(UserResponse user, List<Permission> permissions) {
}
