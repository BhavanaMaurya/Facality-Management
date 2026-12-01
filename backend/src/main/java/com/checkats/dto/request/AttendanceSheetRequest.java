package com.checkats.dto.request;

import com.checkats.entity.enums.AttendanceStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record AttendanceSheetRequest(
        @NotNull(message = "Date is required") LocalDate date,
        @NotEmpty(message = "Mark at least one person") @Size(max = 500, message = "At most 500 people at once")
        List<@Valid Entry> entries
) {

    public record Entry(
            @NotNull(message = "User is required") Long userId,
            @NotNull(message = "Status is required") AttendanceStatus status,
            @Size(max = 255, message = "At most 255 characters") String remark
    ) {
    }
}
