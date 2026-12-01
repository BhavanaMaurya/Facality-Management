package com.checkats.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record LeaveApplyRequest(
        @NotNull(message = "Leave type is required") Long leaveTypeId,
        @NotNull(message = "From date is required") LocalDate fromDate,
        @NotNull(message = "To date is required") LocalDate toDate,
        /** Allowed only when from and to are the same day. */
        boolean halfDay,
        @NotBlank(message = "Reason is required") @Size(max = 1000) String reason
) {
}
