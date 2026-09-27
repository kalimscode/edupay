package com.edupay.enrollment_service.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentSucceededEvent(
        String eventId,
        Long paymentId,
        Long orderId,
        Long userId,
        BigDecimal amount,
        String currency,
        String providerPaymentId,
        LocalDateTime occurredAt
) {
}