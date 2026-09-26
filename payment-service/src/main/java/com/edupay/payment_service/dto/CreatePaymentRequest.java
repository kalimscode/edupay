package com.edupay.payment_service.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreatePaymentRequest(

        @NotNull
        Long orderId,

        @NotNull
        BigDecimal amount,

        @NotNull
        String currency
) {
}