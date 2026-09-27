package com.edupay.enrollment_service.dto;

import com.edupay.enrollment_service.entity.EnrollmentStatus;

import java.time.LocalDateTime;

public record EnrollmentResponse(
        Long id,
        Long userId,
        Long courseId,
        Long orderId,
        Long paymentId,
        EnrollmentStatus status,
        LocalDateTime enrolledAt
) {
}