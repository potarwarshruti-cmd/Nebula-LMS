package com.lms.security.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload to create a new course")
public record CreateCourseRequest(
        @Schema(example = "Spring Security Fundamentals")
        @NotBlank(message = "Course title is required")
        @Size(min = 3, max = 150, message = "Title must be between 3 and 150 characters")
        String title,

        @Schema(example = "Comprehensive course covering authentication, JWT, and RBAC in Spring Boot.")
        @NotBlank(message = "Course description is required")
        @Size(min = 10, max = 1000, message = "Description must be between 10 and 1000 characters")
        String description
) {
}
