package com.edupay.payment_service.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

@Component
public class OrderClient {

    private final RestClient restClient;

    public OrderClient(
            RestClient.Builder builder,
            @Value("${edupay.order-service.url:http://localhost:8084}")
            String url
    ) {
        this.restClient = builder
                .baseUrl(url)
                .build();
    }

    public OrderData getOrder(
            Long orderId,
            String authorization
    ) {
        return restClient
                .get()
                .uri("/api/v1/orders/{orderId}", orderId)
                .header("Authorization", authorization)
                .retrieve()
                .body(OrderData.class);
    }

    public record OrderData(
            Long id,
            Long userId,
            String status,
            BigDecimal totalAmount,
            String currency,
            List<OrderItem> items
    ) {
    }

    public record OrderItem(
            Long id,
            Long courseId,
            String courseTitle,
            BigDecimal unitPrice,
            Integer quantity,
            BigDecimal subtotal
    ) {
    }
}