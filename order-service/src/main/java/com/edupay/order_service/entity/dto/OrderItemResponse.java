package com.edupay.order_service.entity.dto;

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