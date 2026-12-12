package com.edupay.cart_service.dto;

import java.math.BigDecimal;

public record CartCheckoutResponse(
        Long orderId,
        String status,
        BigDecimal totalAmount,
        String currency
) {}
