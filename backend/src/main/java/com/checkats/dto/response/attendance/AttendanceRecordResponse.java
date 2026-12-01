package com.checkats.dto.response.attendance;

import com.checkats.entity.enums.AttendanceStatus;
import com.checkats.entity.enums.RoleCategory;

import java.time.Instant;
import java.time.LocalDate;

/**
 * @param lockedByLeave a full day of approved leave; it cannot be marked over
 * @param leaveTypeName the approved leave behind the record, if any
 */
public record AttendanceRecordResponse(
        Long id,
        Person user,
        LocalDate date,
        AttendanceStatus status,
        Instant checkIn,
        Instant checkOut,
        String remark,
        Long markedById,
        String markedByName,
        String leaveTypeName,
        boolean halfDayLeave,
        boolean lockedByLeave
) {

    public record Person(Long id, String fullName, String roleName, RoleCategory category,
                         Long departmentId, String departmentName) {
    }
}
