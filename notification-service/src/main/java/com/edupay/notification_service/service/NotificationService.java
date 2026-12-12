package com.edupay.notification_service.service;

import com.edupay.notification_service.dto.NotificationResponse;
import com.edupay.notification_service.entity.Notification;
import com.edupay.notification_service.entity.NotificationType;
import com.edupay.notification_service.repository.NotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository repository;

    public NotificationService(
            NotificationRepository repository
    ) {
        this.repository = repository;
    }

    @Transactional
    public NotificationResponse createEnrollmentNotification(
            String eventId,
            Long enrollmentId,
            Long userId,
            Long courseId
    ) {

        var existing =
                repository.findByEventId(eventId);

        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        Notification notification =
                new Notification(
                        userId,
                        eventId,
                        NotificationType.ENROLLMENT_CREATED,
                        "Course enrollment successful",
                        "You have successfully enrolled in course "
                                + courseId
                                + ". Enrollment ID: "
                                + enrollmentId
                );

        Notification saved =
                repository.save(notification);

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getMyNotifications(
            Long userId
    ) {

        return repository
                .findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public NotificationResponse markRead(
            Long userId,
            Long notificationId
    ) {

        Notification notification =
                repository
                        .findByIdAndUserId(
                                notificationId,
                                userId
                        )
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Notification not found"
                                )
                        );

        notification.markRead();

        return toResponse(
                repository.save(notification)
        );
    }

    private NotificationResponse toResponse(
            Notification notification
    ) {

        return new NotificationResponse(
                notification.getId(),
                notification.getUserId(),
                notification.getEventId(),
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getReadAt(),
                notification.getCreatedAt()
        );
    }
}