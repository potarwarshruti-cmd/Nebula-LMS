package com.lms.security.dto.response;

import com.lms.security.entity.User;
import com.lms.security.enums.AccountStatus;
import com.lms.security.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Public user representation without sensitive credentials")
public record UserResponse(
        @Schema(example = "1")
        Long id,
        @Schema(example = "Alice Johnson")
        String name,
        @Schema(example = "alice.johnson@lms.edu")
        String email,
        @Schema(example = "STUDENT")
        Role role,
        @Schema(example = "ACTIVE")
        AccountStatus status,
        @Schema(example = "false")
        boolean accountLocked,
        @Schema(example = "2026-12-21T18:30:00Z")
        Instant createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getStatus(),
                user.isAccountLocked(),
                user.getCreatedAt()
        );
    }
}
