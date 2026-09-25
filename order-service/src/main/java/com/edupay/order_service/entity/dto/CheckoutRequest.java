package com.edupay.order_service.entity.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record CheckoutRequest(

        @NotEmpty
        List<CheckoutItem> items
) {

    public record CheckoutItem(
            Long courseId,
            String courseTitle,
            java.math.BigDecimal unitPrice,
            Integer quantity
    ) {
    }
}