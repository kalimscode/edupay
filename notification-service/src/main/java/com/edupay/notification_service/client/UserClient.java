
package com.edupay.notification_service.client;

import tools.jackson.databind.JsonNode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class UserClient {

    private final RestClient restClient;

    public UserClient(RestClient userServiceRestClient) {
        this.restClient = userServiceRestClient;
    }

    public Long getCurrentUserId(String accessToken) {

        try {
            JsonNode user = restClient
                    .get()
                    .uri("/api/v1/users/me")
                    .header(
                            HttpHeaders.AUTHORIZATION,
                            "Bearer " + accessToken
                    )
                    .retrieve()
                    .body(JsonNode.class);

            // User Service wraps its DTO in ApiResponse { data: { id: ... } }.
            // Accept the envelope, while retaining support for a direct DTO response.
            if (user != null && user.hasNonNull("data")) {
                user = user.get("data");
            }

            if (user == null || !user.hasNonNull("id")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "User Service did not return an internal user ID"
                );
            }

            JsonNode idNode = user.get("id");

            if (!idNode.canConvertToLong() || idNode.asLong() <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "User Service returned an invalid user ID"
                );
            }

            return idNode.asLong();

        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "User Service is unavailable"
            );
        } catch (RestClientResponseException exception) {

            if (exception.getStatusCode().value() == 401
                    || exception.getStatusCode().value() == 403) {

                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "User authentication failed"
                );
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to resolve user identity from User Service"
            );
        }
    }
}
