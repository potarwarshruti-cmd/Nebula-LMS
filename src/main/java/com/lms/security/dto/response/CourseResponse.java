package com.lms.security.dto.response;

import com.lms.security.entity.Course;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Course details response")
public record CourseResponse(
        @Schema(example = "1")
        Long id,
        @Schema(example = "Spring Security Fundamentals")
        String title,
        @Schema(example = "Comprehensive course covering authentication, JWT, and RBAC in Spring Boot.")
        String description,
        @Schema(example = "2")
        Long instructorId,
        @Schema(example = "Bob Smith")
        String instructorName,
        @Schema(example = "2026-12-21T18:30:00Z")
        Instant createdAt
) {
    public static CourseResponse from(Course course) {
        return new CourseResponse(
                course.getId(),
                course.getTitle(),
                course.getDescription(),
                course.getInstructor().getId(),
                course.getInstructor().getName(),
                course.getCreatedAt()
        );
    }
}
