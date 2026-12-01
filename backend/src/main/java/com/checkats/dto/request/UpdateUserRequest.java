package com.checkats.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateUserRequest(
        @NotBlank(message = "Full name is required") @Size(max = 100) String fullName,
        @NotBlank(message = "Mobile number is required")
        @Pattern(regexp = ValidationPatterns.MOBILE, message = ValidationPatterns.MOBILE_MESSAGE)
        String mobile,
        @Email(message = "Email is invalid") @Size(max = 150) String email,
        @NotNull(message = "Role is required") Long roleId,
        /** Required when the role requires a department. */
        Long departmentId,
        /** Leave accrues from this month; defaults to today on create and is kept unchanged on update when null. */
        LocalDate joiningDate
) {
}
