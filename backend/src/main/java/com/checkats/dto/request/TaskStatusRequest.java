package com.checkats.dto.request;

import com.checkats.entity.enums.TaskStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** @param remark required when reopening, optional otherwise */
public record TaskStatusRequest(@NotNull TaskStatus status, @Size(max = 2000) String remark) {
}
