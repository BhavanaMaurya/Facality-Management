package com.checkats.dto.request;

import com.checkats.entity.enums.RoleCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * @param permissions permission codes; on create null means none, on update null leaves them unchanged
 */
public record RoleRequest(
        @NotBlank(message = "Name is required") @Size(max = 60) String name,
        @NotBlank(message = "Code is required")
        @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]{1,29}$",
                message = "Code must be 2-30 letters, numbers or '_', starting with a letter")
        String code,
        @Size(max = 500) String description,
        @NotNull(message = "Level is required")
        @Min(value = 1, message = "Level must be at least 1") @Max(value = 99, message = "Level must be at most 99")
        Integer level,
        @NotNull(message = "Requires department is required") Boolean requiresDepartment,
        @NotNull(message = "One per department is required") Boolean onePerDepartment,
        @NotNull(message = "Category is required") RoleCategory category,
        List<String> permissions
) {
}
