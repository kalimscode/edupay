package com.edupay.enrollment_service.client;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class OrderClient {

    private final RestClient restClient;

    public OrderClient(RestClient restClient) {
        this.restClient = restClient;
    }

    public OrderResponse getOrder(Long orderId) {

        return restClient
                .get()
                .uri(
                        "/api/v1/orders/internal/{orderId}",
                        orderId
                )
                .retrieve()
                .body(OrderResponse.class);
    }
}