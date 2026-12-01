package com.checkats.dto.request;

import jakarta.validation.constraints.Size;

import java.util.List;

/** Who gets a task: the listed users, or everyone matching the department and/or role. */
public record TaskAssigneesRequest(
        @Size(max = 1000) List<Long> userIds,
        Long departmentId,
        Long roleId
) {

    public boolean byUser() {
        return userIds != null && !userIds.isEmpty();
    }
}
