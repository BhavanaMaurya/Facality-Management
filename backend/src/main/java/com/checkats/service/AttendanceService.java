package com.checkats.service;

import com.checkats.dto.request.AttendanceFilter;
import com.checkats.dto.request.AttendanceSheetRequest;
import com.checkats.dto.response.PageResponse;
import com.checkats.dto.response.attendance.AttendanceCalendarResponse;
import com.checkats.dto.response.attendance.AttendanceMonthlyReport;
import com.checkats.dto.response.attendance.AttendanceRecordResponse;
import com.checkats.dto.response.attendance.AttendanceSheetResponse;
import com.checkats.dto.response.attendance.AttendanceSummaryReport;
import com.checkats.dto.response.attendance.AttendanceTodayResponse;
import com.checkats.entity.LeaveRequest;
import com.checkats.entity.enums.AttendanceStatus;
import com.checkats.entity.enums.RoleCategory;
import com.checkats.security.AuthUser;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Attendance follows the attendance scope (SELF / DEPARTMENT / ALL). Marking needs ATTENDANCE_MARK and the rank rule
 * (only people ranked below the marker); reports and exports need ATTENDANCE_REPORT.
 */
public interface AttendanceService {

    /** The caller's own record today. */
    AttendanceTodayResponse today(AuthUser actor);

    /** Staff check-in: PRESENT, or LATE after the configured time. */
    AttendanceTodayResponse checkIn(AuthUser actor);

    AttendanceTodayResponse checkOut(AuthUser actor);

    /** Active people of a department the caller may mark on the date, with their current status. */
    AttendanceSheetResponse sheet(AuthUser actor, LocalDate date, Long departmentId, RoleCategory category);

    AttendanceSheetResponse.SaveResult saveSheet(AuthUser actor, AttendanceSheetRequest request);

    /** One user's month; the caller when userId is null. */
    AttendanceCalendarResponse calendar(AuthUser actor, Long userId, YearMonth month);

    /** Records within scope, newest first. */
    PageResponse<AttendanceRecordResponse> records(AuthUser actor, LocalDate from, LocalDate to, AttendanceStatus status,
                                                   AttendanceFilter filter, Pageable pageable);

    AttendanceSummaryReport summary(AuthUser actor, LocalDate from, LocalDate to, AttendanceFilter filter, Pageable pageable);

    AttendanceMonthlyReport monthly(AuthUser actor, YearMonth month, AttendanceFilter filter, Pageable pageable);

    /** A report as a CSV, Excel or PDF file. */
    ExportFile export(AuthUser actor, ReportKind report, ExportFormat format, LocalDate from, LocalDate to,
                      YearMonth month, AttendanceFilter filter);

    /** Marks every day of an approved leave request as On leave (half-day leave does not override a mark). */
    void recordApprovedLeave(LeaveRequest leave);

    enum ReportKind { SUMMARY, MONTHLY, ABSENTEES }

    enum ExportFormat { CSV, XLSX, PDF }

    record ExportFile(byte[] content, String fileName, String contentType) {
    }
}
