package com.edupay.course_service.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CourseRequest(

        @NotBlank(message = "Title is required")
        @Size(
                max = 150,
                message = "Title must not exceed 150 characters"
        )
        String title,

        @NotBlank(message = "Description is required")
        @Size(
                max = 500,
                message = "Description must not exceed 500 characters"
        )
        String description,

        @NotNull(message = "Price is required")
        @DecimalMin(
                value = "0.00",
                inclusive = true,
                message = "Price cannot be negative"
        )
        BigDecimal price
) {
}