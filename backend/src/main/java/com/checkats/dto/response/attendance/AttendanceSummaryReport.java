package com.checkats.dto.response.attendance;

import com.checkats.dto.response.PageResponse;

import java.time.LocalDate;

/** Attendance per user over a date range, plus totals over every user matching the filters. */
public record AttendanceSummaryReport(LocalDate from, LocalDate to, AttendanceCounts totals, PageResponse<Row> rows) {

    public record Row(AttendanceRecordResponse.Person user, AttendanceCounts counts) {
    }
}
