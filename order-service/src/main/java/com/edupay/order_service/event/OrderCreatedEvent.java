package com.edupay.order_service.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderCreatedEvent(

        String eventId,

        Long orderId,

        Long userId,

        BigDecimal totalAmount,

        String currency,

        List<OrderItemEvent> items,

        LocalDateTime occurredAt

) {

    public record OrderItemEvent(

            Long courseId,

            String courseTitle,

            BigDecimal unitPrice,

            Integer quantity

    ) {
    }
}