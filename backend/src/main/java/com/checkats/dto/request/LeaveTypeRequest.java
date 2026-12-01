package com.checkats.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record LeaveTypeRequest(
        @NotBlank(message = "Name is required") @Size(max = 60) String name,
        @NotBlank(message = "Code is required")
        @Pattern(regexp = "^[A-Za-z0-9_-]{2,20}$", message = "Code must be 2-20 letters, numbers, '-' or '_'")
        String code,
        @Size(max = 500) String description,
        @NotNull(message = "Paid flag is required") Boolean paid,
        /** Paid types: most unused days carried into the next year; null or 0 = none. */
        @DecimalMin(value = "0", message = "Cannot be negative")
        @DecimalMax(value = "366", message = "At most 366 days")
        @Digits(integer = 3, fraction = 1, message = "Use whole or half days")
        BigDecimal carryForwardMax,
        /** Paid types: must be used up before unpaid leave can be taken. */
        Boolean useBeforeUnpaid,
        /**
         * Paid types: roles that can take this leave and how many days are credited to them each month; roles left
         * out cannot take it. Ignored for unpaid types, which every role may take without a balance.
         */
        @NotNull(message = "Quotas are required") List<@Valid Quota> quotas
) {

    public record Quota(
            @NotNull(message = "Role is required") Long roleId,
            /** Days credited per month. */
            @NotNull(message = "Days are required")
            @DecimalMin(value = "0.5", message = "At least half a day")
            @DecimalMax(value = "31", message = "At most 31 days a month")
            @Digits(integer = 2, fraction = 1, message = "Use whole or half days")
            BigDecimal days
    ) {
    }
}
