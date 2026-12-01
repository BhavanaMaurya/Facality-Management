package com.checkats.service.impl;

import com.checkats.dto.request.LeaveApplyRequest;
import com.checkats.dto.request.LeaveDecisionRequest;
import com.checkats.entity.Department;
import com.checkats.entity.LeaveBalance;
import com.checkats.entity.LeaveRequest;
import com.checkats.entity.LeaveType;
import com.checkats.entity.Role;
import com.checkats.entity.RolePermission;
import com.checkats.entity.User;
import com.checkats.entity.enums.LeaveStatus;
import com.checkats.entity.enums.NotificationType;
import com.checkats.entity.enums.Permission;
import com.checkats.exception.ApiException;
import com.checkats.repository.LeaveBalanceRepository;
import com.checkats.repository.LeaveRequestRepository;
import com.checkats.repository.LeaveTypeRepository;
import com.checkats.repository.PermissionDefRepository;
import com.checkats.repository.RolePermissionRepository;
import com.checkats.repository.RoleRepository;
import com.checkats.repository.UserRepository;
import com.checkats.security.AuthUser;
import com.checkats.service.AttendanceService;
import com.checkats.service.FileStorageService;
import com.checkats.service.NotificationService;
import com.checkats.service.PermissionService;
import com.checkats.service.TestCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.checkats.service.TestCatalog.actor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LeaveServiceImplTest {

    private static final int YEAR = LocalDate.now().getYear();

    private final Role adminRole = role(1L, 1, true);
    private final Role hodRole = role(2L, 2, false);
    private final Role teacherRole = role(3L, 3, false);
    private final Role studentRole = role(4L, 4, false);

    private final User admin = user(1L, adminRole, null);
    private final User hod = user(2L, hodRole, 10L);
    private final User teacher = user(3L, teacherRole, 10L);
    private final User student = user(4L, studentRole, 10L);

    private final LeaveType casual = new LeaveType();
    private final LeaveType lossOfPay = new LeaveType();

    private LeaveRequestRepository leaveRequestRepository;
    private LeaveBalanceRepository leaveBalanceRepository;
    private UserRepository userRepository;
    private NotificationService notificationService;
    private AttendanceService attendanceService;
    private LeaveServiceImpl leaveService;

    @BeforeEach
    void setUp() {
        PermissionDefRepository defRepository = mock(PermissionDefRepository.class);
        when(defRepository.findAll(any(Sort.class))).thenReturn(TestCatalog.definitions());
        RolePermissionRepository rolePermissionRepository = mock(RolePermissionRepository.class);
        // Seeded leave permissions (FRD 5.3).
        grant(rolePermissionRepository, hodRole, Permission.LEAVE_DEPARTMENT, Permission.LEAVE_SELF,
                Permission.LEAVE_APPLY, Permission.LEAVE_APPROVE);
        grant(rolePermissionRepository, teacherRole, Permission.LEAVE_DEPARTMENT, Permission.LEAVE_SELF,
                Permission.LEAVE_APPLY, Permission.LEAVE_APPROVE);
        grant(rolePermissionRepository, studentRole, Permission.LEAVE_SELF, Permission.LEAVE_APPLY);
        PermissionService permissionService = new PermissionServiceImpl(defRepository, rolePermissionRepository);

        RoleRepository roleRepository = mock(RoleRepository.class);
        List<Role> roles = List.of(adminRole, hodRole, teacherRole, studentRole);
        when(roleRepository.findByLevelLessThan(anyInt())).thenAnswer(inv -> roles.stream()
                .filter(r -> r.getLevel() < (int) inv.getArgument(0)).toList());

        userRepository = mock(UserRepository.class);
        for (User u : List.of(admin, hod, teacher, student)) {
            when(userRepository.findDetailedById(u.getId())).thenReturn(Optional.of(u));
        }
        when(userRepository.findByActiveTrueAndRoleIdInAndDepartmentId(anyCollection(), eq(10L)))
                .thenAnswer(inv -> List.of(hod, teacher).stream()
                        .filter(u -> ((Collection<?>) inv.getArgument(0)).contains(u.getRole().getId())).toList());
        when(userRepository.findByActiveTrueAndRoleIdIn(anyCollection()))
                .thenAnswer(inv -> List.of(admin).stream()
                        .filter(u -> ((Collection<?>) inv.getArgument(0)).contains(u.getRole().getId())).toList());

        ReflectionTestUtils.setField(casual, "id", 50L);
        casual.setName("Casual leave");
        casual.setCode("CL");
        casual.setActive(true);
        casual.setPaid(true);
        // Credited per month.
        casual.getQuotas().put(studentRole.getId(), new BigDecimal("1"));
        casual.getQuotas().put(teacherRole.getId(), new BigDecimal("1"));
        casual.getQuotas().put(hodRole.getId(), new BigDecimal("1"));
        ReflectionTestUtils.setField(lossOfPay, "id", 60L);
        lossOfPay.setName("Loss of pay");
        lossOfPay.setCode("LOP");
        lossOfPay.setActive(true);
        lossOfPay.setPaid(false);
        LeaveTypeRepository leaveTypeRepository = mock(LeaveTypeRepository.class);
        when(leaveTypeRepository.findById(50L)).thenReturn(Optional.of(casual));
        when(leaveTypeRepository.findById(60L)).thenReturn(Optional.of(lossOfPay));
        when(leaveTypeRepository.findAll(any(Sort.class))).thenReturn(List.of(casual, lossOfPay));

        leaveRequestRepository = mock(LeaveRequestRepository.class);
        when(leaveRequestRepository.sumDays(anyLong(), anyLong(), any(), any(), any())).thenReturn(BigDecimal.ZERO);
        when(leaveRequestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        leaveBalanceRepository = mock(LeaveBalanceRepository.class);
        when(leaveBalanceRepository.findForUpdateByUserIdAndLeaveTypeIdAndYear(anyLong(), anyLong(), anyInt()))
                .thenReturn(Optional.empty());
        notificationService = mock(NotificationService.class);
        attendanceService = mock(AttendanceService.class);

        leaveService = new LeaveServiceImpl(leaveRequestRepository, leaveTypeRepository, leaveBalanceRepository,
                userRepository, roleRepository, permissionService, notificationService, mock(FileStorageService.class),
                attendanceService);
    }

    @Test
    void daysAreCalendarDaysInclusiveAndHalfDayCountsHalf() {
        LocalDate day = LocalDate.of(YEAR, 3, 10);
        assertThat(LeaveServiceImpl.countDays(day, day.plusDays(2), false)).isEqualByComparingTo("3");
        assertThat(LeaveServiceImpl.countDays(day, day, true)).isEqualByComparingTo("0.5");
        assertThatThrownBy(() -> LeaveServiceImpl.countDays(day, day.plusDays(1), true)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> LeaveServiceImpl.countDays(day, day.minusDays(1), false)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> LeaveServiceImpl.countDays(LocalDate.of(YEAR, 12, 31), LocalDate.of(YEAR + 1, 1, 1), false))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void studentLeaveGoesToTeacherAndHodOfTheDepartment() {
        assertThat(leaveService.approversFor(student)).containsExactlyInAnyOrder(hod, teacher);
    }

    @Test
    void hodLeaveGoesToAdminWhenNobodyInTheDepartmentOutranksThem() {
        assertThat(leaveService.approversFor(hod)).containsExactly(admin);
    }

    @Test
    void applyNotifiesTheApprovers() {
        AuthUser actor = actorFor(student, Permission.LEAVE_SELF, Permission.LEAVE_APPLY);
        var response = leaveService.apply(actor, applyRequest(2), null);
        assertThat(response.status()).isEqualTo(LeaveStatus.PENDING);
        assertThat(response.days()).isEqualByComparingTo("2");
        verify(notificationService).notify(eq(List.of(hod.getId(), teacher.getId())), eq(NotificationType.LEAVE_SUBMITTED),
                anyString(), anyString(), anyString());
    }

    @Test
    void applyOverTheBalanceIncludingPendingIsRejected() {
        when(leaveRequestRepository.sumDays(eq(student.getId()), eq(50L), eq(LeaveStatus.PENDING), any(), any()))
                .thenReturn(new BigDecimal("2"));
        AuthUser actor = actorFor(student, Permission.LEAVE_SELF, Permission.LEAVE_APPLY);
        assertThatThrownBy(() -> leaveService.apply(actor, applyRequest(2), null))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void paidLeaveOnlyUsesWhatHasBeenCreditedByTheLeaveMonth() {
        AuthUser actor = actorFor(student, Permission.LEAVE_SELF, Permission.LEAVE_APPLY);
        // February: two months credited at 1 day a month.
        assertThatThrownBy(() -> leaveService.apply(actor, applyRequest(50L, 3), null))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getMessage()).contains("Loss of pay"));
        assertThat(leaveService.apply(actor, applyRequest(50L, 2), null).days()).isEqualByComparingTo("2");
    }

    @Test
    void creditStartsInTheJoiningMonth() {
        student.setJoiningDate(LocalDate.of(YEAR, 2, 20));
        AuthUser actor = actorFor(student, Permission.LEAVE_SELF, Permission.LEAVE_APPLY);
        assertThatThrownBy(() -> leaveService.apply(actor, applyRequest(50L, 2), null)).isInstanceOf(ApiException.class);
        assertThat(leaveService.apply(actor, applyRequest(50L, 1), null).days()).isEqualByComparingTo("1");
    }

    @Test
    void lossOfPayNeedsNoBalance() {
        AuthUser actor = actorFor(student, Permission.LEAVE_SELF, Permission.LEAVE_APPLY);
        assertThat(leaveService.apply(actor, applyRequest(60L, 10), null).status()).isEqualTo(LeaveStatus.PENDING);
    }

    @Test
    void lossOfPayWaitsUntilUseBeforeUnpaidTypesRunOut() {
        casual.setUseBeforeUnpaid(true);
        AuthUser actor = actorFor(student, Permission.LEAVE_SELF, Permission.LEAVE_APPLY);
        assertThatThrownBy(() -> leaveService.apply(actor, applyRequest(60L, 1), null))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getMessage()).contains("2 day(s) of Casual leave"));
        // Both credited days are already asked for: nothing left, so Loss of pay is allowed.
        when(leaveRequestRepository.sumDays(eq(student.getId()), eq(50L), eq(LeaveStatus.PENDING), any(), any()))
                .thenReturn(new BigDecimal("2"));
        assertThat(leaveService.apply(actor, applyRequest(60L, 1), null).status()).isEqualTo(LeaveStatus.PENDING);
    }

    @Test
    void unusedDaysCarryForwardUpToTheLimit() {
        casual.setCarryForwardMax(new BigDecimal("3"));
        // Joined last July: 6 credited last year, 2 used, 4 unused, capped to 3.
        when(leaveBalanceRepository.findByUserId(student.getId())).thenReturn(List.of(balance(student, YEAR - 1, "2")));
        AuthUser actor = actorFor(student, Permission.LEAVE_SELF, Permission.LEAVE_APPLY);
        assertThatThrownBy(() -> leaveService.apply(actor, applyRequest(50L, 6), null)).isInstanceOf(ApiException.class);
        assertThat(leaveService.apply(actor, applyRequest(50L, 5), null).days()).isEqualByComparingTo("5");
        var cl = leaveService.balances(actor, null, YEAR).stream().filter(b -> b.leaveTypeId() == 50L).findFirst().orElseThrow();
        assertThat(cl.carriedForward()).isEqualByComparingTo("3");
    }

    @Test
    void carryForwardMaths() {
        LocalDate joined = LocalDate.of(YEAR - 2, 1, 1);
        Map<Integer, BigDecimal> used = Map.of(YEAR - 2, new BigDecimal("10"), YEAR - 1, new BigDecimal("13"));
        BigDecimal one = BigDecimal.ONE;
        // Year -2: 12 credited, 10 used -> 2 carried. Year -1: 12 + 2 - 13 = 1 carried.
        assertThat(LeaveAccrual.carriedInto(one, new BigDecimal("5"), joined, YEAR - 2, YEAR, used)).isEqualByComparingTo("1");
        assertThat(LeaveAccrual.carriedInto(one, new BigDecimal("5"), joined, YEAR - 2, YEAR - 1, used)).isEqualByComparingTo("2");
        assertThat(LeaveAccrual.carriedInto(one, BigDecimal.ZERO, joined, YEAR - 2, YEAR, used)).isZero();
        // Nothing counts before the first year (e.g. before the leave type existed).
        assertThat(LeaveAccrual.carriedInto(one, new BigDecimal("5"), joined, YEAR, YEAR, used)).isZero();
    }

    @Test
    void ledgerSplitsLeaveByMonthAndRunsTheBalance() {
        LeaveRequest approved = pending(student, 2);
        approved.setStatus(LeaveStatus.APPROVED);
        approved.setFromDate(LocalDate.of(YEAR, 1, 31));
        approved.setToDate(LocalDate.of(YEAR, 2, 1));
        when(leaveRequestRepository.findForLedger(eq(student.getId()), eq(50L), anyCollection(), any(), any()))
                .thenReturn(List.of(approved));
        AuthUser actor = actorFor(student, Permission.LEAVE_SELF);
        var ledger = leaveService.ledger(actor, null, 50L, YEAR);
        assertThat(ledger.months()).hasSize(12);
        assertThat(ledger.months().get(0).taken()).isEqualByComparingTo("1");
        assertThat(ledger.months().get(1).taken()).isEqualByComparingTo("1");
        assertThat(ledger.months().get(0).balance()).isEqualByComparingTo("0");
        assertThat(ledger.months().get(11).balance()).isEqualByComparingTo("10");
    }

    @Test
    void accrualCountsMonthsFromJoiningOrJanuary() {
        assertThat(LeaveAccrual.creditedMonths(LocalDate.of(YEAR - 1, 6, 1), YEAR, 3)).isEqualTo(3);
        assertThat(LeaveAccrual.creditedMonths(LocalDate.of(YEAR, 6, 15), YEAR, 3)).isZero();
        assertThat(LeaveAccrual.creditedMonths(LocalDate.of(YEAR, 6, 15), YEAR, 12)).isEqualTo(7);
        assertThat(LeaveAccrual.creditedMonths(LocalDate.of(YEAR + 1, 1, 1), YEAR, 12)).isZero();
        assertThat(LeaveAccrual.monthsSoFar(YEAR - 1, LocalDate.of(YEAR, 4, 2))).isEqualTo(12);
        assertThat(LeaveAccrual.monthsSoFar(YEAR, LocalDate.of(YEAR, 4, 2))).isEqualTo(4);
        assertThat(LeaveAccrual.monthsSoFar(YEAR + 1, LocalDate.of(YEAR, 4, 2))).isZero();
    }

    @Test
    void balancesShowCreditedDaysAndUnlimitedLossOfPay() {
        AuthUser actor = actorFor(student, Permission.LEAVE_SELF, Permission.LEAVE_APPLY);
        var balances = leaveService.balances(actor, null, YEAR);
        var cl = balances.stream().filter(b -> b.leaveTypeId() == 50L).findFirst().orElseThrow();
        assertThat(cl.perMonth()).isEqualByComparingTo("1");
        assertThat(cl.quota()).isEqualByComparingTo("12");
        assertThat(cl.credited()).isEqualByComparingTo(BigDecimal.valueOf(LocalDate.now().getMonthValue()));
        var lop = balances.stream().filter(b -> b.leaveTypeId() == 60L).findFirst().orElseThrow();
        assertThat(lop.unlimited()).isTrue();
        assertThat(lop.available()).isNull();
    }

    @Test
    void applyNeedsTheApplyPermission() {
        AuthUser actor = actorFor(student, Permission.LEAVE_SELF);
        assertThatThrownBy(() -> leaveService.apply(actor, applyRequest(1), null))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void teacherApprovesStudentOfOwnDepartmentAndBalanceIsDeducted() {
        LeaveRequest leave = pending(student, 2);
        var response = leaveService.approve(teacherActor(10L), leave.getId(), new LeaveDecisionRequest("ok"));
        assertThat(response.status()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(response.decidedById()).isEqualTo(teacher.getId());
        verify(leaveBalanceRepository).save(argThat(
                (LeaveBalance b) -> b.getUsed().compareTo(new BigDecimal("2")) == 0 && b.getYear() == YEAR));
        verify(notificationService).notify(eq(List.of(student.getId())), eq(NotificationType.LEAVE_APPROVED),
                anyString(), anyString(), anyString());
        verify(attendanceService).recordApprovedLeave(leave);
    }

    @Test
    void teacherOfAnotherDepartmentCannotApprove() {
        LeaveRequest leave = pending(student, 1);
        assertThatThrownBy(() -> leaveService.approve(teacherActor(11L), leave.getId(), new LeaveDecisionRequest(null)))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void teacherCannotApproveLeaveOfAHigherRank() {
        LeaveRequest leave = pending(hod, 1);
        assertThatThrownBy(() -> leaveService.approve(teacherActor(10L), leave.getId(), new LeaveDecisionRequest(null)))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void approvalOverTheRemainingQuotaIsRejected() {
        LeaveBalance balance = new LeaveBalance();
        balance.setUserId(student.getId());
        balance.setLeaveTypeId(50L);
        balance.setYear(YEAR);
        balance.setUsed(new BigDecimal("2"));
        when(leaveBalanceRepository.findForUpdateByUserIdAndLeaveTypeIdAndYear(student.getId(), 50L, YEAR))
                .thenReturn(Optional.of(balance));
        LeaveRequest leave = pending(student, 2);
        assertThatThrownBy(() -> leaveService.approve(teacherActor(10L), leave.getId(), new LeaveDecisionRequest(null)))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(leave.getStatus()).isEqualTo(LeaveStatus.PENDING);
    }

    @Test
    void rejectNeedsARemark() {
        LeaveRequest leave = pending(student, 1);
        assertThatThrownBy(() -> leaveService.reject(teacherActor(10L), leave.getId(), new LeaveDecisionRequest(" ")))
                .isInstanceOf(ApiException.class);
        leaveService.reject(teacherActor(10L), leave.getId(), new LeaveDecisionRequest("Exams that week"));
        assertThat(leave.getStatus()).isEqualTo(LeaveStatus.REJECTED);
        assertThat(leave.getDecisionRemark()).isEqualTo("Exams that week");
    }

    @Test
    void onlyTheApplicantCancelsAndOnlyWhilePending() {
        LeaveRequest leave = pending(student, 1);
        assertThatThrownBy(() -> leaveService.cancel(teacherActor(10L), leave.getId()))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        AuthUser applicant = actorFor(student, Permission.LEAVE_SELF, Permission.LEAVE_APPLY);
        assertThat(leaveService.cancel(applicant, leave.getId()).status()).isEqualTo(LeaveStatus.CANCELLED);
        assertThatThrownBy(() -> leaveService.cancel(applicant, leave.getId()))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    private AuthUser teacherActor(Long departmentId) {
        return actor(teacher.getId(), teacherRole.getLevel(), departmentId,
                Permission.LEAVE_DEPARTMENT, Permission.LEAVE_SELF, Permission.LEAVE_APPLY, Permission.LEAVE_APPROVE);
    }

    private static AuthUser actorFor(User user, Permission... permissions) {
        return actor(user.getId(), user.getRole().getLevel(),
                user.getDepartment() != null ? user.getDepartment().getId() : null, permissions);
    }

    /** Casual leave starting 1 February: two monthly credits are available by then. */
    private static LeaveApplyRequest applyRequest(int days) {
        return applyRequest(50L, days);
    }

    private static LeaveApplyRequest applyRequest(Long leaveTypeId, int days) {
        LocalDate from = LocalDate.of(YEAR, 2, 1);
        return new LeaveApplyRequest(leaveTypeId, from, from.plusDays(days - 1), false, "Family function");
    }

    private LeaveRequest pending(User applicant, int days) {
        LeaveRequest leave = new LeaveRequest();
        ReflectionTestUtils.setField(leave, "id", 900L);
        leave.setUser(applicant);
        leave.setLeaveType(casual);
        leave.setFromDate(LocalDate.of(YEAR, 2, 1));
        leave.setToDate(LocalDate.of(YEAR, 2, days));
        leave.setDays(BigDecimal.valueOf(days));
        leave.setReason("Reason");
        leave.setStatus(LeaveStatus.PENDING);
        when(leaveRequestRepository.findDetailedById(900L)).thenReturn(Optional.of(leave));
        return leave;
    }

    private static LeaveBalance balance(User user, int year, String used) {
        LeaveBalance balance = new LeaveBalance();
        balance.setUserId(user.getId());
        balance.setLeaveTypeId(50L);
        balance.setYear(year);
        balance.setUsed(new BigDecimal(used));
        return balance;
    }

    private static void grant(RolePermissionRepository repository, Role role, Permission... permissions) {
        when(repository.findByRoleId(role.getId())).thenReturn(Arrays.stream(permissions).map(p -> {
            RolePermission rp = new RolePermission();
            rp.setRoleId(role.getId());
            rp.setPermission(p);
            return rp;
        }).toList());
    }

    private static Role role(Long id, int level, boolean system) {
        Role role = new Role();
        ReflectionTestUtils.setField(role, "id", id);
        ReflectionTestUtils.setField(role, "system", system);
        role.setLevel(level);
        role.setName("Role " + level);
        return role;
    }

    private static User user(Long id, Role role, Long departmentId) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setFullName("User " + id);
        user.setRole(role);
        user.setActive(true);
        user.setJoiningDate(LocalDate.of(YEAR - 1, 7, 1));
        if (departmentId != null) {
            Department department = new Department();
            ReflectionTestUtils.setField(department, "id", departmentId);
            department.setName("Dept " + departmentId);
            user.setDepartment(department);
        }
        return user;
    }
}
