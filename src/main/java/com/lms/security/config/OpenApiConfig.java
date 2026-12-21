package com.lms.security.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "LMS Security Module API",
                version = "1.0.0",
                description = "Standalone Learning Management System Security Module providing JWT authentication, "
                        + "refresh token management, account locking, and role-based access control."
        )
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Provide a valid JWT access token obtained from /api/auth/login or /api/auth/refresh"
)
public class OpenApiConfig {
}
