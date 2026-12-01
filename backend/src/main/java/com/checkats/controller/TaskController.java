package com.checkats.controller;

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
import com.checkats.dto.response.task.TaskStatsResponse;
import com.checkats.dto.response.task.TaskSummaryResponse;
import com.checkats.entity.enums.TaskPriority;
import com.checkats.entity.enums.TaskStatus;
import com.checkats.security.AuthUser;
import com.checkats.service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    /** Opened in the browser; everything else is downloaded. */
    private static final Set<String> INLINE_TYPES = Set.of("application/pdf", "image/png", "image/jpeg");

    private final TaskService taskService;

    @GetMapping("/assigned-to-me")
    public PageResponse<MyTaskResponse> assignedToMe(@AuthenticationPrincipal AuthUser actor,
                                                     @RequestParam(required = false) TaskStatus status,
                                                     @RequestParam(required = false) TaskPriority priority,
                                                     @RequestParam(defaultValue = "false") boolean overdue,
                                                     @RequestParam(required = false) String search,
                                                     @PageableDefault(size = 10, sort = "task.dueDate") Pageable pageable) {
        return taskService.assignedToMe(actor, status, priority, overdue, search, pageable);
    }

    @GetMapping
    public PageResponse<TaskSummaryResponse> list(@AuthenticationPrincipal AuthUser actor,
                                                  @RequestParam(defaultValue = "false") boolean createdByMe,
                                                  @RequestParam(required = false) TaskStatus status,
                                                  @RequestParam(required = false) TaskPriority priority,
                                                  @RequestParam(defaultValue = "false") boolean overdue,
                                                  @RequestParam(required = false) Long departmentId,
                                                  @RequestParam(required = false) String search,
                                                  @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC)
                                                  Pageable pageable) {
        return taskService.list(actor, createdByMe, status, priority, overdue, departmentId, search, pageable);
    }

    @GetMapping("/stats")
    public TaskStatsResponse stats(@AuthenticationPrincipal AuthUser actor) {
        return taskService.stats(actor);
    }

    @GetMapping("/assignee-options")
    public TaskAssigneeOptionsResponse assigneeOptions(@AuthenticationPrincipal AuthUser actor) {
        return taskService.assigneeOptions(actor);
    }

    @GetMapping("/assignable-users")
    public AssignableUsersResponse assignableUsers(@AuthenticationPrincipal AuthUser actor,
                                                   @RequestParam(required = false) String search,
                                                   @RequestParam(required = false) Long departmentId,
                                                   @RequestParam(required = false) Long roleId) {
        return taskService.assignableUsers(actor, search, departmentId, roleId);
    }

    @GetMapping("/{id}")
    public TaskDetailResponse get(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        return taskService.get(actor, id);
    }

    /** Multipart: a JSON part named {@code request} and optional file parts named {@code files}. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public TaskDetailResponse create(@AuthenticationPrincipal AuthUser actor,
                                     @Valid @RequestPart("request") TaskRequest request,
                                     @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return taskService.create(actor, request, files);
    }

    @PutMapping("/{id}")
    public TaskDetailResponse update(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                     @Valid @RequestBody TaskUpdateRequest request) {
        return taskService.update(actor, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        taskService.delete(actor, id);
    }

    @PostMapping("/{id}/assignees")
    public TaskDetailResponse addAssignees(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                           @Valid @RequestBody TaskAssigneesRequest request) {
        return taskService.addAssignees(actor, id, request);
    }

    @PostMapping(value = "/{id}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public TaskAttachmentResponse addTaskFile(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                              @RequestPart("file") MultipartFile file) {
        return taskService.addTaskFile(actor, id, file);
    }

    @DeleteMapping("/assignments/{assignmentId}")
    public TaskDetailResponse removeAssignee(@AuthenticationPrincipal AuthUser actor, @PathVariable Long assignmentId) {
        return taskService.removeAssignee(actor, assignmentId);
    }

    @PostMapping("/assignments/{assignmentId}/status")
    public TaskAssignmentResponse changeStatus(@AuthenticationPrincipal AuthUser actor, @PathVariable Long assignmentId,
                                               @Valid @RequestBody TaskStatusRequest request) {
        return taskService.changeStatus(actor, assignmentId, request);
    }

    @GetMapping("/assignments/{assignmentId}/activity")
    public List<TaskActivityResponse> activity(@AuthenticationPrincipal AuthUser actor, @PathVariable Long assignmentId) {
        return taskService.activity(actor, assignmentId);
    }

    @PostMapping("/assignments/{assignmentId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskActivityResponse comment(@AuthenticationPrincipal AuthUser actor, @PathVariable Long assignmentId,
                                        @Valid @RequestBody TaskCommentRequest request) {
        return taskService.comment(actor, assignmentId, request);
    }

    @PostMapping(value = "/assignments/{assignmentId}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public TaskAttachmentResponse addSubmissionFile(@AuthenticationPrincipal AuthUser actor,
                                                    @PathVariable Long assignmentId,
                                                    @RequestPart("file") MultipartFile file) {
        return taskService.addSubmissionFile(actor, assignmentId, file);
    }

    @GetMapping("/files/{fileId}")
    public ResponseEntity<Resource> file(@AuthenticationPrincipal AuthUser actor, @PathVariable Long fileId) {
        TaskService.Attachment file = taskService.attachment(actor, fileId);
        ContentDisposition disposition = (INLINE_TYPES.contains(file.contentType())
                ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(file.fileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(file.resource());
    }

    @DeleteMapping("/files/{fileId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFile(@AuthenticationPrincipal AuthUser actor, @PathVariable Long fileId) {
        taskService.deleteAttachment(actor, fileId);
    }
}
