package com.edupay.order_service.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderCancelledEvent(
        String eventId,
        String eventType,
        Long orderId,
        Long userId,
        BigDecimal totalAmount,
        String currency,
        LocalDateTime occurredAt
) {
}
