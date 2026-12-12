package com.edupay.notification_service.service;

import com.edupay.notification_service.entity.Notification;
import com.edupay.notification_service.entity.NotificationType;
import com.edupay.notification_service.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceIdempotencyTest {

    @Mock
    private NotificationRepository repository;

    @InjectMocks
    private NotificationService service;

    @Test
    void duplicateEnrollmentEventReturnsExistingNotificationWithoutSavingAgain() {
        Notification existing = new Notification(
                42L,
                "enrollment-event-1",
                NotificationType.ENROLLMENT_CREATED,
                "Course enrollment successful",
                "Already created"
        );

        when(repository.findByEventId("enrollment-event-1"))
                .thenReturn(Optional.of(existing));

        var response = service.createEnrollmentNotification(
                "enrollment-event-1",
                100L,
                42L,
                200L
        );

        assertEquals("enrollment-event-1", response.eventId());
        assertEquals(42L, response.userId());
        verify(repository, never()).save(any(Notification.class));
    }

    @Test
    void markReadLooksUpNotificationByBothIdAndOwner() {
        when(repository.findByIdAndUserId(9L, 42L))
                .thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class,
                () -> service.markRead(42L, 9L));

        verify(repository).findByIdAndUserId(9L, 42L);
        verify(repository, never()).findById(9L);
    }
}
