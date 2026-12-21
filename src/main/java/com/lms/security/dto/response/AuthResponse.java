package com.lms.security.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Authentication response containing JWT access token, refresh token, and user profile")
public record AuthResponse(
        @Schema(example = "eyJhbGciOiJIUzI1NiJ9...")
        String accessToken,
        @Schema(example = "550e8400-e29b-41d4-a716-446655440000")
        String refreshToken,
        @Schema(example = "Bearer")
        String tokenType,
        @Schema(example = "900")
        long expiresInSeconds,
        UserResponse user
) {
}
