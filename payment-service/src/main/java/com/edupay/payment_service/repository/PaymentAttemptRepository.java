package com.edupay.payment_service.repository;

import com.edupay.payment_service.entity.PaymentAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentAttemptRepository
        extends JpaRepository<PaymentAttempt, Long> {

    Optional<PaymentAttempt>
    findTopByPaymentIdOrderByAttemptNumberDesc(
            Long paymentId
    );
}