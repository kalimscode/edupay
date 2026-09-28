package com.edupay.enrollment_service.service;

import com.edupay.enrollment_service.dto.EnrollmentResponse;
import com.edupay.enrollment_service.entity.Enrollment;
import com.edupay.enrollment_service.repository.EnrollmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollmentRepository;

    public EnrollmentService(
            EnrollmentRepository enrollmentRepository
    ) {
        this.enrollmentRepository = enrollmentRepository;
    }

    @Transactional
    public EnrollmentResponse createEnrollment(
            Long userId,
            Long courseId,
            Long orderId,
            Long paymentId
    ) {

        var existingByPayment =
                enrollmentRepository.findByPaymentId(paymentId);

        if (existingByPayment.isPresent()) {
            return toResponse(existingByPayment.get());
        }

        var existingByOrder =
                enrollmentRepository.findByOrderId(orderId);

        if (existingByOrder.isPresent()
                && existingByOrder.get().getCourseId().equals(courseId)) {
            return toResponse(existingByOrder.get());
        }

        var existingByUserCourse =
                enrollmentRepository.findByUserIdAndCourseId(
                        userId,
                        courseId
                );

        if (existingByUserCourse.isPresent()) {
            return toResponse(existingByUserCourse.get());
        }

        Enrollment enrollment =
                new Enrollment(
                        userId,
                        courseId,
                        orderId,
                        paymentId
                );

        Enrollment saved =
                enrollmentRepository.save(enrollment);

        return toResponse(saved);
    }
    @Transactional(readOnly = true)
    public EnrollmentResponse getEnrollment(
            Long id
    ) {

        Enrollment enrollment =
                enrollmentRepository.findById(id)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Enrollment not found"
                                )
                        );

        return toResponse(enrollment);
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> getMyEnrollments(
            Long userId
    ) {

        return enrollmentRepository
                .findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private EnrollmentResponse toResponse(
            Enrollment enrollment
    ) {

        return new EnrollmentResponse(
                enrollment.getId(),
                enrollment.getUserId(),
                enrollment.getCourseId(),
                enrollment.getOrderId(),
                enrollment.getPaymentId(),
                enrollment.getStatus(),
                enrollment.getEnrolledAt()
        );
    }
}