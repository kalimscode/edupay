package com.edupay.course_service.repository;

import com.edupay.course_service.entity.Course;
import com.edupay.course_service.entity.CourseStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourseRepository extends JpaRepository<Course, Long> {

    List<Course> findByStatus(CourseStatus status);

    List<Course> findByInstructorId(Long instructorId);
}