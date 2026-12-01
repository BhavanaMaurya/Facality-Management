package com.checkats.dto.response.task;

import com.checkats.entity.enums.TaskStatus;

import java.time.Instant;

/** A comment ({@code status} null) or a status change with an optional remark in {@code body}. */
public record TaskActivityResponse(Long id, Long authorId, String authorName, String body, TaskStatus status,
                                   Instant createdAt) {
}
