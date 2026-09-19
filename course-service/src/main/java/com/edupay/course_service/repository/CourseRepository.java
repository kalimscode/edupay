package com.edupay.course_service.repository;

import com.edupay.course_service.entity.Course;
import com.edupay.course_service.entity.CourseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CourseRepository
        extends JpaRepository<Course, Long> {

    Page<Course> findByStatus(
            CourseStatus status,
            Pageable pageable
    );

    Page<Course> findByInstructorId(
            Long instructorId,
            Pageable pageable
    );

    Page<Course> findByTitleContainingIgnoreCase(
            String title,
            Pageable pageable
    );

    Page<Course> findByStatusAndTitleContainingIgnoreCase(
            CourseStatus status,
            String title,
            Pageable pageable
    );

    Optional<Course> findByIdAndInstructorId(
            Long id,
            Long instructorId
    );

    boolean existsByIdAndInstructorId(
            Long id,
            Long instructorId
    );
}