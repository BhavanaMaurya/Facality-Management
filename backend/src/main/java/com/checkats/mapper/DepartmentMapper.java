package com.checkats.mapper;

import com.checkats.dto.response.DepartmentResponse;
import com.checkats.entity.Department;
import com.checkats.entity.User;

public final class DepartmentMapper {

    private DepartmentMapper() {
    }

    public static DepartmentResponse toResponse(Department department, User hod, long staffCount, long studentCount) {
        return new DepartmentResponse(
                department.getId(),
                department.getName(),
                department.getCode(),
                department.getDescription(),
                department.isActive(),
                hod != null ? hod.getId() : null,
                hod != null ? hod.getFullName() : null,
                staffCount,
                studentCount,
                department.getCreatedAt());
    }
}
