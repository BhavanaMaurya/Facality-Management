package com.checkats.dto.response.task;

import com.checkats.entity.enums.TaskPriority;

import java.time.Instant;
import java.time.LocalDate;

/** A row of the task list. {@code audience} names the department/role the task went to, or null when picked by user. */
public record TaskSummaryResponse(
        Long id,
        String title,
        TaskPriority priority,
        LocalDate dueDate,
        TaskPerson createdBy,
        String audience,
        TaskProgress progress,
        Instant createdAt
) {
}
