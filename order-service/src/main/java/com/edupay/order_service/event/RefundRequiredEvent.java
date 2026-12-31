package com.edupay.order_service.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RefundRequiredEvent(
        String eventId,
        String eventType,
        Long orderId,
        Long userId,
        Long paymentId,
        BigDecimal totalAmount,
        String currency,
        LocalDateTime occurredAt
) {
}
