package com.lms.security.dto.request;

import com.lms.security.enums.AccountStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Admin request payload to update a user's account status")
public record UpdateStatusRequest(
        @Schema(example = "INACTIVE")
        @NotNull(message = "Status is required")
        AccountStatus status
) {
}
