package com.checkats.dto.response;

import com.checkats.entity.enums.Permission;

import java.util.List;

/**
 * @param affectedUsers number of users with the role, whose access changes on their next request
 */
public record RolePermissionsResponse(List<Permission> permissions, long affectedUsers) {
}
