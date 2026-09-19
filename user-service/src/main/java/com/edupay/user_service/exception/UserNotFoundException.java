package com.edupay.user_service.exception;

public class UserNotFoundException
        extends RuntimeException {

    public UserNotFoundException(
            String keycloakUserId
    ) {

        super(
                "User not found for Keycloak ID: "
                        + keycloakUserId
        );
    }
}