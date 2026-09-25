package com.edupay.cart_service.dto;

import java.math.BigDecimal;

public record CartItemResponse(
        Long id,
        Long courseId,
        String courseTitle,
        BigDecimal unitPrice
) {
}