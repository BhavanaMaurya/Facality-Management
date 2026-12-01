package com.checkats.dto.response.attendance;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * The caller's attendance today, for the dashboard check-in widget.
 *
 * @param record     today's record, or null before check-in / marking
 * @param canCheckIn staff can check in and out themselves; students are marked by staff
 * @param lateAfter  a check-in after this local time is recorded as late
 */
public record AttendanceTodayResponse(LocalDate date, AttendanceRecordResponse record, boolean canCheckIn,
                                      LocalTime lateAfter, String zone) {
}
