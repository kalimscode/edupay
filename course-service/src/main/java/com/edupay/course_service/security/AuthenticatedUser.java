package com.edupay.course_service.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public final class AuthenticatedUser {

    private AuthenticatedUser() {
    }

    public static String getKeycloakUserId(
            Authentication authentication
    ) {

        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new IllegalStateException(
                    "Authenticated user is not a JWT"
            );
        }

        return jwtAuthentication
                .getToken()
                .getSubject();
    }

    public static String getUsername(
            Authentication authentication
    ) {

        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new IllegalStateException(
                    "Authenticated user is not a JWT"
            );
        }

        return jwtAuthentication
                .getToken()
                .getClaimAsString("preferred_username");
    }
}