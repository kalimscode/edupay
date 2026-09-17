package com.edupay.course_service.controller;

import com.edupay.course_service.dto.ApiResponse;
import com.edupay.course_service.dto.CourseRequest;
import com.edupay.course_service.dto.CourseResponse;
import com.edupay.course_service.entity.CourseStatus;
import com.edupay.course_service.service.CourseService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/courses")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CourseResponse>> createCourse(
            @Valid @RequestBody CourseRequest request
    ) {

        CourseResponse course =
                courseService.createCourse(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        ApiResponse.success(
                                "Course created successfully",
                                course
                        )
                );
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CourseResponse>> getCourse(
            @PathVariable Long id
    ) {

        CourseResponse course =
                courseService.getCourseById(id);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Course retrieved successfully",
                        course
                )
        );
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<ApiResponse<CourseResponse>> publishCourse(
            @PathVariable Long id
    ) {

        CourseResponse course =
                courseService.publishCourse(id);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Course published successfully",
                        course
                )
        );
    }
    @PutMapping("/{id}")
    public ResponseEntity<CourseResponse> updateCourse(
            @PathVariable Long id,
            @Valid @RequestBody CourseRequest request
    ) {
        return ResponseEntity.ok(
                courseService.updateCourse(id, request)
        );
    }
    @GetMapping
    public ResponseEntity<ApiResponse<Page<CourseResponse>>> searchCourses(

            @RequestParam(required = false)
            String search,

            @RequestParam(required = false)
            CourseStatus status,

            @PageableDefault(
                    size = 20,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable
    ) {

        Page<CourseResponse> courses =
                courseService.searchCourses(
                        search,
                        status,
                        pageable
                );

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Courses retrieved successfully",
                        courses
                )
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCourse(
            @PathVariable Long id
    ) {
        courseService.deleteCourse(id);

        return ResponseEntity.noContent().build();
    }
}