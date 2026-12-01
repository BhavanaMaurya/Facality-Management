package com.checkats.mapper;

import com.checkats.dto.response.task.MyTaskResponse;
import com.checkats.dto.response.task.TaskActivityResponse;
import com.checkats.dto.response.task.TaskAssignmentResponse;
import com.checkats.dto.response.task.TaskAttachmentResponse;
import com.checkats.dto.response.task.TaskDetailResponse;
import com.checkats.dto.response.task.TaskPerson;
import com.checkats.dto.response.task.TaskProgress;
import com.checkats.dto.response.task.TaskSummaryResponse;
import com.checkats.entity.Task;
import com.checkats.entity.TaskAssignee;
import com.checkats.entity.TaskAttachment;
import com.checkats.entity.TaskComment;
import com.checkats.entity.User;
import com.checkats.entity.enums.TaskStatus;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

public final class TaskMapper {

    private TaskMapper() {
    }

    public static TaskPerson person(User user) {
        return new TaskPerson(user.getId(), user.getFullName(), user.getRole().getName(),
                user.getDepartment() != null ? user.getDepartment().getName() : null);
    }

    /** "Computer Science · Student", or null when the assignees were picked one by one. */
    public static String audience(Task task) {
        StringJoiner joiner = new StringJoiner(" · ");
        if (task.getTargetDepartment() != null) {
            joiner.add(task.getTargetDepartment().getName());
        }
        if (task.getTargetRole() != null) {
            joiner.add(task.getTargetRole().getName());
        }
        return joiner.length() == 0 ? null : joiner.toString();
    }

    public static TaskProgress progress(List<TaskAssignee> assignments, LocalDate today) {
        Map<TaskStatus, Long> counts = new EnumMap<>(TaskStatus.class);
        long overdue = 0;
        for (TaskAssignee a : assignments) {
            counts.merge(a.getStatus(), 1L, Long::sum);
            if (a.isOverdue(today)) {
                overdue++;
            }
        }
        return progress(counts, overdue);
    }

    public static TaskProgress progress(Map<TaskStatus, Long> counts, long overdue) {
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        return new TaskProgress(total,
                counts.getOrDefault(TaskStatus.TODO, 0L),
                counts.getOrDefault(TaskStatus.IN_PROGRESS, 0L),
                counts.getOrDefault(TaskStatus.SUBMITTED, 0L),
                counts.getOrDefault(TaskStatus.COMPLETED, 0L),
                counts.getOrDefault(TaskStatus.REOPENED, 0L),
                overdue);
    }

    public static TaskSummaryResponse toSummary(Task task, TaskProgress progress) {
        return new TaskSummaryResponse(task.getId(), task.getTitle(), task.getPriority(), task.getDueDate(),
                person(task.getCreatedBy()), audience(task), progress, task.getCreatedAt());
    }

    public static MyTaskResponse toMyTask(TaskAssignee a, LocalDate today) {
        Task task = a.getTask();
        return new MyTaskResponse(a.getId(), task.getId(), task.getTitle(), task.getPriority(), task.getDueDate(),
                a.getStatus(), a.isOverdue(today), person(task.getCreatedBy()), a.getStatusChangedAt(),
                task.getCreatedAt());
    }

    public static TaskAttachmentResponse toAttachment(TaskAttachment file, boolean canDelete) {
        return new TaskAttachmentResponse(file.getId(), file.getAssignee() != null ? file.getAssignee().getId() : null,
                file.getFileName(), file.getContentType(), file.getSizeBytes(), file.getUploadedBy().getId(),
                file.getUploadedBy().getFullName(), file.getCreatedAt(), canDelete);
    }

    public static TaskAssignmentResponse toAssignment(TaskAssignee a, LocalDate today, long commentCount,
                                                      List<TaskAttachmentResponse> files, Set<TaskStatus> moves,
                                                      boolean canComment, boolean canAttach, boolean canRemove) {
        return new TaskAssignmentResponse(a.getId(), a.getTask().getId(), person(a.getUser()), a.getStatus(),
                a.getStatusChangedAt(), a.getSubmittedAt(), a.getCompletedAt(), a.isOverdue(today), commentCount,
                files, moves, canComment, canAttach, canRemove);
    }

    public static TaskDetailResponse toDetail(Task task, TaskProgress progress, List<TaskAttachmentResponse> files,
                                              List<TaskAssignmentResponse> assignments, Long myAssignmentId,
                                              boolean canManage) {
        return new TaskDetailResponse(task.getId(), task.getTitle(), task.getDescription(), task.getPriority(),
                task.getDueDate(), person(task.getCreatedBy()), audience(task), task.getCreatedAt(), task.getUpdatedAt(),
                progress, files, assignments, myAssignmentId, canManage);
    }

    public static TaskActivityResponse toActivity(TaskComment comment) {
        return new TaskActivityResponse(comment.getId(), comment.getAuthor().getId(), comment.getAuthor().getFullName(),
                comment.getBody(), comment.getStatus(), comment.getCreatedAt());
    }
}
