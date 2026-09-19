package com.edupay.user_service.controller;

import com.edupay.user_service.dto.ApiResponse;
import com.edupay.user_service.dto.UserResponse;
import com.edupay.user_service.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(
            UserService userService
    ) {

        this.userService = userService;
    }

    @GetMapping("/me")
    public ApiResponse<UserResponse> getCurrentUser(
            Authentication authentication
    ) {

        JwtAuthenticationToken jwtAuthentication =
                (JwtAuthenticationToken) authentication;

        String keycloakUserId =
                jwtAuthentication
                        .getToken()
                        .getSubject();

        String username =
                jwtAuthentication
                        .getToken()
                        .getClaimAsString(
                                "preferred_username"
                        );

        String email =
                jwtAuthentication
                        .getToken()
                        .getClaimAsString(
                                "email"
                        );

        String firstName =
                jwtAuthentication
                        .getToken()
                        .getClaimAsString(
                                "given_name"
                        );

        String lastName =
                jwtAuthentication
                        .getToken()
                        .getClaimAsString(
                                "family_name"
                        );

        String role =
                jwtAuthentication
                        .getToken()
                        .getClaimAsMap(
                                "realm_access"
                        )
                        .get("roles")
                        .toString()
                        .contains("INSTRUCTOR")
                        ? "INSTRUCTOR"
                        : "STUDENT";

        UserResponse user =
                userService.getOrCreateCurrentUser(
                        keycloakUserId,
                        username,
                        email,
                        firstName,
                        lastName,
                        role
                );

        return ApiResponse.success(
                "Current user retrieved successfully",
                user
        );
    }
}