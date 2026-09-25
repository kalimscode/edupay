package com.edupay.cart_service.dto;

import jakarta.validation.constraints.NotNull;

public record AddCartItemRequest(

        @NotNull
        Long courseId
) {
}