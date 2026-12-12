package com.edupay.enrollment_service.event;

import java.time.LocalDateTime;

public record EnrollmentCreatedEvent(
        String eventId,
        String eventType,
        Long enrollmentId,
        Long userId,
        Long courseId,
        Long orderId,
        Long paymentId,
        String status,
        LocalDateTime enrolledAt,
        LocalDateTime occurredAt
) {
}