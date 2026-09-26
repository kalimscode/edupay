package com.edupay.payment_service.webhook;

public record PaymentWebhookRequest(
        String eventId,
        String providerPaymentId,
        String status,
        String signature
) {
}