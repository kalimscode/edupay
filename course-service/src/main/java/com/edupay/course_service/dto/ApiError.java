package com.edupay.course_service.dto;

import java.time.LocalDateTime;
import java.util.Map;

public record ApiError(
        boolean success,
        String error,
        String message,
        Map<String, String> errors,
        LocalDateTime timestamp
) {
}
