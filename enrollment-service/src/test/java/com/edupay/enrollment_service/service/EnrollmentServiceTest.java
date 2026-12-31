package com.edupay.enrollment_service.service;

import com.edupay.enrollment_service.entity.Enrollment;
import com.edupay.enrollment_service.repository.EnrollmentRepository;
import com.edupay.enrollment_service.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EnrollmentServiceTest {

    @Test
    void duplicateOrderPaidEventDoesNotEnrollTwice() {
        EnrollmentRepository enrollments = mock(EnrollmentRepository.class);
        OutboxEventRepository outbox = mock(OutboxEventRepository.class);
        Enrollment existing = new Enrollment(42L, 5L, 7L, 3L);
        ReflectionTestUtils.setField(existing, "id", 11L);
        when(enrollments.findByUserIdAndCourseId(42L, 5L)).thenReturn(Optional.of(existing));
        when(outbox.existsByAggregateIdAndEventType("11", "ENROLLMENT_CREATED")).thenReturn(true);

        new EnrollmentService(enrollments, outbox, new ObjectMapper()).createEnrollment(42L, 5L, 7L, 3L);

        verify(enrollments, never()).save(any());
        verify(outbox, never()).save(any());
    }
}
