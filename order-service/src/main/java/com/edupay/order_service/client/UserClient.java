package com.edupay.order_service.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class UserClient {

    private final RestClient restClient;

    public UserClient(
            RestClient.Builder builder,
            @Value("${edupay.user-service.url}") String userServiceUrl
    ) {
        this.restClient =
                builder
                        .baseUrl(userServiceUrl)
                        .build();
    }

    public UserData getCurrentUser(
            String authorization
    ) {

        ApiResponse<UserData> response =
                restClient.get()
                        .uri("/api/v1/users/me")
                        .header(
                                "Authorization",
                                authorization
                        )
                        .retrieve()
                        .body(
                                new ParameterizedTypeReference<
                                        ApiResponse<UserData>
                                        >() {
                                }
                        );

        if (
                response == null
                        || response.data() == null
        ) {

            throw new IllegalStateException(
                    "User Service returned no user"
            );
        }

        return response.data();
    }

    public record ApiResponse<T>(
            boolean success,
            String message,
            T data
    ) {
    }

    public record UserData(
            Long id,
            String keycloakUserId,
            String username,
            String email,
            String role
    ) {
    }
}