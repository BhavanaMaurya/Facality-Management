package com.checkats.controller;

import com.checkats.dto.request.AttendanceFilter;
import com.checkats.dto.request.AttendanceSheetRequest;
import com.checkats.dto.response.PageResponse;
import com.checkats.dto.response.attendance.AttendanceCalendarResponse;
import com.checkats.dto.response.attendance.AttendanceMonthlyReport;
import com.checkats.dto.response.attendance.AttendanceRecordResponse;
import com.checkats.dto.response.attendance.AttendanceSheetResponse;
import com.checkats.dto.response.attendance.AttendanceSummaryReport;
import com.checkats.dto.response.attendance.AttendanceTodayResponse;
import com.checkats.entity.enums.AttendanceStatus;
import com.checkats.entity.enums.RoleCategory;
import com.checkats.security.AuthUser;
import com.checkats.service.AttendanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;

@RestController
@RequestMapping("/api/attendance")
@RequiredArgsConstructor
public class AttendanceController {

    private final AttendanceService attendanceService;

    @GetMapping("/today")
    public AttendanceTodayResponse today(@AuthenticationPrincipal AuthUser actor) {
        return attendanceService.today(actor);
    }

    @PostMapping("/check-in")
    public AttendanceTodayResponse checkIn(@AuthenticationPrincipal AuthUser actor) {
        return attendanceService.checkIn(actor);
    }

    @PostMapping("/check-out")
    public AttendanceTodayResponse checkOut(@AuthenticationPrincipal AuthUser actor) {
        return attendanceService.checkOut(actor);
    }

    @GetMapping("/sheet")
    public AttendanceSheetResponse sheet(@AuthenticationPrincipal AuthUser actor,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                         @RequestParam(required = false) Long departmentId,
                                         @RequestParam(required = false) RoleCategory category) {
        return attendanceService.sheet(actor, date, departmentId, category);
    }

    @PutMapping("/sheet")
    public AttendanceSheetResponse.SaveResult saveSheet(@AuthenticationPrincipal AuthUser actor,
                                                        @Valid @RequestBody AttendanceSheetRequest request) {
        return attendanceService.saveSheet(actor, request);
    }

    /** {@code month} as yyyy-MM; defaults to the current month and to the caller. */
    @GetMapping("/calendar")
    public AttendanceCalendarResponse calendar(@AuthenticationPrincipal AuthUser actor,
                                               @RequestParam(required = false) Long userId,
                                               @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return attendanceService.calendar(actor, userId, month);
    }

    @GetMapping("/records")
    public PageResponse<AttendanceRecordResponse> records(@AuthenticationPrincipal AuthUser actor,
                                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                          @RequestParam(required = false) AttendanceStatus status,
                                                          @RequestParam(required = false) Long departmentId,
                                                          @RequestParam(required = false) Long roleId,
                                                          @RequestParam(required = false) RoleCategory category,
                                                          @RequestParam(required = false) Long userId,
                                                          @RequestParam(required = false) String search,
                                                          @PageableDefault(size = 20, sort = "date", direction = Sort.Direction.DESC)
                                                          Pageable pageable) {
        return attendanceService.records(actor, from, to, status,
                new AttendanceFilter(departmentId, roleId, category, userId, search), pageable);
    }

    @GetMapping("/reports/summary")
    public AttendanceSummaryReport summary(@AuthenticationPrincipal AuthUser actor,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                           @RequestParam(required = false) Long departmentId,
                                           @RequestParam(required = false) Long roleId,
                                           @RequestParam(required = false) RoleCategory category,
                                           @RequestParam(required = false) Long userId,
                                           @RequestParam(required = false) String search,
                                           @PageableDefault(size = 20) Pageable pageable) {
        return attendanceService.summary(actor, from, to,
                new AttendanceFilter(departmentId, roleId, category, userId, search), pageable);
    }

    @GetMapping("/reports/monthly")
    public AttendanceMonthlyReport monthly(@AuthenticationPrincipal AuthUser actor,
                                           @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                                           @RequestParam(required = false) Long departmentId,
                                           @RequestParam(required = false) Long roleId,
                                           @RequestParam(required = false) RoleCategory category,
                                           @RequestParam(required = false) Long userId,
                                           @RequestParam(required = false) String search,
                                           @PageableDefault(size = 20) Pageable pageable) {
        return attendanceService.monthly(actor, month,
                new AttendanceFilter(departmentId, roleId, category, userId, search), pageable);
    }

    /** {@code from}/{@code to} for SUMMARY and ABSENTEES, {@code month} for MONTHLY. */
    @GetMapping("/reports/export")
    public ResponseEntity<byte[]> export(@AuthenticationPrincipal AuthUser actor,
                                         @RequestParam AttendanceService.ReportKind report,
                                         @RequestParam AttendanceService.ExportFormat format,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                         @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                                         @RequestParam(required = false) Long departmentId,
                                         @RequestParam(required = false) Long roleId,
                                         @RequestParam(required = false) RoleCategory category,
                                         @RequestParam(required = false) Long userId,
                                         @RequestParam(required = false) String search) {
        AttendanceService.ExportFile file = attendanceService.export(actor, report, format, from, to, month,
                new AttendanceFilter(departmentId, roleId, category, userId, search));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.fileName()).build().toString())
                .body(file.content());
    }
}
