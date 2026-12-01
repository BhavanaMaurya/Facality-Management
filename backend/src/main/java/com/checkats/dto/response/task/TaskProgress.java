package com.checkats.dto.response.task;

/** Assignees per status; {@code overdue} counts open work past the due date. */
public record TaskProgress(long total, long todo, long inProgress, long submitted, long completed, long reopened,
                           long overdue) {

    public static final TaskProgress EMPTY = new TaskProgress(0, 0, 0, 0, 0, 0, 0);
}
