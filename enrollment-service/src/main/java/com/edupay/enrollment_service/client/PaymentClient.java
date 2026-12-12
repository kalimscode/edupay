package com.edupay.enrollment_service.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

@Component
public class PaymentClient {

    private final RestClient restClient;

    public PaymentClient(
            RestClient.Builder builder,
            @Value("${edupay.payment-service.url:http://localhost:8085}")
            String paymentServiceUrl) {
        this.restClient = builder
                .baseUrl(paymentServiceUrl)
                .build();
    }

    /**
     * Retrieves a payment using the caller's authorization.
     * The Payment Service is responsible for enforcing payment ownership.
     */
    public PaymentData getPayment(Long paymentId, String authorization) {
        if (paymentId == null || paymentId <= 0) {
            throw new IllegalArgumentException("Payment ID must be positive");
        }

        if (authorization == null || authorization.isBlank()) {
            throw new IllegalArgumentException("Authorization header is required");
        }

        return restClient.get()
                .uri("/api/v1/payments/{paymentId}", paymentId)
                .header("Authorization", authorization)
                .retrieve()
                .body(PaymentData.class);
    }

    public record PaymentData(
            Long id,
            Long orderId,
            BigDecimal amount,
            String currency,
            String status,
            String provider,
            String providerPaymentId,
            String checkoutUrl
    ) {}
}
