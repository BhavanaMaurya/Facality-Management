package com.checkats.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DepartmentRequest(
        @NotBlank(message = "Name is required") @Size(max = 100) String name,
        @NotBlank(message = "Code is required")
        @Pattern(regexp = "^[A-Za-z0-9_-]{2,20}$", message = "Code must be 2-20 letters, numbers, '-' or '_'")
        String code,
        @Size(max = 500) String description
) {
}
