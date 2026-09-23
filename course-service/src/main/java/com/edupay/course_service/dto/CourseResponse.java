package com.edupay.course_service.dto;

import com.edupay.course_service.entity.CourseStatus;

import java.math.BigDecimal;

public record CourseResponse(
        Long id,
        String title,
        String description,
        BigDecimal price,
        Long instructorId,
        CourseStatus status,
        java.time.Instant createdAt,
        java.time.Instant updatedAt
) {
}