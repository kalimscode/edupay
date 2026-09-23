package com.edupay.course_service.controller;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RequestHeader;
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
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CourseResponse> createCourse(
            @Valid @RequestBody CourseRequest request,
            @RequestHeader(
                    HttpHeaders.AUTHORIZATION
            ) String authorization
    ) {

        String accessToken =
                authorization.substring(7);

        CourseResponse response =
                courseService.createCourse(
                        request,
                        accessToken
                );

        return ApiResponse.success(
                "Course created successfully",
                response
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
    public ApiResponse<CourseResponse> publishCourse(
            @PathVariable Long id,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization
    ) {

        String accessToken =
                authorization.substring(7);

        CourseResponse response =
                courseService.publishCourse(
                        id,
                        accessToken
                );

        return ApiResponse.success(
                "Course published successfully",
                response
        );
    }
    @PutMapping("/{id}")
    public ApiResponse<CourseResponse> updateCourse(
            @PathVariable Long id,
            @Valid @RequestBody CourseRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization
    ) {

        String accessToken =
                authorization.substring(7);

        CourseResponse response =
                courseService.updateCourse(
                        id,
                        request,
                        accessToken
                );

        return ApiResponse.success(
                "Course updated successfully",
                response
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
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<CourseResponse>>> search(
            @RequestParam String q
    ) {

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Courses found successfully",
                        courseService.searchCourses(q)
                )
        );
    }
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCourse(
            @PathVariable Long id,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization
    ) {

        String accessToken =
                authorization.substring(7);

        courseService.deleteCourse(
                id,
                accessToken
        );
    }}