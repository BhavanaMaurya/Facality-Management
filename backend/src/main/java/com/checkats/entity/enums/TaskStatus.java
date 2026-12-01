package com.checkats.entity.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Status of one assignee's work: {@code TODO → IN_PROGRESS → SUBMITTED → COMPLETED}, or back to {@code REOPENED}.
 */
public enum TaskStatus {
    TODO,
    IN_PROGRESS,
    SUBMITTED,
    COMPLETED,
    REOPENED;

    /** Still waiting for the assignee; such work is overdue once the due date has passed. */
    public static final Set<TaskStatus> OPEN = EnumSet.of(TODO, IN_PROGRESS, REOPENED);

    public boolean isOpen() {
        return OPEN.contains(this);
    }

    /** Moves the assignee may make. */
    public Set<TaskStatus> assigneeMoves() {
        return switch (this) {
            case TODO, REOPENED -> EnumSet.of(IN_PROGRESS);
            case IN_PROGRESS -> EnumSet.of(SUBMITTED);
            case SUBMITTED, COMPLETED -> EnumSet.noneOf(TaskStatus.class);
        };
    }

    /** Moves the person who assigned the task may make. Work handed in outside the app can be completed directly. */
    public Set<TaskStatus> assignerMoves() {
        return switch (this) {
            case TODO, IN_PROGRESS, REOPENED -> EnumSet.of(COMPLETED);
            case SUBMITTED -> EnumSet.of(COMPLETED, REOPENED);
            case COMPLETED -> EnumSet.of(REOPENED);
        };
    }
}
