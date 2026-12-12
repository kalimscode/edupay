package com.edupay.enrollment_service.service;

import com.edupay.enrollment_service.dto.EnrollmentResponse;
import com.edupay.enrollment_service.entity.Enrollment;
import com.edupay.enrollment_service.entity.OutboxEvent;
import com.edupay.enrollment_service.event.EnrollmentCreatedEvent;
import com.edupay.enrollment_service.repository.EnrollmentRepository;
import com.edupay.enrollment_service.repository.OutboxEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollmentRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public EnrollmentService(EnrollmentRepository enrollmentRepository,
                             OutboxEventRepository outboxEventRepository,
                             ObjectMapper objectMapper) {
        this.enrollmentRepository = enrollmentRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public EnrollmentResponse createEnrollment(Long userId, Long courseId, Long orderId, Long paymentId) {
        var existing = enrollmentRepository.findByUserIdAndCourseId(userId, courseId);

        if (existing.isPresent()) {
            Enrollment enrollment = existing.get();
            ensureCreatedEvent(enrollment);
            return toResponse(enrollment);
        }

        Enrollment saved = enrollmentRepository.save(
                new Enrollment(userId, courseId, orderId, paymentId)
        );

        saveCreatedEvent(saved);
        return toResponse(saved);
    }

    private void ensureCreatedEvent(Enrollment enrollment) {
        String aggregateId = String.valueOf(enrollment.getId());
        if (!outboxEventRepository.existsByAggregateIdAndEventType(aggregateId, "ENROLLMENT_CREATED")) {
            saveCreatedEvent(enrollment);
        }
    }

    private void saveCreatedEvent(Enrollment enrollment) {
        EnrollmentCreatedEvent event = new EnrollmentCreatedEvent(
                UUID.randomUUID().toString(),
                "ENROLLMENT_CREATED",
                enrollment.getId(),
                enrollment.getUserId(),
                enrollment.getCourseId(),
                enrollment.getOrderId(),
                enrollment.getPaymentId(),
                enrollment.getStatus().name(),
                enrollment.getEnrolledAt(),
                LocalDateTime.now()
        );

        try {
            String payload = objectMapper.writeValueAsString(event);
            outboxEventRepository.save(new OutboxEvent(
                    "ENROLLMENT",
                    String.valueOf(enrollment.getId()),
                    "ENROLLMENT_CREATED",
                    payload
            ));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize enrollment event", e);
        }
    }

    @Transactional(readOnly = true)
    public EnrollmentResponse getEnrollment(Long userId, Long id) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Enrollment not found"));
        if (!enrollment.getUserId().equals(userId)) {
            throw new IllegalArgumentException("You do not have access to this enrollment");
        }
        return toResponse(enrollment);
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> getMyEnrollments(Long userId) {
        return enrollmentRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream().map(this::toResponse).toList();
    }

    private EnrollmentResponse toResponse(Enrollment enrollment) {
        return new EnrollmentResponse(
                enrollment.getId(), enrollment.getUserId(), enrollment.getCourseId(),
                enrollment.getOrderId(), enrollment.getPaymentId(), enrollment.getStatus(),
                enrollment.getEnrolledAt()
        );
    }
}
