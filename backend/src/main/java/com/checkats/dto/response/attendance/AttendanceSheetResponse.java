package com.checkats.dto.response.attendance;

import com.checkats.entity.enums.AttendanceStatus;
import com.checkats.entity.enums.RoleCategory;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** The people the caller may mark on a date, with what is recorded for them so far. */
public record AttendanceSheetResponse(LocalDate date, Long departmentId, List<Entry> entries) {

    /**
     * @param status        null when nothing is recorded yet
     * @param lockedByLeave a full day of approved leave; saving skips it
     */
    public record Entry(Long userId, String fullName, String mobile, String roleName, RoleCategory category,
                        AttendanceStatus status, Instant checkIn, Instant checkOut, String remark,
                        String markedByName, String leaveTypeName, boolean halfDayLeave, boolean lockedByLeave) {
    }

    /** @param skipped people on a full day of approved leave, left as they were */
    public record SaveResult(int saved, int skipped) {
    }
}
