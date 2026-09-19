package com.edupay.course_service.dto;

import java.time.LocalDateTime;

public record UserResponse(

        Long id,

        String keycloakUserId,

        String username,

        String email,

        String firstName,

        String lastName,

        String role,

        LocalDateTime createdAt,

        LocalDateTime updatedAt
) {
}