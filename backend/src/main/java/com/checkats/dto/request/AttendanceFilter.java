package com.checkats.dto.request;

import com.checkats.entity.enums.RoleCategory;

/**
 * Optional filters on whose attendance is reported. Results are always limited to the caller's attendance scope.
 */
public record AttendanceFilter(Long departmentId, Long roleId, RoleCategory category, Long userId, String search) {

    public static final AttendanceFilter NONE = new AttendanceFilter(null, null, null, null, null);
}
