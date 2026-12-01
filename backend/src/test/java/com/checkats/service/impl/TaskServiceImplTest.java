package com.checkats.service.impl;

import com.checkats.dto.request.TaskCommentRequest;
import com.checkats.dto.request.TaskRequest;
import com.checkats.dto.request.TaskStatusRequest;
import com.checkats.dto.response.task.TaskDetailResponse;
import com.checkats.entity.Department;
import com.checkats.entity.Role;
import com.checkats.entity.Task;
import com.checkats.entity.TaskAssignee;
import com.checkats.entity.TaskComment;
import com.checkats.entity.User;
import com.checkats.entity.enums.NotificationType;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.RoleCategory;
import com.checkats.entity.enums.TaskPriority;
import com.checkats.entity.enums.TaskStatus;
import com.checkats.exception.ApiException;
import com.checkats.repository.DepartmentRepository;
import com.checkats.repository.PermissionDefRepository;
import com.checkats.repository.RolePermissionRepository;
import com.checkats.repository.RoleRepository;
import com.checkats.repository.TaskAssigneeRepository;
import com.checkats.repository.TaskAttachmentRepository;
import com.checkats.repository.TaskCommentRepository;
import com.checkats.repository.TaskRepository;
import com.checkats.repository.UserRepository;
import com.checkats.security.AuthUser;
import com.checkats.service.FileStorageService;
import com.checkats.service.NotificationService;
import com.checkats.service.PermissionService;
import com.checkats.service.TestCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDate;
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

class TaskServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);
    private static final Clock CLOCK = Clock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);

    private final Role hodRole = role(2L, 2);
    private final Role teacherRole = role(3L, 3);
    private final Role studentRole = role(4L, 4);

    private final User hod = user(2L, hodRole, 10L);
    private final User teacher = user(3L, teacherRole, 10L);
    private final User otherTeacher = user(6L, teacherRole, 10L);
    private final User student = user(4L, studentRole, 10L);
    private final User otherStudent = user(5L, studentRole, 11L);

    private TaskRepository taskRepository;
    private TaskAssigneeRepository assigneeRepository;
    private TaskCommentRepository commentRepository;
    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private DepartmentRepository departmentRepository;
    private final NotificationService notificationService = mock(NotificationService.class);
    private final List<TaskAssignee> savedAssignments = new ArrayList<>();
    private final List<TaskComment> savedComments = new ArrayList<>();
    private TaskServiceImpl service;

    @BeforeEach
    void setUp() {
        taskRepository = mock(TaskRepository.class);
        when(taskRepository.save(any())).thenAnswer(inv -> {
            Task task = inv.getArgument(0);
            if (task.getId() == null) {
                ReflectionTestUtils.setField(task, "id", 100L);
            }
            return task;
        });
        assigneeRepository = mock(TaskAssigneeRepository.class);
        when(assigneeRepository.saveAll(any())).thenAnswer(inv -> {
            long id = 500;
            for (TaskAssignee a : (Iterable<TaskAssignee>) inv.getArgument(0)) {
                if (a.getId() == null) {
                    ReflectionTestUtils.setField(a, "id", id++);
                    savedAssignments.add(a);
                }
            }
            return inv.getArgument(0);
        });
        when(assigneeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(assigneeRepository.findByTaskIdOrderByUserFullNameAsc(anyLong())).thenAnswer(inv -> List.copyOf(savedAssignments));
        commentRepository = mock(TaskCommentRepository.class);
        when(commentRepository.save(any())).thenAnswer(inv -> {
            savedComments.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        userRepository = mock(UserRepository.class);
        for (User u : List.of(hod, teacher, otherTeacher, student, otherStudent)) {
            when(userRepository.findDetailedById(u.getId())).thenReturn(Optional.of(u));
        }
        roleRepository = mock(RoleRepository.class);
        when(roleRepository.findById(studentRole.getId())).thenReturn(Optional.of(studentRole));
        when(roleRepository.findById(hodRole.getId())).thenReturn(Optional.of(hodRole));
        departmentRepository = mock(DepartmentRepository.class);
        when(departmentRepository.findById(10L)).thenReturn(Optional.of(student.getDepartment()));

        PermissionDefRepository defRepository = mock(PermissionDefRepository.class);
        when(defRepository.findAll(any(Sort.class))).thenReturn(TestCatalog.definitions());
        PermissionService permissionService = new PermissionServiceImpl(defRepository, mock(RolePermissionRepository.class));
        service = new TaskServiceImpl(taskRepository, assigneeRepository, commentRepository,
                mock(TaskAttachmentRepository.class), userRepository, roleRepository, departmentRepository,
                permissionService, notificationService, mock(FileStorageService.class), CLOCK);
    }

    // ------------------------------------------------------------ assigning

    @Test
    void teacherAssignsStudentsOfOwnDepartment() {
        stubUsers(student);
        TaskDetailResponse detail = service.create(teacherActor(), request(List.of(student.getId())), null);

        assertThat(savedAssignments).singleElement().satisfies(a -> {
            assertThat(a.getUser()).isEqualTo(student);
            assertThat(a.getStatus()).isEqualTo(TaskStatus.TODO);
        });
        assertThat(detail.canManage()).isTrue();
        assertThat(detail.progress().total()).isEqualTo(1);
        assertThat(detail.assignments().getFirst().canRemove()).isFalse();
        verify(notificationService).notify(eq(List.of(student.getId())), eq(NotificationType.TASK_ASSIGNED),
                anyString(), anyString(), eq("/tasks/100"));
    }

    @Test
    void cannotAssignToSomeoneOfEqualOrHigherRank() {
        stubUsers(otherTeacher);
        assertForbidden(() -> service.create(teacherActor(), request(List.of(otherTeacher.getId())), null));
        stubUsers(hod);
        assertForbidden(() -> service.create(teacherActor(), request(List.of(hod.getId())), null));
    }

    @Test
    void departmentScopeCannotReachOtherDepartments() {
        stubUsers(otherStudent);
        assertForbidden(() -> service.create(teacherActor(), request(List.of(otherStudent.getId())), null));
        assertForbidden(() -> service.create(teacherActor(),
                new TaskRequest("Essay", null, TODAY, TaskPriority.LOW, null, 11L, null), null));
    }

    @Test
    void selfScopeOrMissingAssignPermissionCannotAssign() {
        stubUsers(otherStudent);
        AuthUser studentActor = actor(student.getId(), 4, 10L, Permission.TASK_SELF, Permission.TASK_ASSIGN);
        assertForbidden(() -> service.create(studentActor, request(List.of(otherStudent.getId())), null));
        AuthUser noAssign = actor(teacher.getId(), 3, 10L, Permission.TASK_DEPARTMENT);
        assertForbidden(() -> service.create(noAssign, request(List.of(student.getId())), null));
    }

    @Test
    void dueDateCannotBeInThePast() {
        TaskRequest past = new TaskRequest("Essay", null, TODAY.minusDays(1), TaskPriority.LOW,
                List.of(student.getId()), null, null);
        assertThatThrownBy(() -> service.create(teacherActor(), past, null))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void assigningToADepartmentAndRoleExpandsToItsUsers() {
        when(userRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(student));
        TaskDetailResponse detail = service.create(teacherActor(),
                new TaskRequest("Lab record", null, TODAY.plusDays(3), TaskPriority.HIGH, null, 10L, studentRole.getId()), null);

        assertThat(savedAssignments).extracting(TaskAssignee::getUser).containsExactly(student);
        assertThat(detail.audience()).isEqualTo("Dept 10 · Role 4");
    }

    @Test
    void roleMustRankBelowTheAssigner() {
        assertForbidden(() -> service.create(teacherActor(),
                new TaskRequest("Plan", null, TODAY, TaskPriority.LOW, null, null, hodRole.getId()), null));
    }

    // ------------------------------------------------------------ status workflow

    @Test
    void assigneeStartsAndSubmitsAndTheCreatorIsTold() {
        TaskAssignee assignment = assignment(TaskStatus.TODO);
        AuthUser studentActor = studentActor();

        assertThat(service.changeStatus(studentActor, assignment.getId(), status(TaskStatus.IN_PROGRESS, null)).status())
                .isEqualTo(TaskStatus.IN_PROGRESS);
        var submitted = service.changeStatus(studentActor, assignment.getId(), status(TaskStatus.SUBMITTED, "Done"));

        assertThat(submitted.status()).isEqualTo(TaskStatus.SUBMITTED);
        assertThat(submitted.allowedStatuses()).isEmpty();
        assertThat(assignment.getSubmittedAt()).isNotNull();
        assertThat(savedComments).extracting(TaskComment::getStatus)
                .containsExactly(TaskStatus.IN_PROGRESS, TaskStatus.SUBMITTED);
        verify(notificationService).notify(eq(List.of(teacher.getId())), eq(NotificationType.TASK_STATUS_CHANGED),
                anyString(), anyString(), anyString());
    }

    @Test
    void assigneeCannotCompleteOrSkipSteps() {
        TaskAssignee assignment = assignment(TaskStatus.TODO);
        assertBadRequest(() -> service.changeStatus(studentActor(), assignment.getId(), status(TaskStatus.COMPLETED, null)));
        assertBadRequest(() -> service.changeStatus(studentActor(), assignment.getId(), status(TaskStatus.SUBMITTED, null)));
    }

    @Test
    void creatorCompletesOrReopensWithARemark() {
        TaskAssignee assignment = assignment(TaskStatus.SUBMITTED);
        assertBadRequest(() -> service.changeStatus(teacherActor(), assignment.getId(), status(TaskStatus.REOPENED, " ")));
        assertBadRequest(() -> service.changeStatus(teacherActor(), assignment.getId(), status(TaskStatus.IN_PROGRESS, null)));

        service.changeStatus(teacherActor(), assignment.getId(), status(TaskStatus.REOPENED, "Add references"));
        assertThat(assignment.getStatus()).isEqualTo(TaskStatus.REOPENED);
        assertThat(savedComments).singleElement().satisfies(c -> assertThat(c.getBody()).isEqualTo("Add references"));
        verify(notificationService).notify(eq(List.of(student.getId())), eq(NotificationType.TASK_STATUS_CHANGED),
                anyString(), anyString(), anyString());

        service.changeStatus(teacherActor(), assignment.getId(), status(TaskStatus.COMPLETED, null));
        assertThat(assignment.getCompletedAt()).isNotNull();
    }

    @Test
    void othersCannotChangeTheStatus() {
        TaskAssignee assignment = assignment(TaskStatus.SUBMITTED);
        AuthUser other = actor(otherTeacher.getId(), 3, 10L, Permission.TASK_DEPARTMENT, Permission.TASK_ASSIGN,
                Permission.TASK_UPDATE_STATUS);
        assertForbidden(() -> service.changeStatus(other, assignment.getId(), status(TaskStatus.COMPLETED, null)));

        AuthUser noUpdate = actor(student.getId(), 4, 10L, Permission.TASK_SELF);
        TaskAssignee todo = assignment(TaskStatus.TODO);
        assertForbidden(() -> service.changeStatus(noUpdate, todo.getId(), status(TaskStatus.IN_PROGRESS, null)));
    }

    @Test
    void commentsAreLimitedToAssigneeAndCreatorAndNotifyTheOtherOne() {
        TaskAssignee assignment = assignment(TaskStatus.IN_PROGRESS);
        service.comment(studentActor(), assignment.getId(), new TaskCommentRequest("Can I submit a PDF?"));
        verify(notificationService).notify(eq(List.of(teacher.getId())), eq(NotificationType.TASK_COMMENTED),
                anyString(), anyString(), anyString());

        AuthUser hodActor = actor(hod.getId(), 2, 10L, Permission.TASK_DEPARTMENT, Permission.TASK_ASSIGN);
        assertForbidden(() -> service.comment(hodActor, assignment.getId(), new TaskCommentRequest("Hi")));
    }

    @Test
    void departmentOverseerSeesTheTaskButNotOtherDepartmentsAssignees() {
        Task task = task();
        savedAssignments.add(assignmentOf(task, student, TaskStatus.TODO, 501L));
        savedAssignments.add(assignmentOf(task, otherStudent, TaskStatus.TODO, 502L));
        when(taskRepository.findDetailedById(task.getId())).thenReturn(Optional.of(task));

        AuthUser hodActor = actor(hod.getId(), 2, 10L, Permission.TASK_DEPARTMENT);
        TaskDetailResponse detail = service.get(hodActor, task.getId());
        assertThat(detail.assignments()).extracting(a -> a.assignee().id()).containsExactly(student.getId());
        assertThat(detail.canManage()).isFalse();

        AuthUser outsider = actor(otherStudent.getId(), 4, 11L, Permission.TASK_SELF);
        assertThat(service.get(outsider, task.getId()).assignments()).hasSize(1);
        AuthUser stranger = actor(99L, 4, 12L, Permission.TASK_SELF);
        assertForbidden(() -> service.get(stranger, task.getId()));
    }

    // ------------------------------------------------------------ reminders

    @Test
    void overdueRemindersAreSentOnce() {
        TaskAssignee late = assignment(TaskStatus.IN_PROGRESS);
        late.getTask().setDueDate(TODAY.minusDays(1));
        when(assigneeRepository.findOverdueToRemind(anyCollection(), eq(TODAY))).thenReturn(List.of(late));

        assertThat(service.remindOverdue()).isEqualTo(1);
        assertThat(late.getOverdueNotifiedAt()).isNotNull();
        assertThat(late.isOverdue(TODAY)).isTrue();
        verify(notificationService).notify(eq(List.of(student.getId())), eq(NotificationType.TASK_OVERDUE),
                anyString(), anyString(), anyString());
    }

    @Test
    void submittedWorkIsNeverOverdue() {
        TaskAssignee submitted = assignment(TaskStatus.SUBMITTED);
        submitted.getTask().setDueDate(TODAY.minusDays(5));
        assertThat(submitted.isOverdue(TODAY)).isFalse();
        verify(notificationService, never()).notify(any(), eq(NotificationType.TASK_OVERDUE), any(), any(), any());
    }

    // ------------------------------------------------------------ helpers

    private void stubUsers(User... users) {
        when(userRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(users));
    }

    private AuthUser teacherActor() {
        return actor(teacher.getId(), 3, 10L, Permission.TASK_DEPARTMENT, Permission.TASK_SELF, Permission.TASK_ASSIGN,
                Permission.TASK_UPDATE_STATUS);
    }

    private AuthUser studentActor() {
        return actor(student.getId(), 4, 10L, Permission.TASK_SELF, Permission.TASK_UPDATE_STATUS);
    }

    private static TaskRequest request(List<Long> userIds) {
        return new TaskRequest("Essay", "Write 500 words", TODAY.plusDays(7), TaskPriority.MEDIUM, userIds, null, null);
    }

    private static TaskStatusRequest status(TaskStatus status, String remark) {
        return new TaskStatusRequest(status, remark);
    }

    private Task task() {
        Task task = new Task();
        ReflectionTestUtils.setField(task, "id", 100L);
        task.setTitle("Essay");
        task.setDueDate(TODAY.plusDays(2));
        task.setPriority(TaskPriority.MEDIUM);
        task.setCreatedBy(teacher);
        return task;
    }

    private TaskAssignee assignment(TaskStatus status) {
        TaskAssignee assignment = assignmentOf(task(), student, status, 500L + savedAssignments.size());
        when(assigneeRepository.findDetailedById(assignment.getId())).thenReturn(Optional.of(assignment));
        return assignment;
    }

    private static TaskAssignee assignmentOf(Task task, User user, TaskStatus status, Long id) {
        TaskAssignee assignment = new TaskAssignee();
        ReflectionTestUtils.setField(assignment, "id", id);
        assignment.setTask(task);
        assignment.setUser(user);
        assignment.setStatus(status);
        return assignment;
    }

    private static void assertForbidden(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    private static void assertBadRequest(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    private static Role role(Long id, int level) {
        Role role = new Role();
        ReflectionTestUtils.setField(role, "id", id);
        role.setLevel(level);
        role.setName("Role " + level);
        role.setCategory(level == 4 ? RoleCategory.STUDENT : RoleCategory.STAFF);
        role.setActive(true);
        return role;
    }

    private static User user(Long id, Role role, Long departmentId) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setFullName("User " + id);
        user.setRole(role);
        user.setActive(true);
        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", departmentId);
        department.setName("Dept " + departmentId);
        user.setDepartment(department);
        return user;
    }
}
