package com.checkats.dto.response.task;

import java.util.List;

/** Departments and roles the caller may assign to; one department only for _DEPARTMENT scope. */
public record TaskAssigneeOptionsResponse(List<Option> departments, List<Option> roles) {

    public record Option(Long id, String name) {
    }
}
