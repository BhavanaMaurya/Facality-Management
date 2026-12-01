package com.checkats.service.impl;

import com.checkats.config.AppProperties;
import com.checkats.dto.request.AttendanceSheetRequest;
import com.checkats.entity.AttendanceRecord;
import com.checkats.entity.Department;
import com.checkats.entity.LeaveRequest;
import com.checkats.entity.LeaveType;
import com.checkats.entity.Role;
import com.checkats.entity.User;
import com.checkats.entity.enums.AttendanceStatus;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.RoleCategory;
import com.checkats.exception.ApiException;
import com.checkats.repository.AttendanceRecordRepository;
import com.checkats.repository.DepartmentRepository;
import com.checkats.repository.PermissionDefRepository;
import com.checkats.repository.RolePermissionRepository;
import com.checkats.repository.UserRepository;
import com.checkats.security.AuthUser;
import com.checkats.entity.enums.NotificationType;
import com.checkats.service.NotificationService;
import com.checkats.service.PermissionService;
import com.checkats.service.TestCatalog;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.checkats.service.TestCatalog.actor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AttendanceServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);

    private final Role hodRole = role(2L, 2, RoleCategory.STAFF);
    private final Role teacherRole = role(3L, 3, RoleCategory.STAFF);
    private final Role studentRole = role(4L, 4, RoleCategory.STUDENT);

    private final User hod = user(2L, hodRole, 10L);
    private final User teacher = user(3L, teacherRole, 10L);
    private final User student = user(4L, studentRole, 10L);
    private final User otherStudent = user(5L, studentRole, 11L);

    private AttendanceRecordRepository recordRepository;
    private UserRepository userRepository;
    private final List<AttendanceRecord> saved = new ArrayList<>();
    private final NotificationService notificationService = mock(NotificationService.class);

    @BeforeEach
    void setUp() {
        recordRepository = mock(AttendanceRecordRepository.class);
        when(recordRepository.save(any())).thenAnswer(inv -> {
            saved.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(recordRepository.findByUserIdAndDate(anyLong(), any())).thenReturn(Optional.empty());
        when(recordRepository.findByUserIdInAndDate(anyCollection(), any())).thenReturn(List.of());
        when(recordRepository.findByUserIdInAndDateBetween(anyCollection(), any(), any())).thenReturn(List.of());
        userRepository = mock(UserRepository.class);
        for (User u : List.of(hod, teacher, student, otherStudent)) {
            when(userRepository.findDetailedById(u.getId())).thenReturn(Optional.of(u));
        }
    }

    // ------------------------------------------------------------ check-in

    @Test
    void checkInBeforeTheCutOffIsPresentAndAfterItIsLate() {
        AttendanceServiceImpl early = service(at(9, 10));
        assertThat(early.checkIn(teacherActor(10L)).record().status()).isEqualTo(AttendanceStatus.PRESENT);

        saved.clear();
        AttendanceServiceImpl late = service(at(9, 45));
        assertThat(late.checkIn(teacherActor(10L)).record().status()).isEqualTo(AttendanceStatus.LATE);
        assertThat(saved).singleElement().satisfies(r -> assertThat(r.getDate()).isEqualTo(TODAY));
    }

    @Test
    void studentsCannotCheckIn() {
        AuthUser actor = actor(student.getId(), 4, 10L, Permission.ATTENDANCE_SELF);
        assertThatThrownBy(() -> service(at(9, 0)).checkIn(actor))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void cannotCheckInTwiceOrOnAFullDayOfLeave() {
        AttendanceRecord checkedIn = record(teacher, AttendanceStatus.PRESENT);
        checkedIn.setCheckIn(Instant.now());
        when(recordRepository.findByUserIdAndDate(teacher.getId(), TODAY)).thenReturn(Optional.of(checkedIn));
        assertThatThrownBy(() -> service(at(9, 0)).checkIn(teacherActor(10L)))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));

        when(recordRepository.findByUserIdAndDate(teacher.getId(), TODAY)).thenReturn(Optional.of(onLeave(teacher, false)));
        assertThatThrownBy(() -> service(at(9, 0)).checkIn(teacherActor(10L)))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void checkOutNeedsACheckIn() {
        assertThatThrownBy(() -> service(at(17, 0)).checkOut(teacherActor(10L))).isInstanceOf(ApiException.class);
    }

    // ------------------------------------------------------------ marking

    @Test
    void teacherMarksStudentsOfOwnDepartment() {
        stubPeople(student);
        var result = service(at(10, 0)).saveSheet(teacherActor(10L), sheet(student, AttendanceStatus.ABSENT));
        assertThat(result.saved()).isEqualTo(1);
        verify(notificationService).notify(eq(List.of(student.getId())), eq(NotificationType.ATTENDANCE_ABSENT),
                anyString(), anyString(), anyString());
        assertThat(saved).singleElement().satisfies(r -> {
            assertThat(r.getStatus()).isEqualTo(AttendanceStatus.ABSENT);
            assertThat(r.getMarkedBy()).isEqualTo(teacher);
        });
    }

    @Test
    void cannotMarkOutsideTheDepartment() {
        stubPeople(otherStudent);
        assertThatThrownBy(() -> service(at(10, 0)).saveSheet(teacherActor(10L), sheet(otherStudent, AttendanceStatus.PRESENT)))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(recordRepository, never()).save(any());
    }

    @Test
    void cannotMarkSomeoneOfTheSameOrHigherRank() {
        stubPeople(hod);
        assertThatThrownBy(() -> service(at(10, 0)).saveSheet(teacherActor(10L), sheet(hod, AttendanceStatus.PRESENT)))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void markingNeedsTheMarkPermissionAndAWiderScopeThanSelf() {
        AuthUser noMark = actor(teacher.getId(), 3, 10L, Permission.ATTENDANCE_DEPARTMENT, Permission.ATTENDANCE_SELF);
        assertThatThrownBy(() -> service(at(10, 0)).sheet(noMark, TODAY, null, null))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        AuthUser selfOnly = actor(teacher.getId(), 3, 10L, Permission.ATTENDANCE_SELF, Permission.ATTENDANCE_MARK);
        assertThatThrownBy(() -> service(at(10, 0)).sheet(selfOnly, TODAY, null, null))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void departmentScopeCannotOpenAnotherDepartmentsSheet() {
        assertThatThrownBy(() -> service(at(10, 0)).sheet(teacherActor(10L), TODAY, 11L, null))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void futureDatesCannotBeMarked() {
        stubPeople(student);
        AttendanceSheetRequest request = new AttendanceSheetRequest(TODAY.plusDays(1),
                List.of(new AttendanceSheetRequest.Entry(student.getId(), AttendanceStatus.PRESENT, null)));
        assertThatThrownBy(() -> service(at(10, 0)).saveSheet(teacherActor(10L), request))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void aFullDayOfApprovedLeaveIsNotMarkedOver() {
        stubPeople(student);
        AttendanceRecord leave = onLeave(student, false);
        when(recordRepository.findByUserIdInAndDate(anyCollection(), eq(TODAY))).thenReturn(List.of(leave));
        var result = service(at(10, 0)).saveSheet(teacherActor(10L), sheet(student, AttendanceStatus.ABSENT));
        assertThat(result.skipped()).isEqualTo(1);
        assertThat(leave.getStatus()).isEqualTo(AttendanceStatus.ON_LEAVE);
    }

    @Test
    void halfDayLeaveCanBeMarkedOver() {
        stubPeople(student);
        AttendanceRecord leave = onLeave(student, true);
        when(recordRepository.findByUserIdInAndDate(anyCollection(), eq(TODAY))).thenReturn(List.of(leave));
        var result = service(at(10, 0)).saveSheet(teacherActor(10L), sheet(student, AttendanceStatus.PRESENT));
        assertThat(result.saved()).isEqualTo(1);
        assertThat(leave.getStatus()).isEqualTo(AttendanceStatus.PRESENT);
    }

    // ------------------------------------------------------------ approved leave

    @Test
    void approvedLeaveMarksEveryDayOnLeave() {
        AttendanceRecord absent = record(student, AttendanceStatus.ABSENT);
        absent.setDate(TODAY.minusDays(1));
        when(recordRepository.findByUserIdInAndDateBetween(anyCollection(), any(), any())).thenReturn(List.of(absent));
        LeaveRequest leave = leave(student, TODAY.minusDays(1), TODAY.plusDays(1), false);

        service(at(10, 0)).recordApprovedLeave(leave);

        assertThat(saved).hasSize(3).allSatisfy(r -> {
            assertThat(r.getStatus()).isEqualTo(AttendanceStatus.ON_LEAVE);
            assertThat(r.getLeaveRequest()).isEqualTo(leave);
            assertThat(r.lockedByLeave()).isTrue();
        });
        assertThat(absent.getStatus()).isEqualTo(AttendanceStatus.ON_LEAVE);
    }

    // ------------------------------------------------------------ helpers

    private AttendanceServiceImpl service(Clock clock) {
        PermissionDefRepository defRepository = mock(PermissionDefRepository.class);
        when(defRepository.findAll(any(Sort.class))).thenReturn(TestCatalog.definitions());
        PermissionService permissionService = new PermissionServiceImpl(defRepository, mock(RolePermissionRepository.class));
        DepartmentRepository departmentRepository = mock(DepartmentRepository.class);
        when(departmentRepository.existsById(anyLong())).thenReturn(true);
        AppProperties properties = new AppProperties(null, null, null, null,
                new AppProperties.Attendance(ZONE, LocalTime.of(9, 30)));
        return new AttendanceServiceImpl(recordRepository, userRepository, departmentRepository, permissionService,
                notificationService, mock(EntityManager.class), properties, clock);
    }

    private static Clock at(int hour, int minute) {
        return Clock.fixed(TODAY.atTime(hour, minute).atZone(ZONE).toInstant(), ZONE);
    }

    @SuppressWarnings("unchecked")
    private void stubPeople(User... people) {
        when(userRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(people));
    }

    private AuthUser teacherActor(Long departmentId) {
        return actor(teacher.getId(), teacherRole.getLevel(), departmentId, Permission.ATTENDANCE_DEPARTMENT,
                Permission.ATTENDANCE_SELF, Permission.ATTENDANCE_MARK, Permission.ATTENDANCE_REPORT);
    }

    private static AttendanceSheetRequest sheet(User user, AttendanceStatus status) {
        return new AttendanceSheetRequest(TODAY, List.of(new AttendanceSheetRequest.Entry(user.getId(), status, null)));
    }

    private static AttendanceRecord record(User user, AttendanceStatus status) {
        AttendanceRecord record = new AttendanceRecord();
        record.setUser(user);
        record.setDate(TODAY);
        record.setStatus(status);
        return record;
    }

    private static AttendanceRecord onLeave(User user, boolean halfDay) {
        AttendanceRecord record = record(user, AttendanceStatus.ON_LEAVE);
        record.setLeaveRequest(leave(user, TODAY, TODAY, halfDay));
        return record;
    }

    private static LeaveRequest leave(User user, LocalDate from, LocalDate to, boolean halfDay) {
        LeaveType type = new LeaveType();
        type.setName("Casual leave");
        LeaveRequest leave = new LeaveRequest();
        leave.setUser(user);
        leave.setLeaveType(type);
        leave.setFromDate(from);
        leave.setToDate(to);
        leave.setHalfDay(halfDay);
        return leave;
    }

    private static Role role(Long id, int level, RoleCategory category) {
        Role role = new Role();
        ReflectionTestUtils.setField(role, "id", id);
        role.setLevel(level);
        role.setName("Role " + level);
        role.setCategory(category);
        return role;
    }

    private static User user(Long id, Role role, Long departmentId) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setFullName("User " + id);
        user.setRole(role);
        user.setActive(true);
        user.setJoiningDate(TODAY.minusYears(1));
        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", departmentId);
        department.setName("Dept " + departmentId);
        user.setDepartment(department);
        return user;
    }
}
