package com.checkats.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** New temporary password set by an admin; the user must change it at next login. */
public record ResetPasswordRequest(
        @NotBlank(message = "Password is required")
        @Pattern(regexp = ValidationPatterns.STRONG_PASSWORD, message = ValidationPatterns.STRONG_PASSWORD_MESSAGE)
        String password
) {
}
