package com.edupay.course_service.client;

import com.edupay.course_service.dto.UserResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
public class UserClient {

    private final WebClient webClient;

    private final String userServiceUrl;

    public UserClient(
            WebClient.Builder webClientBuilder,
            @Value("${edupay.user-service.url}")
            String userServiceUrl
    ) {

        this.webClient =
                webClientBuilder.build();

        this.userServiceUrl =
                userServiceUrl;
    }

    public UserResponse getCurrentUser(
            String accessToken
    ) {

        ApiResponse<UserResponse> response =
                webClient
                        .get()
                        .uri(
                                userServiceUrl
                                        + "/api/v1/users/me"
                        )
                        .headers(headers ->
                                headers.setBearerAuth(
                                        accessToken
                                )
                        )
                        .retrieve()
                        .bodyToMono(
                                new ParameterizedTypeReference<
                                        ApiResponse<UserResponse>
                                        >() {}
                        )
                        .block();

        if (response == null || response.data() == null) {
            throw new IllegalStateException(
                    "User Service returned no user"
            );
        }

        return response.data();
    }

    private record ApiResponse<T>(
            boolean success,
            String message,
            T data
    ) {
    }
}