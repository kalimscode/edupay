package com.edupay.payment_service.repository;

import com.edupay.payment_service.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentRepository
        extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(Long orderId);

    Optional<Payment> findByIdempotencyKey(
            String idempotencyKey
    );

    Optional<Payment> findByProviderPaymentId(
            String providerPaymentId
    );
}