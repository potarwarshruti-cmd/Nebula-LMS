package com.lms.security.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Standard informational message response")
public record MessageResponse(
        @Schema(example = "Logged out successfully")
        String message,
        @Schema(example = "2026-12-21T18:30:00Z")
        Instant timestamp
) {
    public static MessageResponse of(String message) {
        return new MessageResponse(message, Instant.now());
    }
}
