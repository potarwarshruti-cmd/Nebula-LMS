package com.lms.security.service;

import com.lms.security.dto.request.CreateCourseRequest;
import com.lms.security.dto.response.CourseResponse;
import com.lms.security.entity.Course;
import com.lms.security.entity.User;
import com.lms.security.exception.ResourceNotFoundException;
import com.lms.security.repository.CourseRepository;
import com.lms.security.repository.UserRepository;
import com.lms.security.util.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CourseService {

    private final CourseRepository courseRepository;
    private final UserRepository userRepository;

    public CourseService(CourseRepository courseRepository, UserRepository userRepository) {
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> getAllCourses() {
        return courseRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(CourseResponse::from)
                .toList();
    }

    @Transactional
    public CourseResponse createCourse(CreateCourseRequest request, String instructorEmail) {
        User instructor = userRepository.findByEmailIgnoreCase(SecurityUtils.normalizeEmail(instructorEmail))
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        Course course = new Course(
                request.title().trim(),
                request.description().trim(),
                instructor
        );
        return CourseResponse.from(courseRepository.save(course));
    }

    @Transactional
    public void deleteCourse(Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found with id: " + courseId));
        courseRepository.delete(course);
    }
}
