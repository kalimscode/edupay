package com.edupay.payment_service.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentFailedEvent(
        String eventId,
        Long paymentId,
        Long orderId,
        Long userId,
        BigDecimal amount,
        String currency,
        LocalDateTime occurredAt
) {
}