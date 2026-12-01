package com.checkats.dto.request;

import com.checkats.entity.enums.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * A new task. Assignees are either {@code userIds}, or everyone matching {@code departmentId} and/or {@code roleId}
 * (expanded to users now; people who join later are not added).
 */
public record TaskRequest(
        @NotBlank @Size(max = 150) String title,
        @Size(max = 4000) String description,
        @NotNull LocalDate dueDate,
        @NotNull TaskPriority priority,
        @Size(max = 1000) List<Long> userIds,
        Long departmentId,
        Long roleId
) {

    public TaskAssigneesRequest assignees() {
        return new TaskAssigneesRequest(userIds, departmentId, roleId);
    }
}
