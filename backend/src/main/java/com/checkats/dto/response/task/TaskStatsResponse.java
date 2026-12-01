package com.checkats.dto.response.task;

/**
 * Dashboard counts.
 *
 * @param assignedOpen    tasks assigned to the caller still to do
 * @param assignedOverdue of those, past the due date
 * @param dueSoon         of those, due within the next 3 days (today included)
 * @param toReview        submitted work on tasks the caller assigned
 * @param createdOverdue  overdue work on tasks the caller assigned
 */
public record TaskStatsResponse(long assignedOpen, long assignedOverdue, long dueSoon, long toReview,
                                long createdOverdue) {
}
