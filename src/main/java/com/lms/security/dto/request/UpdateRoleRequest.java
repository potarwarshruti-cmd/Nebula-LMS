package com.lms.security.dto.request;

import com.lms.security.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Admin request payload to update a user's role")
public record UpdateRoleRequest(
        @Schema(example = "INSTRUCTOR")
        @NotNull(message = "Role is required")
        Role role
) {
}
