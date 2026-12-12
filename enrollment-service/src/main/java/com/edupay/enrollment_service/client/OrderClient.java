package com.edupay.enrollment_service.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class OrderClient {

    private final RestClient restClient;
    private final String internalToken;

    public OrderClient(RestClient orderRestClient,
                       @Value("${edupay.internal.token}") String internalToken) {
        this.restClient = orderRestClient;
        this.internalToken = internalToken;
    }

    /** Service-to-service call (no user JWT available when consuming Kafka events). */
    public OrderResponse getOrderInternal(Long orderId) {
        return restClient
                .get()
                .uri("/api/v1/orders/internal/{orderId}", orderId)
                .header("X-Internal-Token", internalToken)
                .retrieve()
                .body(OrderResponse.class);
    }
}
