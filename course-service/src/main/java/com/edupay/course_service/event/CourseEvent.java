package com.edupay.course_service.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CourseEvent(
        String eventId,
        String eventType,
        Long courseId,
        String title,
        BigDecimal price,
        Long instructorId,
        com.edupay.course_service.entity.CourseStatus status,
        LocalDateTime occurredAt
) {
}