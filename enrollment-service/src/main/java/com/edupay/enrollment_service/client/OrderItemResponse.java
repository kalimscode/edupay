package com.edupay.enrollment_service.client;

import java.math.BigDecimal;

public record OrderItemResponse(
        Long id,
        Long courseId,
        String courseTitle,
        BigDecimal unitPrice,
        Integer quantity,
        BigDecimal subtotal
) {
}