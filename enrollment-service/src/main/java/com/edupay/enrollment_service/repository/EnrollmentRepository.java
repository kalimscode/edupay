package com.edupay.enrollment_service.repository;

import com.edupay.enrollment_service.entity.Enrollment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository
        extends JpaRepository<Enrollment, Long> {

    Optional<Enrollment> findByUserIdAndCourseId(
            Long userId,
            Long courseId
    );

    Optional<Enrollment> findByOrderId(Long orderId);

    Optional<Enrollment> findByPaymentId(Long paymentId);

    List<Enrollment> findByUserIdOrderByCreatedAtDesc(
            Long userId
    );
}