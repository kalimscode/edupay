package com.edupay.user_service.service;

import com.edupay.user_service.dto.UserResponse;

public interface UserService {

    UserResponse getOrCreateCurrentUser(
            String keycloakUserId,
            String username,
            String email,
            String firstName,
            String lastName,
            String role
    );

    UserResponse getByKeycloakUserId(
            String keycloakUserId
    );
}