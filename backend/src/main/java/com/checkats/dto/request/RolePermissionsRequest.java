package com.checkats.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public record RolePermissionsRequest(@NotNull(message = "Permissions are required") List<String> permissions) {
}
