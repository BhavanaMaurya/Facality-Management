package com.checkats.mapper;

import com.checkats.dto.response.attendance.AttendanceRecordResponse;
import com.checkats.dto.response.attendance.AttendanceSheetResponse;
import com.checkats.entity.AttendanceRecord;
import com.checkats.entity.Department;
import com.checkats.entity.LeaveRequest;
import com.checkats.entity.User;

public final class AttendanceMapper {

    private AttendanceMapper() {
    }

    public static AttendanceRecordResponse.Person toPerson(User user) {
        Department department = user.getDepartment();
        return new AttendanceRecordResponse.Person(user.getId(), user.getFullName(), user.getRole().getName(),
                user.getRole().getCategory(),
                department != null ? department.getId() : null,
                department != null ? department.getName() : null);
    }

    /** The record's user must be loaded with role and department. */
    public static AttendanceRecordResponse toResponse(AttendanceRecord record) {
        return toResponse(record, record.getUser());
    }

    public static AttendanceRecordResponse toResponse(AttendanceRecord record, User user) {
        User markedBy = record.getMarkedBy();
        LeaveRequest leave = record.getLeaveRequest();
        return new AttendanceRecordResponse(
                record.getId(),
                toPerson(user),
                record.getDate(),
                record.getStatus(),
                record.getCheckIn(),
                record.getCheckOut(),
                record.getRemark(),
                markedBy != null ? markedBy.getId() : null,
                markedBy != null ? markedBy.getFullName() : null,
                leave != null ? leave.getLeaveType().getName() : null,
                leave != null && leave.isHalfDay(),
                record.lockedByLeave());
    }

    /** @param record null when nothing is recorded yet */
    public static AttendanceSheetResponse.Entry toSheetEntry(User user, AttendanceRecord record) {
        if (record == null) {
            return new AttendanceSheetResponse.Entry(user.getId(), user.getFullName(), user.getMobile(),
                    user.getRole().getName(), user.getRole().getCategory(), null, null, null, null, null, null,
                    false, false);
        }
        LeaveRequest leave = record.getLeaveRequest();
        return new AttendanceSheetResponse.Entry(user.getId(), user.getFullName(), user.getMobile(),
                user.getRole().getName(), user.getRole().getCategory(), record.getStatus(), record.getCheckIn(),
                record.getCheckOut(), record.getRemark(),
                record.getMarkedBy() != null ? record.getMarkedBy().getFullName() : null,
                leave != null ? leave.getLeaveType().getName() : null,
                leave != null && leave.isHalfDay(),
                record.lockedByLeave());
    }
}
