package com.checkats.dto.response.task;

import java.util.List;

/** @param total everyone matching; {@code users} holds the first page only */
public record AssignableUsersResponse(long total, List<TaskPerson> users) {
}
