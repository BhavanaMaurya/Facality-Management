package com.checkats.dto.response.attendance;

import com.checkats.dto.response.PageResponse;
import com.checkats.entity.enums.AttendanceStatus;

import java.time.YearMonth;
import java.util.List;

/** A month grid: one row per user, one status per day (null when nothing is recorded). */
public record AttendanceMonthlyReport(YearMonth month, int days, PageResponse<Row> rows) {

    /** @param days index 0 is the 1st of the month */
    public record Row(AttendanceRecordResponse.Person user, List<AttendanceStatus> days, AttendanceCounts counts) {
    }
}
