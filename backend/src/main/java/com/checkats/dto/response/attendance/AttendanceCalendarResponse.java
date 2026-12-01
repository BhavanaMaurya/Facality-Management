package com.checkats.dto.response.attendance;

import java.time.YearMonth;
import java.util.List;

/** One user's records for a month (days without a record are left out). */
public record AttendanceCalendarResponse(AttendanceRecordResponse.Person user, YearMonth month,
                                         List<AttendanceRecordResponse> records, AttendanceCounts counts) {
}
