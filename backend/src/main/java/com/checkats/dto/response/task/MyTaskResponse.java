package com.checkats.dto.response.task;

import com.checkats.entity.enums.TaskPriority;
import com.checkats.entity.enums.TaskStatus;

import java.time.Instant;
import java.time.LocalDate;

/** A task assigned to the caller, with the caller's own status. */
public record MyTaskResponse(
        Long assignmentId,
        Long taskId,
        String title,
        TaskPriority priority,
        LocalDate dueDate,
        TaskStatus status,
        boolean overdue,
        TaskPerson createdBy,
        Instant statusChangedAt,
        Instant createdAt
) {
}
