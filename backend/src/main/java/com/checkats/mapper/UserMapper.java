package com.checkats.mapper;

import com.checkats.dto.response.UserResponse;
import com.checkats.entity.Department;
import com.checkats.entity.User;

public final class UserMapper {

    private UserMapper() {
    }

    public static UserResponse toResponse(User user) {
        Department department = user.getDepartment();
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getMobile(),
                user.getEmail(),
                RoleMapper.toSummary(user.getRole()),
                department != null ? department.getId() : null,
                department != null ? department.getName() : null,
                user.isActive(),
                user.isMustChangePassword(),
                user.getJoiningDate(),
                user.getLastLoginAt(),
                user.getCreatedAt());
    }
}
