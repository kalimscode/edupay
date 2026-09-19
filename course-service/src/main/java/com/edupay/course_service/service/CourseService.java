package com.edupay.course_service.service;

import com.edupay.course_service.dto.CourseRequest;
import com.edupay.course_service.dto.CourseResponse;
import com.edupay.course_service.entity.CourseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CourseService {

    CourseResponse createCourse(
            CourseRequest request,
            String accessToken
    );

    CourseResponse getCourseById(Long id);

    Page<CourseResponse> searchCourses(
            String search,
            CourseStatus status,
            Pageable pageable
    );

    CourseResponse updateCourse(
            Long id,
            CourseRequest request,
            String accessToken
    );

    CourseResponse publishCourse(
            Long id,
            String accessToken
    );

    void deleteCourse(
            Long id,
            String accessToken
    );
}