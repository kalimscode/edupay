package com.edupay.enrollment_service.controller;

import com.edupay.enrollment_service.dto.EnrollmentResponse;
import com.edupay.enrollment_service.service.EnrollmentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/enrollments")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;

    public EnrollmentController(
            EnrollmentService enrollmentService
    ) {
        this.enrollmentService = enrollmentService;
    }

    @PostMapping
    public ResponseEntity<EnrollmentResponse> createEnrollment(
            @RequestHeader("X-User-Id")
            Long userId,

            @RequestParam
            Long courseId,

            @RequestParam
            Long orderId,

            @RequestParam
            Long paymentId
    ) {

        return ResponseEntity.ok(
                enrollmentService.createEnrollment(
                        userId,
                        courseId,
                        orderId,
                        paymentId
                )
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<EnrollmentResponse> getEnrollment(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                enrollmentService.getEnrollment(id)
        );
    }

    @GetMapping("/me")
    public ResponseEntity<List<EnrollmentResponse>> getMyEnrollments(
            @RequestHeader("X-User-Id")
            Long userId
    ) {

        return ResponseEntity.ok(
                enrollmentService.getMyEnrollments(userId)
        );
    }
}