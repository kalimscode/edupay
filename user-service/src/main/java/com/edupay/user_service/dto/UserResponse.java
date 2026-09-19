package com.edupay.user_service.dto;

import com.edupay.user_service.entity.UserRole;

import java.time.LocalDateTime;

public record UserResponse(

        Long id,

        String keycloakUserId,

        String username,

        String email,

        String firstName,

        String lastName,

        UserRole role,

        LocalDateTime createdAt,

        LocalDateTime updatedAt
) {
}