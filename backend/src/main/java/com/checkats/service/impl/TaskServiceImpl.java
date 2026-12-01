package com.checkats.service.impl;

import com.checkats.dto.request.TaskAssigneesRequest;
import com.checkats.dto.request.TaskCommentRequest;
import com.checkats.dto.request.TaskRequest;
import com.checkats.dto.request.TaskStatusRequest;
import com.checkats.dto.request.TaskUpdateRequest;
import com.checkats.dto.response.PageResponse;
import com.checkats.dto.response.task.AssignableUsersResponse;
import com.checkats.dto.response.task.MyTaskResponse;
import com.checkats.dto.response.task.TaskActivityResponse;
import com.checkats.dto.response.task.TaskAssigneeOptionsResponse;
import com.checkats.dto.response.task.TaskAssignmentResponse;
import com.checkats.dto.response.task.TaskAttachmentResponse;
import com.checkats.dto.response.task.TaskDetailResponse;
import com.checkats.dto.response.task.TaskProgress;
import com.checkats.dto.response.task.TaskStatsResponse;
import com.checkats.dto.response.task.TaskSummaryResponse;
import com.checkats.entity.Department;
import com.checkats.entity.Role;
import com.checkats.entity.Task;
import com.checkats.entity.TaskAssignee;
import com.checkats.entity.TaskAttachment;
import com.checkats.entity.TaskComment;
import com.checkats.entity.User;
import com.checkats.entity.enums.NotificationType;
import com.checkats.entity.enums.Permission;
import com.checkats.entity.enums.PermissionModule;
import com.checkats.entity.enums.PermissionScope;
import com.checkats.entity.enums.TaskPriority;
import com.checkats.entity.enums.TaskStatus;
import com.checkats.exception.ApiException;
import com.checkats.mapper.TaskMapper;
import com.checkats.repository.DepartmentRepository;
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
import com.checkats.service.TaskService;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TaskServiceImpl implements TaskService {

    static final int MAX_ASSIGNEES = 1000;
    static final int MAX_FILES = 5;
    private static final int ASSIGNABLE_PAGE_SIZE = 50;
    private static final int DUE_SOON_DAYS = 3;
    private static final String NO_PERMISSION = "You do not have permission to perform this action";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final TaskRepository taskRepository;
    private final TaskAssigneeRepository assigneeRepository;
    private final TaskCommentRepository commentRepository;
    private final TaskAttachmentRepository attachmentRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final PermissionService permissionService;
    private final NotificationService notificationService;
    private final FileStorageService fileStorageService;
    private final Clock clock;

    // ------------------------------------------------------------------ lists

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MyTaskResponse> assignedToMe(AuthUser actor, TaskStatus status, TaskPriority priority,
                                                     boolean overdue, String search, Pageable pageable) {
        permissionService.requireScope(actor, PermissionModule.TASK);
        LocalDate today = today();
        List<Specification<TaskAssignee>> filters = new ArrayList<>();
        filters.add((root, query, cb) -> cb.equal(root.get("user").get("id"), actor.id()));
        if (status != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (priority != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("task").get("priority"), priority));
        }
        if (overdue) {
            filters.add((root, query, cb) -> cb.and(root.get("status").in(TaskStatus.OPEN),
                    cb.lessThan(root.get("task").get("dueDate"), today)));
        }
        if (StringUtils.hasText(search)) {
            String like = like(search);
            filters.add((root, query, cb) -> cb.like(cb.lower(root.get("task").get("title")), like));
        }
        return PageResponse.of(assigneeRepository.findAll(Specification.allOf(filters), pageable)
                .map(a -> TaskMapper.toMyTask(a, today)));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TaskSummaryResponse> list(AuthUser actor, boolean createdByMe, TaskStatus status,
                                                  TaskPriority priority, boolean overdue, Long departmentId,
                                                  String search, Pageable pageable) {
        PermissionScope scope = permissionService.requireScope(actor, PermissionModule.TASK);
        LocalDate today = today();
        List<Specification<Task>> filters = new ArrayList<>();
        if (createdByMe) {
            filters.add((root, query, cb) -> cb.equal(root.get("createdBy").get("id"), actor.id()));
        } else {
            switch (scope) {
                case ALL, NONE -> {
                }
                case DEPARTMENT -> filters.add(Specification.anyOf(
                        (root, query, cb) -> cb.equal(root.get("createdBy").get("department").get("id"), actor.departmentId()),
                        (root, query, cb) -> cb.equal(root.get("createdBy").get("id"), actor.id()),
                        hasAssignee((a, cb) -> cb.equal(a.get("user").get("department").get("id"), actor.departmentId()))));
                case SELF -> filters.add(Specification.anyOf(
                        (root, query, cb) -> cb.equal(root.get("createdBy").get("id"), actor.id()),
                        hasAssignee((a, cb) -> cb.equal(a.get("user").get("id"), actor.id()))));
            }
        }
        if (departmentId != null) {
            permissionService.checkDepartmentInScope(actor, PermissionModule.TASK, departmentId);
            filters.add(hasAssignee((a, cb) -> cb.equal(a.get("user").get("department").get("id"), departmentId)));
        }
        if (status != null) {
            filters.add(hasAssignee((a, cb) -> cb.equal(a.get("status"), status)));
        }
        if (priority != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("priority"), priority));
        }
        if (overdue) {
            filters.add((root, query, cb) -> cb.lessThan(root.get("dueDate"), today));
            filters.add(hasAssignee((a, cb) -> a.get("status").in(TaskStatus.OPEN)));
        }
        if (StringUtils.hasText(search)) {
            String like = like(search);
            filters.add((root, query, cb) -> cb.like(cb.lower(root.get("title")), like));
        }
        Page<Task> page = taskRepository.findAll(Specification.allOf(filters), pageable);
        Map<Long, TaskProgress> progress = progressOf(page.getContent().stream().map(Task::getId).toList(), today);
        return PageResponse.of(page.map(task ->
                TaskMapper.toSummary(task, progress.getOrDefault(task.getId(), TaskProgress.EMPTY))));
    }

    @Override
    @Transactional(readOnly = true)
    public TaskStatsResponse stats(AuthUser actor) {
        permissionService.requireScope(actor, PermissionModule.TASK);
        LocalDate today = today();
        return new TaskStatsResponse(
                assigneeRepository.countByUserIdAndStatusIn(actor.id(), TaskStatus.OPEN),
                assigneeRepository.countOverdueForUser(actor.id(), TaskStatus.OPEN, today),
                assigneeRepository.countDueBetweenForUser(actor.id(), TaskStatus.OPEN, today,
                        today.plusDays(DUE_SOON_DAYS - 1L)),
                assigneeRepository.countForCreatorByStatus(actor.id(), TaskStatus.SUBMITTED),
                assigneeRepository.countOverdueForCreator(actor.id(), TaskStatus.OPEN, today));
    }

    // ------------------------------------------------------------------ one task

    @Override
    @Transactional(readOnly = true)
    public TaskDetailResponse get(AuthUser actor, Long id) {
        return detail(actor, loadTask(id));
    }

    @Override
    @Transactional
    public TaskDetailResponse create(AuthUser actor, TaskRequest request, List<MultipartFile> files) {
        requireAssigner(actor);
        LocalDate today = today();
        if (request.dueDate().isBefore(today)) {
            throw ApiException.badRequest("Due date cannot be in the past");
        }
        List<MultipartFile> uploads = files == null ? List.of() : files.stream().filter(f -> !f.isEmpty()).toList();
        if (uploads.size() > MAX_FILES) {
            throw ApiException.badRequest("Attach at most " + MAX_FILES + " files");
        }
        Assignees assignees = resolveAssignees(actor, request.assignees());
        User creator = userRepository.findDetailedById(actor.id())
                .orElseThrow(() -> ApiException.notFound("User not found"));

        Task task = new Task();
        task.setTitle(request.title().trim());
        task.setDescription(trimToNull(request.description()));
        task.setDueDate(request.dueDate());
        task.setPriority(request.priority());
        task.setCreatedBy(creator);
        task.setTargetDepartment(assignees.department());
        task.setTargetRole(assignees.role());
        task = taskRepository.save(task);

        List<TaskAssignee> rows = new ArrayList<>();
        for (User user : assignees.users()) {
            rows.add(newAssignment(task, user));
        }
        assigneeRepository.saveAll(rows);
        storeFiles(task, null, creator, uploads);

        notificationService.notify(assignees.users().stream().map(User::getId).toList(), NotificationType.TASK_ASSIGNED,
                "New task: " + task.getTitle(),
                creator.getFullName() + " assigned you a task due " + DATE_FORMAT.format(task.getDueDate()) + ".",
                link(task));
        return detail(actor, task);
    }

    @Override
    @Transactional
    public TaskDetailResponse update(AuthUser actor, Long id, TaskUpdateRequest request) {
        Task task = loadTask(id);
        requireManager(actor, task);
        boolean dueChanged = !request.dueDate().equals(task.getDueDate());
        if (dueChanged && request.dueDate().isBefore(today())) {
            throw ApiException.badRequest("Due date cannot be in the past");
        }
        String description = trimToNull(request.description());
        boolean changed = dueChanged || !request.title().trim().equals(task.getTitle())
                || request.priority() != task.getPriority() || !Objects.equals(description, task.getDescription());
        task.setTitle(request.title().trim());
        task.setDescription(description);
        task.setPriority(request.priority());
        task.setDueDate(request.dueDate());
        List<TaskAssignee> assignments = assigneeRepository.findByTaskIdOrderByUserFullNameAsc(task.getId());
        if (dueChanged) {
            assignments.forEach(a -> a.setOverdueNotifiedAt(null));
        }
        if (changed) {
            List<Long> open = assignments.stream().filter(a -> a.getStatus().isOpen()).map(a -> a.getUser().getId()).toList();
            notificationService.notify(open, NotificationType.TASK_UPDATED, "Task updated: " + task.getTitle(),
                    dueChanged ? "The due date is now " + DATE_FORMAT.format(task.getDueDate()) + "."
                            : task.getCreatedBy().getFullName() + " changed the task details.",
                    link(task));
        }
        return detail(actor, taskRepository.save(task));
    }

    @Override
    @Transactional
    public void delete(AuthUser actor, Long id) {
        Task task = loadTask(id);
        requireManager(actor, task);
        List<Long> open = assigneeRepository.findByTaskIdOrderByUserFullNameAsc(task.getId()).stream()
                .filter(a -> a.getStatus().isOpen()).map(a -> a.getUser().getId()).toList();
        List<String> storedFiles = attachmentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(task.getId()).stream()
                .map(TaskAttachment::getStoredName).toList();
        String title = task.getTitle();
        taskRepository.deleteTask(task.getId());
        storedFiles.forEach(fileStorageService::delete);
        notificationService.notify(open, NotificationType.TASK_UPDATED, "Task withdrawn: " + title,
                actor.fullName() + " withdrew this task; you no longer need to do it.", "/tasks");
    }

    @Override
    @Transactional
    public TaskDetailResponse addAssignees(AuthUser actor, Long id, TaskAssigneesRequest request) {
        Task task = loadTask(id);
        requireManager(actor, task);
        Assignees assignees = resolveAssignees(actor, request);
        Set<Long> existing = assigneeRepository.findByTaskIdOrderByUserFullNameAsc(task.getId()).stream()
                .map(a -> a.getUser().getId()).collect(Collectors.toSet());
        List<User> added = assignees.users().stream().filter(u -> !existing.contains(u.getId())).toList();
        if (added.isEmpty()) {
            throw ApiException.badRequest("Everyone you chose already has this task");
        }
        if (existing.size() + added.size() > MAX_ASSIGNEES) {
            throw ApiException.badRequest("A task can have at most " + MAX_ASSIGNEES + " assignees");
        }
        assigneeRepository.saveAll(added.stream().map(u -> newAssignment(task, u)).toList());
        notificationService.notify(added.stream().map(User::getId).toList(), NotificationType.TASK_ASSIGNED,
                "New task: " + task.getTitle(),
                task.getCreatedBy().getFullName() + " assigned you a task due " + DATE_FORMAT.format(task.getDueDate()) + ".",
                link(task));
        return detail(actor, task);
    }

    @Override
    @Transactional
    public TaskDetailResponse removeAssignee(AuthUser actor, Long assignmentId) {
        TaskAssignee assignment = loadAssignment(assignmentId);
        Task task = assignment.getTask();
        requireManager(actor, task);
        if (assigneeRepository.findByTaskIdOrderByUserFullNameAsc(task.getId()).size() <= 1) {
            throw ApiException.badRequest("A task needs at least one assignee; delete the task instead");
        }
        List<String> storedFiles = attachmentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(task.getId()).stream()
                .filter(f -> f.getAssignee() != null && f.getAssignee().getId().equals(assignmentId))
                .map(TaskAttachment::getStoredName).toList();
        boolean open = assignment.getStatus().isOpen();
        Long userId = assignment.getUser().getId();
        assigneeRepository.deleteAssignment(assignmentId);
        storedFiles.forEach(fileStorageService::delete);
        if (open) {
            notificationService.notify(List.of(userId), NotificationType.TASK_UPDATED, "Task withdrawn: " + task.getTitle(),
                    actor.fullName() + " took you off this task; you no longer need to do it.", "/tasks");
        }
        return detail(actor, loadTask(task.getId()));
    }

    // ------------------------------------------------------------------ status and activity

    @Override
    @Transactional
    public TaskAssignmentResponse changeStatus(AuthUser actor, Long assignmentId, TaskStatusRequest request) {
        TaskAssignee assignment = loadAssignment(assignmentId);
        Task task = assignment.getTask();
        permissionService.requireScope(actor, PermissionModule.TASK);
        permissionService.require(actor, Permission.TASK_UPDATE_STATUS);
        boolean assignee = isAssignee(actor, assignment);
        boolean creator = isCreator(actor, task);
        if (!assignee && !creator) {
            throw ApiException.forbidden("Only the assignee or the person who assigned this task can change its status");
        }
        TaskStatus from = assignment.getStatus();
        TaskStatus to = request.status();
        Set<TaskStatus> moves = assignee ? from.assigneeMoves() : from.assignerMoves();
        if (!moves.contains(to)) {
            throw ApiException.badRequest("A task that is " + label(from) + " cannot be moved to " + label(to)
                    + (assignee ? " by its assignee" : " by the person who assigned it"));
        }
        String remark = trimToNull(request.remark());
        if (to == TaskStatus.REOPENED && remark == null) {
            throw ApiException.badRequest("Say what needs to change when reopening a task");
        }

        Instant now = clock.instant();
        assignment.setStatus(to);
        assignment.setStatusChangedAt(now);
        switch (to) {
            case SUBMITTED -> assignment.setSubmittedAt(now);
            case COMPLETED -> assignment.setCompletedAt(now);
            case REOPENED -> {
                assignment.setCompletedAt(null);
                assignment.setOverdueNotifiedAt(null);
            }
            default -> {
            }
        }
        assigneeRepository.save(assignment);
        User author = loadUser(actor.id());
        TaskComment entry = new TaskComment();
        entry.setAssignee(assignment);
        entry.setAuthor(author);
        entry.setStatus(to);
        entry.setBody(remark);
        commentRepository.save(entry);

        String suffix = remark != null ? ": " + abbreviate(remark) : ".";
        switch (to) {
            case SUBMITTED -> notificationService.notify(List.of(task.getCreatedBy().getId()),
                    NotificationType.TASK_STATUS_CHANGED, "Task submitted: " + task.getTitle(),
                    author.getFullName() + " submitted their work" + suffix, link(task));
            case COMPLETED -> notificationService.notify(List.of(assignment.getUser().getId()),
                    NotificationType.TASK_STATUS_CHANGED, "Task completed: " + task.getTitle(),
                    author.getFullName() + " marked your work as completed" + suffix, link(task));
            case REOPENED -> notificationService.notify(List.of(assignment.getUser().getId()),
                    NotificationType.TASK_STATUS_CHANGED, "Task reopened: " + task.getTitle(),
                    author.getFullName() + " reopened your work" + suffix, link(task));
            default -> {
            }
        }
        LocalDate today = today();
        List<TaskAttachment> files = attachmentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(task.getId());
        return toAssignment(actor, task, assignment, files, commentCounts(List.of(assignment.getId())), 2, today);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskActivityResponse> activity(AuthUser actor, Long assignmentId) {
        TaskAssignee assignment = loadAssignment(assignmentId);
        requireAssignmentVisible(actor, assignment);
        return commentRepository.findByAssigneeIdOrderByCreatedAtAscIdAsc(assignmentId).stream()
                .map(TaskMapper::toActivity).toList();
    }

    @Override
    @Transactional
    public TaskActivityResponse comment(AuthUser actor, Long assignmentId, TaskCommentRequest request) {
        TaskAssignee assignment = loadAssignment(assignmentId);
        Task task = assignment.getTask();
        permissionService.requireScope(actor, PermissionModule.TASK);
        boolean assignee = isAssignee(actor, assignment);
        if (!assignee && !isCreator(actor, task)) {
            throw ApiException.forbidden("Only the assignee and the person who assigned this task can comment on it");
        }
        User author = loadUser(actor.id());
        TaskComment comment = new TaskComment();
        comment.setAssignee(assignment);
        comment.setAuthor(author);
        comment.setBody(request.body().trim());
        comment = commentRepository.save(comment);
        Long recipient = assignee ? task.getCreatedBy().getId() : assignment.getUser().getId();
        notificationService.notify(List.of(recipient), NotificationType.TASK_COMMENTED,
                "New comment on " + task.getTitle(), author.getFullName() + ": " + abbreviate(comment.getBody()),
                link(task) + "?assignment=" + assignment.getId());
        return TaskMapper.toActivity(comment);
    }

    // ------------------------------------------------------------------ files

    @Override
    @Transactional
    public TaskAttachmentResponse addTaskFile(AuthUser actor, Long taskId, MultipartFile file) {
        Task task = loadTask(taskId);
        requireManager(actor, task);
        if (attachmentRepository.countByTaskIdAndAssigneeIsNull(taskId) >= MAX_FILES) {
            throw ApiException.badRequest("A task can have at most " + MAX_FILES + " files");
        }
        TaskAttachment saved = storeFiles(task, null, loadUser(actor.id()), List.of(file)).getFirst();
        return TaskMapper.toAttachment(saved, true);
    }

    @Override
    @Transactional
    public TaskAttachmentResponse addSubmissionFile(AuthUser actor, Long assignmentId, MultipartFile file) {
        TaskAssignee assignment = loadAssignment(assignmentId);
        permissionService.requireScope(actor, PermissionModule.TASK);
        if (!isAssignee(actor, assignment)) {
            throw ApiException.forbidden("Only the assignee can add files to their work");
        }
        if (!assignment.getStatus().isOpen()) {
            throw ApiException.badRequest("Files can only be added before the work is submitted");
        }
        if (attachmentRepository.countByAssigneeId(assignmentId) >= MAX_FILES) {
            throw ApiException.badRequest("You can add at most " + MAX_FILES + " files");
        }
        TaskAttachment saved = storeFiles(assignment.getTask(), assignment, loadUser(actor.id()), List.of(file)).getFirst();
        return TaskMapper.toAttachment(saved, true);
    }

    @Override
    @Transactional(readOnly = true)
    public Attachment attachment(AuthUser actor, Long attachmentId) {
        TaskAttachment file = loadAttachment(attachmentId);
        if (file.getAssignee() != null) {
            requireAssignmentVisible(actor, loadAssignment(file.getAssignee().getId()));
        } else {
            Task task = loadTask(file.getTask().getId());
            visibleAssignments(actor, task, assigneeRepository.findByTaskIdOrderByUserFullNameAsc(task.getId()));
        }
        return new Attachment(fileStorageService.load(file.getStoredName()), file.getFileName(), file.getContentType());
    }

    @Override
    @Transactional
    public void deleteAttachment(AuthUser actor, Long attachmentId) {
        TaskAttachment file = loadAttachment(attachmentId);
        if (!canDeleteFile(actor, file)) {
            throw ApiException.forbidden(file.getAssignee() != null && !file.getAssignee().getStatus().isOpen()
                    ? "Files cannot be removed after the work is submitted" : NO_PERMISSION);
        }
        attachmentRepository.delete(file);
        attachmentRepository.flush();
        fileStorageService.delete(file.getStoredName());
    }

    // ------------------------------------------------------------------ assignee pickers

    @Override
    @Transactional(readOnly = true)
    public TaskAssigneeOptionsResponse assigneeOptions(AuthUser actor) {
        PermissionScope scope = requireAssigner(actor);
        List<TaskAssigneeOptionsResponse.Option> departments = (scope == PermissionScope.ALL
                ? departmentRepository.findAll(Sort.by("name"))
                : actor.departmentId() == null ? List.<Department>of()
                : departmentRepository.findById(actor.departmentId()).map(List::of).orElse(List.of()))
                .stream().filter(Department::isActive)
                .map(d -> new TaskAssigneeOptionsResponse.Option(d.getId(), d.getName())).toList();
        List<TaskAssigneeOptionsResponse.Option> roles = roleRepository
                .findByActiveTrueAndSystemFalseAndLevelGreaterThanOrderByLevelAscNameAsc(actor.roleLevel()).stream()
                .map(r -> new TaskAssigneeOptionsResponse.Option(r.getId(), r.getName())).toList();
        return new TaskAssigneeOptionsResponse(departments, roles);
    }

    @Override
    @Transactional(readOnly = true)
    public AssignableUsersResponse assignableUsers(AuthUser actor, String search, Long departmentId, Long roleId) {
        PermissionScope scope = requireAssigner(actor);
        List<Specification<User>> filters = assignableFilters(actor, scope);
        if (departmentId != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("department").get("id"), departmentId));
        }
        if (roleId != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("role").get("id"), roleId));
        }
        if (StringUtils.hasText(search)) {
            String like = like(search);
            filters.add((root, query, cb) -> cb.or(cb.like(cb.lower(root.get("fullName")), like),
                    cb.like(root.get("mobile"), like)));
        }
        Page<User> page = userRepository.findAll(Specification.allOf(filters),
                PageRequest.of(0, ASSIGNABLE_PAGE_SIZE, Sort.by("fullName")));
        return new AssignableUsersResponse(page.getTotalElements(), page.getContent().stream().map(TaskMapper::person).toList());
    }

    // ------------------------------------------------------------------ reminders

    @Override
    @Transactional
    public int remindOverdue() {
        List<TaskAssignee> due = assigneeRepository.findOverdueToRemind(TaskStatus.OPEN, today());
        Instant now = clock.instant();
        Map<Task, List<TaskAssignee>> byTask = due.stream()
                .collect(Collectors.groupingBy(TaskAssignee::getTask, LinkedHashMap::new, Collectors.toList()));
        byTask.forEach((task, rows) -> {
            notificationService.notify(rows.stream().map(a -> a.getUser().getId()).toList(), NotificationType.TASK_OVERDUE,
                    "Task overdue: " + task.getTitle(),
                    "This task was due " + DATE_FORMAT.format(task.getDueDate()) + ". Finish and submit it soon.",
                    link(task));
            rows.forEach(a -> a.setOverdueNotifiedAt(now));
        });
        assigneeRepository.saveAll(due);
        return due.size();
    }

    // ------------------------------------------------------------------ helpers: access

    /** Needs TASK_ASSIGN and a task scope that reaches other people. */
    private PermissionScope requireAssigner(AuthUser actor) {
        permissionService.require(actor, Permission.TASK_ASSIGN);
        PermissionScope scope = permissionService.requireScope(actor, PermissionModule.TASK);
        if (scope == PermissionScope.SELF) {
            throw ApiException.forbidden("Your role can only see its own tasks, so it cannot assign tasks to others");
        }
        return scope;
    }

    /** Only the creator manages a task, and only while their role can still assign tasks. */
    private void requireManager(AuthUser actor, Task task) {
        if (!isCreator(actor, task)) {
            throw ApiException.forbidden("Only the person who assigned this task can change it");
        }
        permissionService.require(actor, Permission.TASK_ASSIGN);
    }

    private boolean canManage(AuthUser actor, Task task) {
        return isCreator(actor, task) && actor.has(Permission.TASK_ASSIGN);
    }

    private static boolean isCreator(AuthUser actor, Task task) {
        return Objects.equals(task.getCreatedBy().getId(), actor.id());
    }

    private static boolean isAssignee(AuthUser actor, TaskAssignee assignment) {
        return Objects.equals(assignment.getUser().getId(), actor.id());
    }

    /**
     * Assignments of the task the caller may see; throws 403 when the caller may not see the task at all.
     * Creator and _ALL: everyone. _DEPARTMENT: people of the caller's department. Otherwise the caller's own.
     */
    private List<TaskAssignee> visibleAssignments(AuthUser actor, Task task, List<TaskAssignee> all) {
        PermissionScope scope = permissionService.requireScope(actor, PermissionModule.TASK);
        if (isCreator(actor, task) || scope == PermissionScope.ALL) {
            return all;
        }
        List<TaskAssignee> visible = all.stream().filter(a -> covers(actor, scope, a.getUser())).toList();
        boolean creatorInDepartment = scope == PermissionScope.DEPARTMENT && actor.departmentId() != null
                && task.getCreatedBy().getDepartment() != null
                && actor.departmentId().equals(task.getCreatedBy().getDepartment().getId());
        if (visible.isEmpty() && !creatorInDepartment) {
            throw ApiException.forbidden(NO_PERMISSION);
        }
        return visible;
    }

    private void requireAssignmentVisible(AuthUser actor, TaskAssignee assignment) {
        PermissionScope scope = permissionService.requireScope(actor, PermissionModule.TASK);
        if (!isCreator(actor, assignment.getTask()) && !covers(actor, scope, assignment.getUser())) {
            throw ApiException.forbidden(NO_PERMISSION);
        }
    }

    private static boolean covers(AuthUser actor, PermissionScope scope, User user) {
        if (Objects.equals(user.getId(), actor.id())) {
            return scope != PermissionScope.NONE;
        }
        return switch (scope) {
            case ALL -> true;
            case DEPARTMENT -> actor.departmentId() != null && user.getDepartment() != null
                    && actor.departmentId().equals(user.getDepartment().getId());
            case SELF, NONE -> false;
        };
    }

    private boolean canDeleteFile(AuthUser actor, TaskAttachment file) {
        if (!Objects.equals(file.getUploadedBy().getId(), actor.id())) {
            return false;
        }
        return file.getAssignee() == null ? canManage(actor, file.getTask()) : file.getAssignee().getStatus().isOpen();
    }

    // ------------------------------------------------------------------ helpers: assignees

    private record Assignees(List<User> users, Department department, Role role) {
    }

    /** The users a request names, all checked against the caller's scope and rank. */
    private Assignees resolveAssignees(AuthUser actor, TaskAssigneesRequest request) {
        PermissionScope scope = requireAssigner(actor);
        if (request == null || (!request.byUser() && request.departmentId() == null && request.roleId() == null)) {
            throw ApiException.badRequest("Choose who should do this task");
        }
        if (request.byUser()) {
            Set<Long> ids = Set.copyOf(request.userIds());
            List<User> users = userRepository.findAll(
                    (root, query, cb) -> root.get("id").in(ids), Sort.by("fullName"));
            if (users.size() != ids.size()) {
                throw ApiException.notFound("Some of the chosen users do not exist");
            }
            for (User user : users) {
                if (!user.isActive()) {
                    throw ApiException.badRequest(user.getFullName() + " is inactive");
                }
                if (user.getId().equals(actor.id())) {
                    throw ApiException.badRequest("You cannot assign a task to yourself");
                }
                permissionService.checkOutranks(actor, user.getRole(),
                        "You can only assign tasks to people ranked below you (" + user.getFullName() + " is not)");
                if (!covers(actor, scope, user)) {
                    throw ApiException.forbidden(user.getFullName() + " is outside your department");
                }
            }
            return new Assignees(users, null, null);
        }

        Department department = null;
        if (request.departmentId() != null) {
            permissionService.checkDepartmentInScope(actor, PermissionModule.TASK, request.departmentId());
            department = departmentRepository.findById(request.departmentId())
                    .orElseThrow(() -> ApiException.notFound("Department not found"));
        }
        Role role = null;
        if (request.roleId() != null) {
            role = roleRepository.findById(request.roleId()).orElseThrow(() -> ApiException.notFound("Role not found"));
            permissionService.checkOutranks(actor, role, "You can only assign tasks to roles ranked below yours");
        }
        List<Specification<User>> filters = assignableFilters(actor, scope);
        if (department != null) {
            Long departmentId = department.getId();
            filters.add((root, query, cb) -> cb.equal(root.get("department").get("id"), departmentId));
        }
        if (role != null) {
            Long roleId = role.getId();
            filters.add((root, query, cb) -> cb.equal(root.get("role").get("id"), roleId));
        }
        List<User> users = userRepository.findAll(Specification.allOf(filters), Sort.by("fullName"));
        if (users.isEmpty()) {
            throw ApiException.badRequest("Nobody you can assign tasks to matches that choice");
        }
        if (users.size() > MAX_ASSIGNEES) {
            throw ApiException.badRequest("A task can have at most " + MAX_ASSIGNEES + " assignees; narrow the choice");
        }
        return new Assignees(users, department, role);
    }

    /** Active, non-system users ranked below the caller and inside the caller's task scope. */
    private static List<Specification<User>> assignableFilters(AuthUser actor, PermissionScope scope) {
        List<Specification<User>> filters = new ArrayList<>();
        filters.add((root, query, cb) -> cb.isTrue(root.get("active")));
        filters.add((root, query, cb) -> cb.isFalse(root.get("role").get("system")));
        filters.add((root, query, cb) -> cb.greaterThan(root.get("role").get("level"), actor.roleLevel()));
        filters.add((root, query, cb) -> cb.notEqual(root.get("id"), actor.id()));
        if (scope != PermissionScope.ALL) {
            Long departmentId = actor.departmentId();
            filters.add(departmentId == null
                    ? (root, query, cb) -> cb.disjunction()
                    : (root, query, cb) -> cb.equal(root.get("department").get("id"), departmentId));
        }
        return filters;
    }

    private TaskAssignee newAssignment(Task task, User user) {
        TaskAssignee assignment = new TaskAssignee();
        assignment.setTask(task);
        assignment.setUser(user);
        assignment.setStatus(TaskStatus.TODO);
        assignment.setStatusChangedAt(clock.instant());
        return assignment;
    }

    private List<TaskAttachment> storeFiles(Task task, TaskAssignee assignee, User uploader, List<MultipartFile> files) {
        List<String> stored = new ArrayList<>();
        List<TaskAttachment> saved = new ArrayList<>();
        try {
            for (MultipartFile file : files) {
                FileStorageService.StoredFile result = fileStorageService.storeTaskFile(file);
                stored.add(result.storedName());
                TaskAttachment attachment = new TaskAttachment();
                attachment.setTask(task);
                attachment.setAssignee(assignee);
                attachment.setUploadedBy(uploader);
                attachment.setStoredName(result.storedName());
                attachment.setFileName(fileName(file));
                attachment.setContentType(result.contentType());
                attachment.setSizeBytes(file.getSize());
                saved.add(attachmentRepository.save(attachment));
            }
        } catch (RuntimeException ex) {
            stored.forEach(fileStorageService::delete);
            throw ex;
        }
        return saved;
    }

    // ------------------------------------------------------------------ helpers: responses

    private TaskDetailResponse detail(AuthUser actor, Task task) {
        LocalDate today = today();
        List<TaskAssignee> all = assigneeRepository.findByTaskIdOrderByUserFullNameAsc(task.getId());
        List<TaskAssignee> visible = visibleAssignments(actor, task, all);
        List<TaskAttachment> files = attachmentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(task.getId());
        Map<Long, Long> comments = commentCounts(visible.stream().map(TaskAssignee::getId).toList());
        boolean manage = canManage(actor, task);
        List<TaskAssignmentResponse> assignments = visible.stream()
                .map(a -> toAssignment(actor, task, a, files, comments, all.size(), today)).toList();
        List<TaskAttachmentResponse> taskFiles = files.stream().filter(f -> f.getAssignee() == null)
                .map(f -> TaskMapper.toAttachment(f, manage && Objects.equals(f.getUploadedBy().getId(), actor.id())))
                .toList();
        Long mine = visible.stream().filter(a -> isAssignee(actor, a)).map(TaskAssignee::getId).findFirst().orElse(null);
        return TaskMapper.toDetail(task, TaskMapper.progress(visible, today), taskFiles, assignments, mine, manage);
    }

    private TaskAssignmentResponse toAssignment(AuthUser actor, Task task, TaskAssignee a, List<TaskAttachment> files,
                                                Map<Long, Long> comments, int assigneeCount, LocalDate today) {
        boolean assignee = isAssignee(actor, a);
        boolean creator = isCreator(actor, task);
        Set<TaskStatus> moves = !actor.has(Permission.TASK_UPDATE_STATUS) ? EnumSet.noneOf(TaskStatus.class)
                : assignee ? a.getStatus().assigneeMoves()
                : creator ? a.getStatus().assignerMoves()
                : EnumSet.noneOf(TaskStatus.class);
        List<TaskAttachmentResponse> submitted = files.stream()
                .filter(f -> f.getAssignee() != null && f.getAssignee().getId().equals(a.getId()))
                .map(f -> TaskMapper.toAttachment(f, assignee && a.getStatus().isOpen()
                        && Objects.equals(f.getUploadedBy().getId(), actor.id())))
                .toList();
        boolean canAttach = assignee && a.getStatus().isOpen() && submitted.size() < MAX_FILES;
        boolean canRemove = canManage(actor, task) && assigneeCount > 1;
        return TaskMapper.toAssignment(a, today, comments.getOrDefault(a.getId(), 0L), submitted, moves,
                assignee || creator, canAttach, canRemove);
    }

    private Map<Long, Long> commentCounts(Collection<Long> assignmentIds) {
        Map<Long, Long> counts = new HashMap<>();
        if (!assignmentIds.isEmpty()) {
            for (Object[] row : commentRepository.countCommentsByAssignee(assignmentIds)) {
                counts.put((Long) row[0], (Long) row[1]);
            }
        }
        return counts;
    }

    private Map<Long, TaskProgress> progressOf(List<Long> taskIds, LocalDate today) {
        if (taskIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Map<TaskStatus, Long>> counts = new HashMap<>();
        for (Object[] row : assigneeRepository.countByTaskAndStatus(taskIds)) {
            counts.computeIfAbsent((Long) row[0], k -> new HashMap<>()).put((TaskStatus) row[1], (Long) row[2]);
        }
        Map<Long, Long> overdue = new HashMap<>();
        for (Object[] row : assigneeRepository.countOverdueByTask(taskIds, TaskStatus.OPEN, today)) {
            overdue.put((Long) row[0], (Long) row[1]);
        }
        Map<Long, TaskProgress> result = new HashMap<>();
        for (Long id : taskIds) {
            result.put(id, TaskMapper.progress(counts.getOrDefault(id, Map.of()), overdue.getOrDefault(id, 0L)));
        }
        return result;
    }

    // ------------------------------------------------------------------ helpers: loading

    private Task loadTask(Long id) {
        return taskRepository.findDetailedById(id).orElseThrow(() -> ApiException.notFound("Task not found"));
    }

    private TaskAssignee loadAssignment(Long id) {
        return assigneeRepository.findDetailedById(id).orElseThrow(() -> ApiException.notFound("Task not found"));
    }

    private TaskAttachment loadAttachment(Long id) {
        return attachmentRepository.findDetailedById(id).orElseThrow(() -> ApiException.notFound("File not found"));
    }

    private User loadUser(Long id) {
        return userRepository.findDetailedById(id).orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    /** Matches tasks having an assignee that satisfies the condition. */
    private static Specification<Task> hasAssignee(BiFunction<Root<TaskAssignee>, CriteriaBuilder, Predicate> condition) {
        return (root, query, cb) -> {
            Subquery<Long> sub = query.subquery(Long.class);
            Root<TaskAssignee> a = sub.from(TaskAssignee.class);
            sub.select(a.get("id")).where(cb.equal(a.get("task"), root), condition.apply(a, cb));
            return cb.exists(sub);
        };
    }

    private static String link(Task task) {
        return "/tasks/" + task.getId();
    }

    private static String like(String search) {
        return "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private static String abbreviate(String text) {
        return text.length() <= 140 ? text : text.substring(0, 139) + "…";
    }

    private static String fileName(MultipartFile file) {
        String name = StringUtils.getFilename(file.getOriginalFilename());
        name = StringUtils.hasText(name) ? name : "file";
        return name.length() <= 255 ? name : name.substring(name.length() - 255);
    }

    private static String label(TaskStatus status) {
        return status.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
