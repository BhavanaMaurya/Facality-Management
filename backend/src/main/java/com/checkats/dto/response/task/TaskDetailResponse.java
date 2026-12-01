package com.checkats.dto.response.task;

import com.checkats.entity.enums.TaskPriority;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record TaskDetailResponse(
        Long id,
        String title,
        String description,
        TaskPriority priority,
        LocalDate dueDate,
        TaskPerson createdBy,
        String audience,
        Instant createdAt,
        Instant updatedAt,
        /** Over the assignments the caller can see. */
        TaskProgress progress,
        /** Files of the task itself. */
        List<TaskAttachmentResponse> attachments,
        /** Everyone for the creator and _ALL scope; people in the caller's department for _DEPARTMENT; else only the caller. */
        List<TaskAssignmentResponse> assignments,
        /** The caller's own assignment, if the task is assigned to them. */
        Long myAssignmentId,
        /** The caller created the task and may edit it, add or remove assignees and files, or delete it. */
        boolean canManage
) {
}
