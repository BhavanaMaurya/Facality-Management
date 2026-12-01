package com.checkats.service.impl;

import com.checkats.dto.request.LeaveApplyRequest;
import com.checkats.dto.request.LeaveDecisionRequest;
import com.checkats.dto.response.LeaveBalanceResponse;
import com.checkats.dto.response.LeaveLedgerResponse;
import com.checkats.dto.response.LeaveRequestResponse;
import com.checkats.dto.response.PageResponse;
import com.checkats.entity.LeaveBalance;
import com.checkats.entity.LeaveRequest;
import com.checkats.entity.LeaveType;
import com.checkats.entity.Role;
import com.checkats.entity.User;
import com.checkats.entity.enums.LeaveStatus;
import com.checkats.entity.enums.NotificationType;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.PermissionModule;
import com.checkats.entity.enums.PermissionScope;
import com.checkats.exception.ApiException;
import com.checkats.mapper.LeaveMapper;
import com.checkats.repository.LeaveBalanceRepository;
import com.checkats.repository.LeaveRequestRepository;
import com.checkats.repository.LeaveTypeRepository;
import com.checkats.repository.RoleRepository;
import com.checkats.repository.UserRepository;
import com.checkats.security.AuthUser;
import com.checkats.service.AttendanceService;
import com.checkats.service.FileStorageService;
import com.checkats.service.LeaveService;
import com.checkats.service.NotificationService;
import com.checkats.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class LeaveServiceImpl implements LeaveService {

    private static final BigDecimal HALF_DAY = new BigDecimal("0.5");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final String MY_LEAVE_LINK = "/leave";
    private static final String REQUESTS_LINK = "/leave/requests";

    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PermissionService permissionService;
    private final NotificationService notificationService;
    private final FileStorageService fileStorageService;
    private final AttendanceService attendanceService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<LeaveRequestResponse> list(AuthUser actor, LeaveStatus status, Long leaveTypeId, Long departmentId,
                                                   Long userId, Integer year, String search, Pageable pageable) {
        List<Specification<LeaveRequest>> filters = new ArrayList<>();
        switch (permissionService.requireScope(actor, PermissionModule.LEAVE)) {
            case ALL, NONE -> {
            }
            case DEPARTMENT -> filters.add((root, query, cb) -> cb.or(
                    cb.equal(root.get("user").get("department").get("id"), actor.departmentId()),
                    cb.equal(root.get("user").get("id"), actor.id())));
            case SELF -> filters.add((root, query, cb) -> cb.equal(root.get("user").get("id"), actor.id()));
        }
        if (status != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (leaveTypeId != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("leaveType").get("id"), leaveTypeId));
        }
        if (departmentId != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("user").get("department").get("id"), departmentId));
        }
        if (userId != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("user").get("id"), userId));
        }
        if (year != null) {
            filters.add((root, query, cb) -> cb.between(root.get("fromDate"),
                    LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31)));
        }
        if (StringUtils.hasText(search)) {
            String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
            filters.add((root, query, cb) -> cb.like(cb.lower(root.get("user").get("fullName")), like));
        }
        return toPage(actor, leaveRequestRepository.findAll(Specification.allOf(filters), pageable));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<LeaveRequestResponse> pendingApprovals(AuthUser actor, Pageable pageable) {
        permissionService.require(actor, Permission.LEAVE_APPROVE);
        PermissionScope scope = permissionService.requireScope(actor, PermissionModule.LEAVE);
        if (scope == PermissionScope.SELF) {
            return new PageResponse<>(List.of(), pageable.getPageNumber(), pageable.getPageSize(), 0, 0);
        }
        List<Specification<LeaveRequest>> filters = new ArrayList<>();
        filters.add((root, query, cb) -> cb.equal(root.get("status"), LeaveStatus.PENDING));
        filters.add((root, query, cb) -> cb.notEqual(root.get("user").get("id"), actor.id()));
        filters.add((root, query, cb) -> cb.greaterThan(root.get("user").get("role").get("level"), actor.roleLevel()));
        if (scope == PermissionScope.DEPARTMENT) {
            filters.add((root, query, cb) -> cb.equal(root.get("user").get("department").get("id"), actor.departmentId()));
        }
        return toPage(actor, leaveRequestRepository.findAll(Specification.allOf(filters), pageable));
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveRequestResponse get(AuthUser actor, Long id) {
        return toResponse(actor, loadVisible(actor, id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveBalanceResponse> balances(AuthUser actor, Long userId, Integer year) {
        User user = loadBalanceOwner(actor, userId);
        LocalDate today = LocalDate.now();
        int forYear = year != null ? year : today.getYear();
        int monthsSoFar = LeaveAccrual.monthsSoFar(forYear, today);
        boolean canTakeLeave = !user.getRole().isSystem();
        Map<Long, Map<Integer, BigDecimal>> usedByType = usedByTypeAndYear(user.getId());

        List<LeaveBalanceResponse> balances = new ArrayList<>();
        for (LeaveType type : leaveTypeRepository.findAll(Sort.by("name"))) {
            Map<Integer, BigDecimal> usedByYear = usedByType.getOrDefault(type.getId(), Map.of());
            BigDecimal usedDays = usedByYear.getOrDefault(forYear, BigDecimal.ZERO);
            BigDecimal pending = pendingDays(user.getId(), type.getId(), forYear);
            boolean takeable = type.isActive() && canTakeLeave
                    && (!type.isPaid() || type.monthlyCreditFor(user.getRole()).signum() > 0);
            // Types the user cannot take are hidden unless they were already used this year.
            if (!takeable && usedDays.signum() == 0 && pending.signum() == 0) {
                continue;
            }
            if (!type.isPaid()) {
                balances.add(new LeaveBalanceResponse(type.getId(), type.getCode(), type.getName(), false, forYear,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, usedDays, pending, null,
                        true, false));
                continue;
            }
            BigDecimal perMonth = type.monthlyCreditFor(user.getRole());
            BigDecimal quota = LeaveAccrual.credited(perMonth, user.getJoiningDate(), forYear, 12);
            BigDecimal credited = LeaveAccrual.credited(perMonth, user.getJoiningDate(), forYear, monthsSoFar);
            BigDecimal carried = carriedInto(user, type, forYear, usedByYear);
            BigDecimal available = carried.add(credited).subtract(usedDays).subtract(pending).max(BigDecimal.ZERO);
            balances.add(new LeaveBalanceResponse(type.getId(), type.getCode(), type.getName(), true, forYear,
                    perMonth, carried, quota, credited, usedDays, pending, available, false, type.isUseBeforeUnpaid()));
        }
        return balances;
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveLedgerResponse ledger(AuthUser actor, Long userId, Long leaveTypeId, Integer year) {
        User user = loadBalanceOwner(actor, userId);
        LeaveType type = leaveTypeRepository.findById(leaveTypeId)
                .orElseThrow(() -> ApiException.notFound("Leave type not found"));
        int forYear = year != null ? year : LocalDate.now().getYear();
        BigDecimal perMonth = type.isPaid() ? type.monthlyCreditFor(user.getRole()) : BigDecimal.ZERO;
        BigDecimal carried = type.isPaid()
                ? carriedInto(user, type, forYear, usedByTypeAndYear(user.getId()).getOrDefault(type.getId(), Map.of()))
                : BigDecimal.ZERO;

        BigDecimal[] taken = zeros();
        BigDecimal[] pending = zeros();
        for (LeaveRequest leave : leaveRequestRepository.findForLedger(user.getId(), type.getId(),
                Set.of(LeaveStatus.APPROVED, LeaveStatus.PENDING), LocalDate.of(forYear, 1, 1),
                LocalDate.of(forYear + 1, 1, 1))) {
            BigDecimal[] target = leave.getStatus() == LeaveStatus.APPROVED ? taken : pending;
            BigDecimal perDay = leave.isHalfDay() ? HALF_DAY : BigDecimal.ONE;
            for (LocalDate day = leave.getFromDate(); !day.isAfter(leave.getToDate()); day = day.plusDays(1)) {
                target[day.getMonthValue() - 1] = target[day.getMonthValue() - 1].add(perDay);
            }
        }
        List<LeaveLedgerResponse.Month> months = new ArrayList<>();
        BigDecimal balance = carried;
        for (int month = 1; month <= 12; month++) {
            BigDecimal credited = perMonth.multiply(BigDecimal.valueOf(
                    LeaveAccrual.creditedMonths(user.getJoiningDate(), forYear, month)
                            - LeaveAccrual.creditedMonths(user.getJoiningDate(), forYear, month - 1)));
            balance = balance.add(credited).subtract(taken[month - 1]).subtract(pending[month - 1]);
            months.add(new LeaveLedgerResponse.Month(month, credited, taken[month - 1], pending[month - 1],
                    type.isPaid() ? balance : null));
        }
        return new LeaveLedgerResponse(user.getId(), type.getId(), type.getCode(), type.getName(), type.isPaid(),
                forYear, perMonth, carried, months);
    }

    @Override
    public LeaveRequestResponse apply(AuthUser actor, LeaveApplyRequest request, MultipartFile attachment) {
        permissionService.require(actor, Permission.LEAVE_APPLY);
        permissionService.requireScope(actor, PermissionModule.LEAVE);
        User applicant = loadUser(actor.id());
        LeaveType type = leaveTypeRepository.findById(request.leaveTypeId())
                .orElseThrow(() -> ApiException.notFound("Leave type not found"));
        if (!type.isActive()) {
            throw ApiException.badRequest(type.getName() + " is no longer available");
        }
        if (applicant.getRole().isSystem()
                || (type.isPaid() && type.monthlyCreditFor(applicant.getRole()).signum() <= 0)) {
            throw ApiException.badRequest("Your role cannot take " + type.getName());
        }

        BigDecimal days = countDays(request.fromDate(), request.toDate(), request.halfDay());
        if (leaveRequestRepository.existsOverlapping(applicant.getId(), Set.of(LeaveStatus.PENDING, LeaveStatus.APPROVED),
                request.fromDate(), request.toDate())) {
            throw ApiException.conflict("You already have leave on some of these days");
        }
        List<User> approvers = approversFor(applicant);
        if (approvers.isEmpty()) {
            throw ApiException.badRequest("Nobody can approve your leave yet. Please contact your administrator.");
        }
        // Paid leave must fit in what is available by the leave's last month. Unpaid leave needs no balance, but the
        // paid types marked "use before unpaid" must be used up first.
        Map<Long, Map<Integer, BigDecimal>> usedByType = usedByTypeAndYear(applicant.getId());
        if (type.isPaid()) {
            BigDecimal available = availableBy(applicant, type, request.toDate(), usedByType);
            if (days.compareTo(available) > 0) {
                BigDecimal left = available.max(BigDecimal.ZERO);
                throw ApiException.badRequest("Only " + format(left) + " day(s) of " + type.getName()
                        + " available by " + MONTH_FORMAT.format(request.toDate()) + ". "
                        + (left.signum() > 0 ? "Apply for those first, then the rest as unpaid leave (Loss of pay)."
                        : "Apply as unpaid leave (Loss of pay) instead."));
            }
        } else {
            List<String> unused = new ArrayList<>();
            for (LeaveType paid : leaveTypeRepository.findAll(Sort.by("name"))) {
                if (paid.isActive() && paid.isPaid() && paid.isUseBeforeUnpaid()
                        && paid.monthlyCreditFor(applicant.getRole()).signum() > 0) {
                    BigDecimal available = availableBy(applicant, paid, request.toDate(), usedByType);
                    if (available.signum() > 0) {
                        unused.add(format(available) + " day(s) of " + paid.getName());
                    }
                }
            }
            if (!unused.isEmpty()) {
                throw ApiException.badRequest("You still have " + String.join(" and ", unused) + " by "
                        + MONTH_FORMAT.format(request.toDate()) + ". Use them first; " + type.getName()
                        + " is for when they run out.");
            }
        }

        LeaveRequest leave = new LeaveRequest();
        leave.setUser(applicant);
        leave.setLeaveType(type);
        leave.setFromDate(request.fromDate());
        leave.setToDate(request.toDate());
        leave.setHalfDay(request.halfDay());
        leave.setDays(days);
        leave.setReason(request.reason().trim());
        leave.setStatus(LeaveStatus.PENDING);
        if (attachment != null && !attachment.isEmpty()) {
            FileStorageService.StoredFile stored = fileStorageService.storeDocument(attachment);
            leave.setAttachmentPath(stored.storedName());
            leave.setAttachmentName(StringUtils.cleanPath(Objects.requireNonNullElse(attachment.getOriginalFilename(),
                    stored.storedName())));
            leave.setAttachmentContentType(stored.contentType());
        }
        leaveRequestRepository.save(leave);

        notificationService.notify(approvers.stream().map(User::getId).toList(), NotificationType.LEAVE_SUBMITTED,
                "New leave request",
                applicant.getFullName() + " applied for " + format(days) + " day(s) of " + type.getName()
                        + " (" + describeDates(leave) + ").",
                REQUESTS_LINK);
        return toResponse(actor, leave);
    }

    @Override
    public LeaveRequestResponse cancel(AuthUser actor, Long id) {
        LeaveRequest leave = loadDetailed(id);
        if (!Objects.equals(leave.getUser().getId(), actor.id())) {
            throw ApiException.forbidden("You can only cancel your own leave");
        }
        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw ApiException.badRequest("Only pending leave can be cancelled");
        }
        leave.setStatus(LeaveStatus.CANCELLED);
        notificationService.notify(approversFor(leave.getUser()).stream().map(User::getId).toList(),
                NotificationType.LEAVE_CANCELLED, "Leave request withdrawn",
                leave.getUser().getFullName() + " cancelled their " + leave.getLeaveType().getName()
                        + " request (" + describeDates(leave) + ").",
                REQUESTS_LINK);
        return toResponse(actor, leave);
    }

    @Override
    public LeaveRequestResponse approve(AuthUser actor, Long id, LeaveDecisionRequest request) {
        LeaveRequest leave = loadDecidable(actor, id);
        User applicant = leave.getUser();
        LeaveType type = leave.getLeaveType();
        int year = leave.getFromDate().getYear();

        LeaveBalance balance = leaveBalanceRepository
                .findForUpdateByUserIdAndLeaveTypeIdAndYear(applicant.getId(), type.getId(), year)
                .orElseGet(() -> {
                    LeaveBalance created = new LeaveBalance();
                    created.setUserId(applicant.getId());
                    created.setLeaveTypeId(type.getId());
                    created.setYear(year);
                    return created;
                });
        if (type.isPaid()) {
            Map<Integer, BigDecimal> usedByYear = usedByTypeAndYear(applicant.getId()).getOrDefault(type.getId(), Map.of());
            BigDecimal remaining = carriedInto(applicant, type, year, usedByYear)
                    .add(creditedBy(applicant, type, leave.getToDate())).subtract(balance.getUsed());
            if (leave.getDays().compareTo(remaining) > 0) {
                throw ApiException.badRequest(applicant.getFullName() + " has only "
                        + format(remaining.max(BigDecimal.ZERO)) + " day(s) of " + type.getName() + " available by "
                        + MONTH_FORMAT.format(leave.getToDate()));
            }
        }
        // Unpaid days are counted too; payroll (Phase 7) deducts them.
        balance.setUsed(balance.getUsed().add(leave.getDays()));
        leaveBalanceRepository.save(balance);

        decide(actor, leave, LeaveStatus.APPROVED, request.remark());
        attendanceService.recordApprovedLeave(leave);
        notificationService.notify(List.of(applicant.getId()), NotificationType.LEAVE_APPROVED, "Leave approved",
                "Your " + type.getName() + " (" + describeDates(leave) + ") was approved by "
                        + leave.getDecidedBy().getFullName() + ".",
                MY_LEAVE_LINK);
        return toResponse(actor, leave);
    }

    @Override
    public LeaveRequestResponse reject(AuthUser actor, Long id, LeaveDecisionRequest request) {
        if (!StringUtils.hasText(request.remark())) {
            throw ApiException.badRequest("Please give a reason for rejecting");
        }
        LeaveRequest leave = loadDecidable(actor, id);
        decide(actor, leave, LeaveStatus.REJECTED, request.remark());
        notificationService.notify(List.of(leave.getUser().getId()), NotificationType.LEAVE_REJECTED, "Leave rejected",
                "Your " + leave.getLeaveType().getName() + " (" + describeDates(leave) + ") was rejected by "
                        + leave.getDecidedBy().getFullName() + ": " + leave.getDecisionRemark(),
                MY_LEAVE_LINK);
        return toResponse(actor, leave);
    }

    @Override
    @Transactional(readOnly = true)
    public Attachment attachment(AuthUser actor, Long id) {
        LeaveRequest leave = loadVisible(actor, id);
        if (leave.getAttachmentPath() == null) {
            throw ApiException.notFound("This leave request has no attachment");
        }
        return new Attachment(fileStorageService.load(leave.getAttachmentPath()), leave.getAttachmentName(),
                leave.getAttachmentContentType());
    }

    /**
     * Who is asked to decide: approvers of the applicant's department when there are any (Student → Teacher/HOD,
     * Teacher → HOD), otherwise institution-wide approvers (HOD → Admin). Anyone eligible may still decide.
     */
    List<User> approversFor(User applicant) {
        List<Long> departmentRoleIds = new ArrayList<>();
        List<Long> institutionRoleIds = new ArrayList<>();
        for (Role role : roleRepository.findByLevelLessThan(applicant.getRole().getLevel())) {
            Set<Permission> permissions = permissionService.permissionsOf(role);
            if (!permissions.contains(Permission.LEAVE_APPROVE)) {
                continue;
            }
            switch (permissionService.highestScope(permissions, PermissionModule.LEAVE)) {
                case ALL -> institutionRoleIds.add(role.getId());
                case DEPARTMENT -> departmentRoleIds.add(role.getId());
                case SELF, NONE -> {
                }
            }
        }
        List<User> approvers = new ArrayList<>();
        if (applicant.getDepartment() != null && !departmentRoleIds.isEmpty()) {
            approvers.addAll(userRepository.findByActiveTrueAndRoleIdInAndDepartmentId(departmentRoleIds,
                    applicant.getDepartment().getId()));
        }
        if (approvers.isEmpty() && !institutionRoleIds.isEmpty()) {
            approvers.addAll(userRepository.findByActiveTrueAndRoleIdIn(institutionRoleIds));
        }
        approvers.removeIf(user -> Objects.equals(user.getId(), applicant.getId()));
        return approvers;
    }

    /** Calendar days from and to inclusive; a half day counts 0.5. */
    static BigDecimal countDays(LocalDate from, LocalDate to, boolean halfDay) {
        if (to.isBefore(from)) {
            throw ApiException.badRequest("To date cannot be before from date");
        }
        if (from.getYear() != to.getYear()) {
            throw ApiException.badRequest("Leave cannot span two calendar years. Apply for each year separately.");
        }
        if (from.getYear() < LocalDate.now().getYear()) {
            throw ApiException.badRequest("Leave cannot be applied for a past year");
        }
        if (halfDay) {
            if (!from.equals(to)) {
                throw ApiException.badRequest("Half day is only allowed for a single day");
            }
            return HALF_DAY;
        }
        return BigDecimal.valueOf(ChronoUnit.DAYS.between(from, to) + 1);
    }

    private void decide(AuthUser actor, LeaveRequest leave, LeaveStatus status, String remark) {
        leave.setStatus(status);
        leave.setDecidedBy(loadUser(actor.id()));
        leave.setDecidedAt(Instant.now());
        leave.setDecisionRemark(StringUtils.hasText(remark) ? remark.trim() : null);
    }

    /** LEAVE_APPROVE + leave scope covering the applicant + rank rule (which also excludes the caller's own leave). */
    private LeaveRequest loadDecidable(AuthUser actor, Long id) {
        permissionService.require(actor, Permission.LEAVE_APPROVE);
        LeaveRequest leave = loadDetailed(id);
        permissionService.checkUserInScope(actor, PermissionModule.LEAVE, leave.getUser());
        permissionService.checkOutranks(actor, leave.getUser().getRole(),
                "You can only decide leave of users with a role ranked below your own");
        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw ApiException.badRequest("This leave request is already " + leave.getStatus().name().toLowerCase(Locale.ROOT));
        }
        return leave;
    }

    private LeaveRequest loadVisible(AuthUser actor, Long id) {
        LeaveRequest leave = loadDetailed(id);
        permissionService.checkUserInScope(actor, PermissionModule.LEAVE, leave.getUser());
        return leave;
    }

    private LeaveRequest loadDetailed(Long id) {
        return leaveRequestRepository.findDetailedById(id)
                .orElseThrow(() -> ApiException.notFound("Leave request not found"));
    }

    private User loadUser(Long id) {
        return userRepository.findDetailedById(id)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    /** Paid days of the type credited to the user by the end of the date's month. */
    private static BigDecimal creditedBy(User user, LeaveType type, LocalDate date) {
        return LeaveAccrual.credited(type.monthlyCreditFor(user.getRole()), user.getJoiningDate(), date.getYear(),
                date.getMonthValue());
    }

    /** Carried in + credited by the date's month − used − pending, for one paid type in the date's year. */
    private BigDecimal availableBy(User user, LeaveType type, LocalDate date, Map<Long, Map<Integer, BigDecimal>> usedByType) {
        int year = date.getYear();
        Map<Integer, BigDecimal> usedByYear = usedByType.getOrDefault(type.getId(), Map.of());
        return carriedInto(user, type, year, usedByYear)
                .add(creditedBy(user, type, date))
                .subtract(usedByYear.getOrDefault(year, BigDecimal.ZERO))
                .subtract(pendingDays(user.getId(), type.getId(), year));
    }

    /** Unused days of a paid type carried into the year, counted from the later of joining and the type's creation. */
    private static BigDecimal carriedInto(User user, LeaveType type, int year, Map<Integer, BigDecimal> usedByYear) {
        int firstYear = type.getCreatedAt() != null
                ? type.getCreatedAt().atZone(ZoneOffset.UTC).getYear()
                : user.getJoiningDate().getYear();
        return LeaveAccrual.carriedInto(type.monthlyCreditFor(user.getRole()), type.getCarryForwardMax(),
                user.getJoiningDate(), firstYear, year, usedByYear);
    }

    /** Approved days by leave type and year. */
    private Map<Long, Map<Integer, BigDecimal>> usedByTypeAndYear(Long userId) {
        Map<Long, Map<Integer, BigDecimal>> used = new HashMap<>();
        for (LeaveBalance balance : leaveBalanceRepository.findByUserId(userId)) {
            used.computeIfAbsent(balance.getLeaveTypeId(), id -> new HashMap<>()).put(balance.getYear(), balance.getUsed());
        }
        return used;
    }

    /** The caller, or another user inside the caller's leave scope. */
    private User loadBalanceOwner(AuthUser actor, Long userId) {
        if (userId == null || Objects.equals(userId, actor.id())) {
            permissionService.requireScope(actor, PermissionModule.LEAVE);
            return loadUser(actor.id());
        }
        User user = loadUser(userId);
        permissionService.checkUserInScope(actor, PermissionModule.LEAVE, user);
        return user;
    }

    private static BigDecimal[] zeros() {
        BigDecimal[] values = new BigDecimal[12];
        Arrays.fill(values, BigDecimal.ZERO);
        return values;
    }

    private BigDecimal pendingDays(Long userId, Long leaveTypeId, int year) {
        return leaveRequestRepository.sumDays(userId, leaveTypeId, LeaveStatus.PENDING,
                LocalDate.of(year, 1, 1), LocalDate.of(year + 1, 1, 1));
    }

    private PageResponse<LeaveRequestResponse> toPage(AuthUser actor, Page<LeaveRequest> page) {
        return PageResponse.of(page.map(leave -> toResponse(actor, leave)));
    }

    private LeaveRequestResponse toResponse(AuthUser actor, LeaveRequest leave) {
        return LeaveMapper.toResponse(leave, canDecide(actor, leave), canCancel(actor, leave));
    }

    private boolean canDecide(AuthUser actor, LeaveRequest leave) {
        User applicant = leave.getUser();
        if (leave.getStatus() != LeaveStatus.PENDING || !actor.has(Permission.LEAVE_APPROVE)
                || Objects.equals(applicant.getId(), actor.id())
                || actor.roleLevel() >= applicant.getRole().getLevel()) {
            return false;
        }
        return switch (permissionService.effectiveScope(actor, PermissionModule.LEAVE)) {
            case ALL -> true;
            case DEPARTMENT -> applicant.getDepartment() != null
                    && Objects.equals(applicant.getDepartment().getId(), actor.departmentId());
            case SELF, NONE -> false;
        };
    }

    private static boolean canCancel(AuthUser actor, LeaveRequest leave) {
        return leave.getStatus() == LeaveStatus.PENDING && Objects.equals(leave.getUser().getId(), actor.id());
    }

    private static String describeDates(LeaveRequest leave) {
        if (leave.getFromDate().equals(leave.getToDate())) {
            return DATE_FORMAT.format(leave.getFromDate()) + (leave.isHalfDay() ? ", half day" : "");
        }
        return DATE_FORMAT.format(leave.getFromDate()) + " – " + DATE_FORMAT.format(leave.getToDate());
    }

    private static String format(BigDecimal days) {
        return days.stripTrailingZeros().toPlainString();
    }
}
