package com.checkats.service.impl;

import com.checkats.config.AppProperties;
import com.checkats.dto.request.AttendanceFilter;
import com.checkats.dto.request.AttendanceSheetRequest;
import com.checkats.dto.response.PageResponse;
import com.checkats.dto.response.attendance.AttendanceCalendarResponse;
import com.checkats.dto.response.attendance.AttendanceCounts;
import com.checkats.dto.response.attendance.AttendanceMonthlyReport;
import com.checkats.dto.response.attendance.AttendanceRecordResponse;
import com.checkats.dto.response.attendance.AttendanceSheetResponse;
import com.checkats.dto.response.attendance.AttendanceSummaryReport;
import com.checkats.dto.response.attendance.AttendanceTodayResponse;
import com.checkats.entity.AttendanceRecord;
import com.checkats.entity.Department;
import com.checkats.entity.LeaveRequest;
import com.checkats.entity.User;
import com.checkats.entity.enums.AttendanceStatus;
import com.checkats.entity.enums.NotificationType;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.PermissionModule;
import com.checkats.entity.enums.PermissionScope;
import com.checkats.entity.enums.RoleCategory;
import com.checkats.exception.ApiException;
import com.checkats.mapper.AttendanceMapper;
import com.checkats.report.ReportTable;
import com.checkats.report.TableExporter;
import com.checkats.repository.AttendanceRecordRepository;
import com.checkats.repository.DepartmentRepository;
import com.checkats.repository.UserRepository;
import com.checkats.security.AuthUser;
import com.checkats.service.AttendanceService;
import com.checkats.service.NotificationService;
import com.checkats.service.PermissionService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class AttendanceServiceImpl implements AttendanceService {

    /** Longest date range a report may cover. */
    static final int MAX_RANGE_DAYS = 366;
    /** Most rows an export writes. */
    static final int MAX_EXPORT_ROWS = 5000;

    private static final Sort PEOPLE_ORDER = Sort.by("fullName", "id");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final AttendanceRecordRepository recordRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PermissionService permissionService;
    private final NotificationService notificationService;
    private final EntityManager entityManager;
    private final AppProperties properties;
    private final Clock clock;

    // ---------------------------------------------------------------- self check-in

    @Override
    @Transactional(readOnly = true)
    public AttendanceTodayResponse today(AuthUser actor) {
        permissionService.requireScope(actor, PermissionModule.ATTENDANCE);
        User user = loadUser(actor.id());
        LocalDate today = today();
        AttendanceRecord record = recordRepository.findByUserIdAndDate(user.getId(), today).orElse(null);
        return todayResponse(user, today, record);
    }

    @Override
    public AttendanceTodayResponse checkIn(AuthUser actor) {
        User user = loadSelfCheckInUser(actor);
        LocalDate today = today();
        AttendanceRecord record = recordRepository.findByUserIdAndDate(user.getId(), today).orElse(null);
        if (record != null && record.lockedByLeave()) {
            throw ApiException.badRequest("You are on approved leave today");
        }
        if (record != null && record.getCheckIn() != null) {
            throw ApiException.conflict("You have already checked in today");
        }
        if (record == null) {
            record = newRecord(user, today);
        }
        Instant now = clock.instant();
        LocalTime localTime = now.atZone(zone()).toLocalTime();
        record.setCheckIn(now.truncatedTo(ChronoUnit.SECONDS));
        record.setStatus(localTime.isAfter(properties.attendance().lateAfter()) ? AttendanceStatus.LATE : AttendanceStatus.PRESENT);
        record.setMarkedBy(user);
        recordRepository.save(record);
        return todayResponse(user, today, record);
    }

    @Override
    public AttendanceTodayResponse checkOut(AuthUser actor) {
        User user = loadSelfCheckInUser(actor);
        LocalDate today = today();
        AttendanceRecord record = recordRepository.findByUserIdAndDate(user.getId(), today)
                .filter(r -> r.getCheckIn() != null)
                .orElseThrow(() -> ApiException.badRequest("Check in before checking out"));
        if (record.getCheckOut() != null) {
            throw ApiException.conflict("You have already checked out today");
        }
        record.setCheckOut(clock.instant().truncatedTo(ChronoUnit.SECONDS));
        return todayResponse(user, today, record);
    }

    // ---------------------------------------------------------------- marking

    @Override
    @Transactional(readOnly = true)
    public AttendanceSheetResponse sheet(AuthUser actor, LocalDate date, Long departmentId, RoleCategory category) {
        PermissionScope scope = requireMarkScope(actor);
        LocalDate day = date != null ? date : today();
        checkMarkableDate(day);
        Long department = resolveMarkDepartment(actor, scope, departmentId);

        List<User> people = userRepository.findAll(markableSpec(actor, department, category), PEOPLE_ORDER);
        Map<Long, AttendanceRecord> records = people.isEmpty() ? Map.of()
                : recordRepository.findByUserIdInAndDate(ids(people), day).stream()
                .collect(Collectors.toMap(r -> r.getUser().getId(), Function.identity()));
        List<AttendanceSheetResponse.Entry> entries = people.stream()
                .map(user -> AttendanceMapper.toSheetEntry(user, records.get(user.getId())))
                .toList();
        return new AttendanceSheetResponse(day, department, entries);
    }

    @Override
    public AttendanceSheetResponse.SaveResult saveSheet(AuthUser actor, AttendanceSheetRequest request) {
        requireMarkScope(actor);
        checkMarkableDate(request.date());
        Map<Long, AttendanceSheetRequest.Entry> entries = new HashMap<>();
        for (AttendanceSheetRequest.Entry entry : request.entries()) {
            if (entries.put(entry.userId(), entry) != null) {
                throw ApiException.badRequest("A person is listed more than once");
            }
        }
        List<User> people = userRepository.findAll(
                (root, query, cb) -> root.get("id").in(entries.keySet()), PEOPLE_ORDER);
        if (people.size() != entries.size()) {
            throw ApiException.notFound("User not found");
        }
        User marker = loadUser(actor.id());
        for (User user : people) {
            checkMarkable(actor, user);
        }
        Map<Long, AttendanceRecord> existing = recordRepository.findByUserIdInAndDate(entries.keySet(), request.date())
                .stream().collect(Collectors.toMap(r -> r.getUser().getId(), Function.identity()));

        int saved = 0;
        int skipped = 0;
        List<Long> newlyAbsent = new ArrayList<>();
        for (User user : people) {
            AttendanceSheetRequest.Entry entry = entries.get(user.getId());
            AttendanceRecord record = existing.get(user.getId());
            if (record != null && record.lockedByLeave()) {
                skipped++;
                continue;
            }
            if (record == null) {
                record = newRecord(user, request.date());
            }
            if (entry.status() == AttendanceStatus.ABSENT && record.getStatus() != AttendanceStatus.ABSENT) {
                newlyAbsent.add(user.getId());
            }
            record.setStatus(entry.status());
            record.setRemark(StringUtils.hasText(entry.remark()) ? entry.remark().trim() : null);
            record.setMarkedBy(marker);
            recordRepository.save(record);
            saved++;
        }
        if (!newlyAbsent.isEmpty()) {
            notificationService.notify(newlyAbsent, NotificationType.ATTENDANCE_ABSENT, "Marked absent",
                    "You were marked absent on " + DATE_FORMAT.format(request.date()) + " by " + marker.getFullName() + ".",
                    "/attendance?month=" + YearMonth.from(request.date()));
        }
        return new AttendanceSheetResponse.SaveResult(saved, skipped);
    }

    @Override
    public void recordApprovedLeave(LeaveRequest leave) {
        User user = leave.getUser();
        Map<LocalDate, AttendanceRecord> existing = recordRepository
                .findByUserIdInAndDateBetween(List.of(user.getId()), leave.getFromDate(), leave.getToDate()).stream()
                .collect(Collectors.toMap(AttendanceRecord::getDate, Function.identity()));
        for (LocalDate day = leave.getFromDate(); !day.isAfter(leave.getToDate()); day = day.plusDays(1)) {
            AttendanceRecord record = existing.get(day);
            if (leave.isHalfDay() && record != null) {
                // The other half was worked: keep the mark and note the leave.
                record.setLeaveRequest(leave);
                record.setRemark("Half day leave");
                continue;
            }
            if (record == null) {
                record = newRecord(user, day);
            }
            record.setStatus(AttendanceStatus.ON_LEAVE);
            record.setLeaveRequest(leave);
            record.setMarkedBy(null);
            record.setRemark(leave.isHalfDay() ? "Half day leave" : leave.getLeaveType().getName());
            recordRepository.save(record);
        }
    }

    // ---------------------------------------------------------------- viewing

    @Override
    @Transactional(readOnly = true)
    public AttendanceCalendarResponse calendar(AuthUser actor, Long userId, YearMonth month) {
        User user = loadVisibleUser(actor, userId);
        YearMonth forMonth = month != null ? month : YearMonth.from(today());
        List<AttendanceRecord> records = recordRepository.findByUserIdAndDateBetweenOrderByDate(user.getId(),
                forMonth.atDay(1), forMonth.atEndOfMonth());
        Map<AttendanceStatus, Long> counts = records.stream()
                .collect(Collectors.groupingBy(AttendanceRecord::getStatus, () -> new EnumMap<>(AttendanceStatus.class),
                        Collectors.counting()));
        return new AttendanceCalendarResponse(AttendanceMapper.toPerson(user), forMonth,
                records.stream().map(r -> AttendanceMapper.toResponse(r, user)).toList(),
                AttendanceCounts.of(counts));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AttendanceRecordResponse> records(AuthUser actor, LocalDate from, LocalDate to,
                                                          AttendanceStatus status, AttendanceFilter filter,
                                                          Pageable pageable) {
        PermissionScope scope = permissionService.requireScope(actor, PermissionModule.ATTENDANCE);
        Specification<AttendanceRecord> spec = recordSpec(actor, scope, from, to, status, filter);
        Page<AttendanceRecord> page = recordRepository.findAll(spec, pageable);
        return PageResponse.of(page.map(AttendanceMapper::toResponse));
    }

    // ---------------------------------------------------------------- reports

    @Override
    @Transactional(readOnly = true)
    public AttendanceSummaryReport summary(AuthUser actor, LocalDate from, LocalDate to, AttendanceFilter filter,
                                           Pageable pageable) {
        PermissionScope scope = requireReportScope(actor);
        checkRange(from, to);
        Page<User> users = userRepository.findAll(reportUserSpec(actor, scope, filter), withPeopleOrder(pageable));
        Map<Long, Map<AttendanceStatus, Long>> perUser = countsPerUser(ids(users.getContent()), from, to);
        AttendanceCounts totals = AttendanceCounts.of(totalCounts(actor, scope, filter, from, to));
        Page<AttendanceSummaryReport.Row> rows = users.map(user -> new AttendanceSummaryReport.Row(
                AttendanceMapper.toPerson(user), AttendanceCounts.of(perUser.getOrDefault(user.getId(), Map.of()))));
        return new AttendanceSummaryReport(from, to, totals, PageResponse.of(rows));
    }

    @Override
    @Transactional(readOnly = true)
    public AttendanceMonthlyReport monthly(AuthUser actor, YearMonth month, AttendanceFilter filter, Pageable pageable) {
        PermissionScope scope = requireReportScope(actor);
        YearMonth forMonth = month != null ? month : YearMonth.from(today());
        Page<User> users = userRepository.findAll(reportUserSpec(actor, scope, filter), withPeopleOrder(pageable));
        Map<Long, List<AttendanceRecord>> records = users.isEmpty() ? Map.of()
                : recordRepository.findByUserIdInAndDateBetween(ids(users.getContent()), forMonth.atDay(1),
                        forMonth.atEndOfMonth()).stream()
                .collect(Collectors.groupingBy(r -> r.getUser().getId()));
        Page<AttendanceMonthlyReport.Row> rows = users.map(user -> monthlyRow(user, forMonth,
                records.getOrDefault(user.getId(), List.of())));
        return new AttendanceMonthlyReport(forMonth, forMonth.lengthOfMonth(), PageResponse.of(rows));
    }

    @Override
    @Transactional(readOnly = true)
    public ExportFile export(AuthUser actor, ReportKind report, ExportFormat format, LocalDate from, LocalDate to,
                             YearMonth month, AttendanceFilter filter) {
        PermissionScope scope = requireReportScope(actor);
        Pageable all = PageRequest.of(0, MAX_EXPORT_ROWS);
        String scopeLabel = scopeLabel(actor, scope, filter);
        ReportTable table = switch (report) {
            case SUMMARY -> summaryTable(summary(actor, from, to, filter, all), scopeLabel);
            case MONTHLY -> monthlyTable(monthly(actor, month, filter, all), scopeLabel);
            case ABSENTEES -> {
                checkRange(from, to);
                yield absenteesTable(records(actor, from, to, AttendanceStatus.ABSENT, filter,
                        PageRequest.of(0, MAX_EXPORT_ROWS, Sort.by(Sort.Order.desc("date"), Sort.Order.asc("user.fullName")))),
                        from, to, scopeLabel);
            }
        };
        String baseName = "attendance-" + report.name().toLowerCase(Locale.ROOT) + "-"
                + (report == ReportKind.MONTHLY ? String.valueOf(month != null ? month : YearMonth.from(today()))
                : from + "_" + to);
        return switch (format) {
            case CSV -> new ExportFile(TableExporter.csv(table), baseName + ".csv", "text/csv");
            case XLSX -> new ExportFile(TableExporter.xlsx(table), baseName + ".xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            case PDF -> new ExportFile(TableExporter.pdf(table), baseName + ".pdf", "application/pdf");
        };
    }

    // ---------------------------------------------------------------- rules

    /** Staff check themselves in; students are marked by staff. */
    private User loadSelfCheckInUser(AuthUser actor) {
        permissionService.requireScope(actor, PermissionModule.ATTENDANCE);
        User user = loadUser(actor.id());
        if (!canCheckIn(user)) {
            throw ApiException.forbidden("Only staff check in and out; your attendance is marked by your staff");
        }
        return user;
    }

    private static boolean canCheckIn(User user) {
        return user.getRole().getCategory() == RoleCategory.STAFF;
    }

    /** ATTENDANCE_MARK with a department or institution scope; a SELF scope cannot mark anyone but oneself. */
    private PermissionScope requireMarkScope(AuthUser actor) {
        permissionService.require(actor, Permission.ATTENDANCE_MARK);
        PermissionScope scope = permissionService.requireScope(actor, PermissionModule.ATTENDANCE);
        if (scope == PermissionScope.SELF) {
            throw ApiException.forbidden("You can only mark attendance of people in your department or institution");
        }
        return scope;
    }

    private PermissionScope requireReportScope(AuthUser actor) {
        permissionService.require(actor, Permission.ATTENDANCE_REPORT);
        return permissionService.requireScope(actor, PermissionModule.ATTENDANCE);
    }

    /** Department scope marks only its own department; institution scope must pick one. */
    private Long resolveMarkDepartment(AuthUser actor, PermissionScope scope, Long departmentId) {
        if (scope == PermissionScope.DEPARTMENT) {
            if (departmentId != null && !Objects.equals(departmentId, actor.departmentId())) {
                throw ApiException.forbidden("You can only mark attendance in your own department");
            }
            if (actor.departmentId() == null) {
                throw ApiException.badRequest("You do not belong to a department");
            }
            return actor.departmentId();
        }
        if (departmentId == null) {
            throw ApiException.badRequest("Choose a department");
        }
        if (!departmentRepository.existsById(departmentId)) {
            throw ApiException.notFound("Department not found");
        }
        return departmentId;
    }

    /** Scope + rank rule (which also rules out marking oneself) + active account. */
    private void checkMarkable(AuthUser actor, User user) {
        permissionService.checkUserInScope(actor, PermissionModule.ATTENDANCE, user);
        permissionService.checkOutranks(actor, user.getRole(),
                "You can only mark attendance of people with a role ranked below your own");
        if (!user.isActive()) {
            throw ApiException.badRequest(user.getFullName() + " is deactivated");
        }
    }

    private void checkMarkableDate(LocalDate date) {
        if (date.isAfter(today())) {
            throw ApiException.badRequest("Attendance cannot be marked for a future date");
        }
    }

    private static void checkRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw ApiException.badRequest("Choose a date range");
        }
        if (to.isBefore(from)) {
            throw ApiException.badRequest("To date cannot be before from date");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_RANGE_DAYS) {
            throw ApiException.badRequest("Choose a range of at most " + MAX_RANGE_DAYS + " days");
        }
    }

    private User loadVisibleUser(AuthUser actor, Long userId) {
        if (userId == null || Objects.equals(userId, actor.id())) {
            permissionService.requireScope(actor, PermissionModule.ATTENDANCE);
            return loadUser(actor.id());
        }
        User user = loadUser(userId);
        permissionService.checkUserInScope(actor, PermissionModule.ATTENDANCE, user);
        return user;
    }

    private User loadUser(Long id) {
        return userRepository.findDetailedById(id).orElseThrow(() -> ApiException.notFound("User not found"));
    }

    // ---------------------------------------------------------------- queries

    /** Active people of the department ranked below the marker. */
    private static Specification<User> markableSpec(AuthUser actor, Long departmentId, RoleCategory category) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));
            predicates.add(cb.equal(root.get("department").get("id"), departmentId));
            predicates.add(cb.greaterThan(root.get("role").get("level"), actor.roleLevel()));
            predicates.add(cb.notEqual(root.get("id"), actor.id()));
            if (category != null) {
                predicates.add(cb.equal(root.get("role").get("category"), category));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /** Active, non-system users inside the scope and filters. */
    private static Specification<User> reportUserSpec(AuthUser actor, PermissionScope scope, AttendanceFilter filter) {
        return (root, query, cb) -> cb.and(userPredicates(actor, scope, filter, true, root, cb).toArray(Predicate[]::new));
    }

    /** @param activeOnly leave out deactivated users (reports list people; record lists keep their history) */
    private static List<Predicate> userPredicates(AuthUser actor, PermissionScope scope, AttendanceFilter filter,
                                                  boolean activeOnly, Path<User> user, CriteriaBuilder cb) {
        List<Predicate> predicates = new ArrayList<>();
        if (activeOnly) {
            predicates.add(cb.isTrue(user.get("active")));
        }
        predicates.add(cb.isFalse(user.get("role").get("system")));
        switch (scope) {
            case ALL, NONE -> {
            }
            case DEPARTMENT -> predicates.add(cb.or(
                    cb.equal(user.get("department").get("id"), actor.departmentId()),
                    cb.equal(user.get("id"), actor.id())));
            case SELF -> predicates.add(cb.equal(user.get("id"), actor.id()));
        }
        if (filter.departmentId() != null) {
            predicates.add(cb.equal(user.get("department").get("id"), filter.departmentId()));
        }
        if (filter.roleId() != null) {
            predicates.add(cb.equal(user.get("role").get("id"), filter.roleId()));
        }
        if (filter.category() != null) {
            predicates.add(cb.equal(user.get("role").get("category"), filter.category()));
        }
        if (filter.userId() != null) {
            predicates.add(cb.equal(user.get("id"), filter.userId()));
        }
        if (StringUtils.hasText(filter.search())) {
            String like = "%" + filter.search().trim().toLowerCase(Locale.ROOT) + "%";
            predicates.add(cb.like(cb.lower(user.get("fullName")), like));
        }
        return predicates;
    }

    /** Records keep showing for inactive users, so this does not require the user to be active. */
    private static Specification<AttendanceRecord> recordSpec(AuthUser actor, PermissionScope scope, LocalDate from,
                                                              LocalDate to, AttendanceStatus status,
                                                              AttendanceFilter filter) {
        return (root, query, cb) -> {
            Path<User> user = root.get("user");
            List<Predicate> predicates = userPredicates(actor, scope, filter, false, user, cb);
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("date"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("date"), to));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private Map<Long, Map<AttendanceStatus, Long>> countsPerUser(Collection<Long> userIds, LocalDate from, LocalDate to) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> query = cb.createTupleQuery();
        Root<AttendanceRecord> root = query.from(AttendanceRecord.class);
        Path<Long> userId = root.get("user").get("id");
        query.select(cb.tuple(userId, root.get("status"), cb.count(root)))
                .where(userId.in(userIds), cb.between(root.get("date"), from, to))
                .groupBy(userId, root.get("status"));
        Map<Long, Map<AttendanceStatus, Long>> result = new HashMap<>();
        for (Tuple row : entityManager.createQuery(query).getResultList()) {
            result.computeIfAbsent(row.get(0, Long.class), id -> new EnumMap<>(AttendanceStatus.class))
                    .put(row.get(1, AttendanceStatus.class), row.get(2, Long.class));
        }
        return result;
    }

    private Map<AttendanceStatus, Long> totalCounts(AuthUser actor, PermissionScope scope, AttendanceFilter filter,
                                                    LocalDate from, LocalDate to) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> query = cb.createTupleQuery();
        Root<AttendanceRecord> root = query.from(AttendanceRecord.class);
        Join<AttendanceRecord, User> user = root.join("user");
        List<Predicate> predicates = userPredicates(actor, scope, filter, true, user, cb);
        predicates.add(cb.between(root.get("date"), from, to));
        query.select(cb.tuple(root.get("status"), cb.count(root)))
                .where(predicates.toArray(Predicate[]::new))
                .groupBy(root.get("status"));
        Map<AttendanceStatus, Long> counts = new EnumMap<>(AttendanceStatus.class);
        for (Tuple row : entityManager.createQuery(query).getResultList()) {
            counts.put(row.get(0, AttendanceStatus.class), row.get(1, Long.class));
        }
        return counts;
    }

    private static AttendanceMonthlyReport.Row monthlyRow(User user, YearMonth month, List<AttendanceRecord> records) {
        List<AttendanceStatus> days = new ArrayList<>(Collections.nCopies(month.lengthOfMonth(), null));
        Map<AttendanceStatus, Long> counts = new EnumMap<>(AttendanceStatus.class);
        for (AttendanceRecord record : records) {
            days.set(record.getDate().getDayOfMonth() - 1, record.getStatus());
            counts.merge(record.getStatus(), 1L, Long::sum);
        }
        return new AttendanceMonthlyReport.Row(AttendanceMapper.toPerson(user), days, AttendanceCounts.of(counts));
    }

    // ---------------------------------------------------------------- export tables

    private static ReportTable summaryTable(AttendanceSummaryReport report, String scopeLabel) {
        List<String> headers = List.of("Name", "Role", "Department", "Present", "Late", "Absent", "On leave",
                "Recorded days", "Attendance %");
        List<List<String>> rows = new ArrayList<>();
        for (AttendanceSummaryReport.Row row : report.rows().content()) {
            rows.add(countRow(row.user(), row.counts()));
        }
        AttendanceCounts totals = report.totals();
        return new ReportTable("Attendance summary",
                scopeLabel + " · " + DATE_FORMAT.format(report.from()) + " – " + DATE_FORMAT.format(report.to())
                        + " · Overall " + percent(totals.percentage()) + " (" + totals.present() + " present, "
                        + totals.late() + " late, " + totals.absent() + " absent, " + totals.onLeave() + " on leave)",
                headers, rows);
    }

    private static ReportTable monthlyTable(AttendanceMonthlyReport report, String scopeLabel) {
        List<String> headers = new ArrayList<>(List.of("Name", "Role", "Department"));
        for (int day = 1; day <= report.days(); day++) {
            headers.add(String.valueOf(day));
        }
        headers.addAll(List.of("P", "L", "A", "LV", "%"));
        List<List<String>> rows = new ArrayList<>();
        for (AttendanceMonthlyReport.Row row : report.rows().content()) {
            List<String> values = new ArrayList<>(List.of(row.user().fullName(), row.user().roleName(),
                    Objects.requireNonNullElse(row.user().departmentName(), "")));
            for (AttendanceStatus status : row.days()) {
                values.add(status == null ? "" : status.getCode());
            }
            AttendanceCounts counts = row.counts();
            values.addAll(List.of(String.valueOf(counts.present()), String.valueOf(counts.late()),
                    String.valueOf(counts.absent()), String.valueOf(counts.onLeave()), percent(counts.percentage())));
            rows.add(values);
        }
        return new ReportTable("Monthly attendance", scopeLabel + " · " + MONTH_FORMAT.format(report.month())
                + " · P present, L late, A absent, LV on leave", headers, rows);
    }

    private ReportTable absenteesTable(PageResponse<AttendanceRecordResponse> records, LocalDate from, LocalDate to,
                                       String scopeLabel) {
        List<String> headers = List.of("Date", "Name", "Role", "Department", "Marked by", "Remark");
        List<List<String>> rows = new ArrayList<>();
        for (AttendanceRecordResponse record : records.content()) {
            rows.add(List.of(DATE_FORMAT.format(record.date()), record.user().fullName(), record.user().roleName(),
                    Objects.requireNonNullElse(record.user().departmentName(), ""),
                    Objects.requireNonNullElse(record.markedByName(), ""),
                    Objects.requireNonNullElse(record.remark(), "")));
        }
        return new ReportTable("Absentees", scopeLabel + " · " + DATE_FORMAT.format(from) + " – "
                + DATE_FORMAT.format(to) + " · " + records.totalElements() + " absence(s)", headers, rows);
    }

    private static List<String> countRow(AttendanceRecordResponse.Person user, AttendanceCounts counts) {
        return List.of(user.fullName(), user.roleName(), Objects.requireNonNullElse(user.departmentName(), ""),
                String.valueOf(counts.present()), String.valueOf(counts.late()), String.valueOf(counts.absent()),
                String.valueOf(counts.onLeave()), String.valueOf(counts.recorded()), percent(counts.percentage()));
    }

    private static String percent(BigDecimal value) {
        return value == null ? "—" : value.toPlainString() + "%";
    }

    private String scopeLabel(AuthUser actor, PermissionScope scope, AttendanceFilter filter) {
        Long departmentId = filter.departmentId() != null ? filter.departmentId()
                : scope == PermissionScope.DEPARTMENT ? actor.departmentId() : null;
        if (scope == PermissionScope.SELF) {
            return actor.fullName();
        }
        return departmentId == null ? "All departments"
                : departmentRepository.findById(departmentId).map(Department::getName).orElse("Department");
    }

    // ---------------------------------------------------------------- helpers

    private AttendanceTodayResponse todayResponse(User user, LocalDate today, AttendanceRecord record) {
        return new AttendanceTodayResponse(today, record == null ? null : AttendanceMapper.toResponse(record, user),
                canCheckIn(user), properties.attendance().lateAfter(), zone().getId());
    }

    private static AttendanceRecord newRecord(User user, LocalDate date) {
        AttendanceRecord record = new AttendanceRecord();
        record.setUser(user);
        record.setDate(date);
        return record;
    }

    private static Pageable withPeopleOrder(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), PEOPLE_ORDER);
    }

    private static List<Long> ids(List<User> users) {
        return users.stream().map(User::getId).toList();
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(zone()));
    }

    private ZoneId zone() {
        return properties.attendance().zone();
    }
}
