package com.checkats.dto.response.task;

import java.time.Instant;

/** @param assignmentId null for files of the task itself */
public record TaskAttachmentResponse(
        Long id,
        Long assignmentId,
        String fileName,
        String contentType,
        long sizeBytes,
        Long uploadedById,
        String uploadedByName,
        Instant createdAt,
        boolean canDelete
) {
}
