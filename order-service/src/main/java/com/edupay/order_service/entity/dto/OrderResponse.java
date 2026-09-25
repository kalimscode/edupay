package com.edupay.order_service.entity.dto;

import com.edupay.order_service.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(

        Long id,

        Long userId,

        OrderStatus status,

        BigDecimal totalAmount,

        String currency,

        LocalDateTime createdAt,

        LocalDateTime updatedAt,

        List<OrderItemResponse> items

) {
}