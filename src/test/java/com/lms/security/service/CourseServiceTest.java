package com.lms.security.service;

import com.lms.security.dto.request.CreateCourseRequest;
import com.lms.security.dto.response.CourseResponse;
import com.lms.security.entity.Course;
import com.lms.security.entity.User;
import com.lms.security.enums.Role;
import com.lms.security.exception.ResourceNotFoundException;
import com.lms.security.repository.CourseRepository;
import com.lms.security.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    @Mock
    private CourseRepository courseRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CourseService courseService;

    @Test
    void createCourse_shouldPersistAndReturnCourseResponse() {
        User instructor = new User("Dr. Bob", "bob@lms.edu", "encoded", Role.INSTRUCTOR);
        instructor.setId(2L);
        Course saved = new Course("Java Security", "Deep dive into Spring Security 6.", instructor);
        saved.setId(10L);
        saved.setCreatedAt(Instant.now());

        when(userRepository.findByEmailIgnoreCase("bob@lms.edu")).thenReturn(Optional.of(instructor));
        when(courseRepository.save(any(Course.class))).thenReturn(saved);

        CourseResponse response = courseService.createCourse(
                new CreateCourseRequest("Java Security", "Deep dive into Spring Security 6."),
                "bob@lms.edu"
        );

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.title()).isEqualTo("Java Security");
        assertThat(response.instructorName()).isEqualTo("Dr. Bob");
    }

    @Test
    void getAllCourses_shouldReturnMappedCourses() {
        User instructor = new User("Dr. Bob", "bob@lms.edu", "encoded", Role.INSTRUCTOR);
        instructor.setId(2L);
        Course course = new Course("Java Security", "Deep dive into Spring Security 6.", instructor);
        course.setId(10L);
        course.setCreatedAt(Instant.now());

        when(courseRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(course));

        List<CourseResponse> courses = courseService.getAllCourses();

        assertThat(courses).hasSize(1);
        assertThat(courses.get(0).title()).isEqualTo("Java Security");
    }

    @Test
    void deleteCourse_shouldThrowWhenMissing() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> courseService.deleteCourse(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteCourse_shouldDeleteExistingCourse() {
        User instructor = new User("Dr. Bob", "bob@lms.edu", "encoded", Role.INSTRUCTOR);
        Course course = new Course("Java Security", "Deep dive into Spring Security 6.", instructor);
        course.setId(10L);
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));

        courseService.deleteCourse(10L);

        verify(courseRepository).delete(course);
    }
}
