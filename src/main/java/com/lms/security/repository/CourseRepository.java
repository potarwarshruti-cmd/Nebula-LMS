package com.lms.security.repository;

import com.lms.security.entity.Course;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourseRepository extends JpaRepository<Course, Long> {

    @EntityGraph(attributePaths = "instructor")
    List<Course> findAllByOrderByCreatedAtDesc();
}
