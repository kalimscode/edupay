package com.edupay.course_service.service;

import com.edupay.course_service.dto.CourseRequest;
import com.edupay.course_service.dto.CourseResponse;

import java.util.List;

public interface CourseService {

    CourseResponse createCourse(CourseRequest request);

    CourseResponse getCourseById(Long id);

    List<CourseResponse> getAllCourses();

    List<CourseResponse> getPublishedCourses();

    CourseResponse updateCourse(Long id, CourseRequest request);

    void deleteCourse(Long id);
}