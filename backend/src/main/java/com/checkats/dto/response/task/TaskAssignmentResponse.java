package com.checkats.dto.response.task;

import com.checkats.entity.enums.TaskStatus;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public record TaskAssignmentResponse(
        Long id,
        Long taskId,
        TaskPerson assignee,
        TaskStatus status,
        Instant statusChangedAt,
        Instant submittedAt,
        Instant completedAt,
        boolean overdue,
        long commentCount,
        /** Files the assignee submitted. */
        List<TaskAttachmentResponse> attachments,
        /** Statuses the caller may move this assignment to now. */
        Set<TaskStatus> allowedStatuses,
        boolean canComment,
        boolean canAttach,
        boolean canRemove
) {
}
