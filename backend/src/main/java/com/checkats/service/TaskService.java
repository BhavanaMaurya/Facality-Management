package com.checkats.service;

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
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Task assignment (§6.3). Assigning needs {@code TASK_ASSIGN} plus a {@code _DEPARTMENT} or {@code _ALL} task scope, and
 * only reaches people ranked below the caller. Assignees move their own work forward and the creator completes or
 * reopens it, both with {@code TASK_UPDATE_STATUS}.
 */
public interface TaskService {

    /** Tasks assigned to the caller. {@code overdue = true} keeps only open work past its due date. */
    PageResponse<MyTaskResponse> assignedToMe(AuthUser actor, TaskStatus status, TaskPriority priority, boolean overdue,
                                              String search, Pageable pageable);

    /**
     * Tasks the caller created ({@code createdByMe}) or, otherwise, every task inside the task scope.
     * {@code status} keeps tasks with at least one assignee in that status.
     */
    PageResponse<TaskSummaryResponse> list(AuthUser actor, boolean createdByMe, TaskStatus status, TaskPriority priority,
                                           boolean overdue, Long departmentId, String search, Pageable pageable);

    TaskDetailResponse get(AuthUser actor, Long id);

    TaskDetailResponse create(AuthUser actor, TaskRequest request, List<MultipartFile> files);

    TaskDetailResponse update(AuthUser actor, Long id, TaskUpdateRequest request);

    void delete(AuthUser actor, Long id);

    TaskDetailResponse addAssignees(AuthUser actor, Long id, TaskAssigneesRequest request);

    TaskDetailResponse removeAssignee(AuthUser actor, Long assignmentId);

    TaskAssignmentResponse changeStatus(AuthUser actor, Long assignmentId, TaskStatusRequest request);

    List<TaskActivityResponse> activity(AuthUser actor, Long assignmentId);

    TaskActivityResponse comment(AuthUser actor, Long assignmentId, TaskCommentRequest request);

    /** A file of the task itself; creator only. */
    TaskAttachmentResponse addTaskFile(AuthUser actor, Long taskId, MultipartFile file);

    /** A file the assignee hands in with their work; only while the work is open. */
    TaskAttachmentResponse addSubmissionFile(AuthUser actor, Long assignmentId, MultipartFile file);

    Attachment attachment(AuthUser actor, Long attachmentId);

    void deleteAttachment(AuthUser actor, Long attachmentId);

    TaskAssigneeOptionsResponse assigneeOptions(AuthUser actor);

    /** People the caller may assign tasks to, optionally narrowed by name, department or role. */
    AssignableUsersResponse assignableUsers(AuthUser actor, String search, Long departmentId, Long roleId);

    TaskStatsResponse stats(AuthUser actor);

    /** Sends one reminder per assignment that became overdue; returns how many were sent. */
    int remindOverdue();

    record Attachment(Resource resource, String fileName, String contentType) {
    }
}
