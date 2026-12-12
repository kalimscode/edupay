package com.edupay.notification_service.dto;

import com.edupay.notification_service.entity.NotificationType;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        Long userId,
        String eventId,
        NotificationType type,
        String title,
        String message,
        LocalDateTime readAt,
        LocalDateTime createdAt
) {
}