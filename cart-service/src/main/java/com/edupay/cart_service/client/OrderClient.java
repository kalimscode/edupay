package com.edupay.cart_service.client;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
public class OrderClient {

    private final RestClient restClient;

    public OrderClient(
            RestClient.Builder builder,
            @Value("${edupay.order-service.url:http://localhost:8084}") String baseUrl
    ) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    public JsonNode createOrder(String authorization, List<CheckoutItem> items) {
        return restClient.post()
                .uri("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", authorization)
                .body(new CheckoutRequest(items))
                .retrieve()
                .body(JsonNode.class);
    }

    public record CheckoutRequest(List<CheckoutItem> items) {}
    public record CheckoutItem(Long courseId, Integer quantity) {}
}
