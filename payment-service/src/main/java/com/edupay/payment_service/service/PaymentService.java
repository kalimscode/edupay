package com.edupay.payment_service.service;

import com.edupay.payment_service.client.OrderClient;
import com.edupay.payment_service.dto.CreatePaymentRequest;
import com.edupay.payment_service.dto.PaymentResponse;
import com.edupay.payment_service.entity.Payment;
import com.edupay.payment_service.entity.PaymentAttempt;
import com.edupay.payment_service.entity.PaymentStatus;
import com.edupay.payment_service.event.PaymentFailedEvent;
import com.edupay.payment_service.event.PaymentSucceededEvent;
import com.edupay.payment_service.outbox.OutboxService;
import com.edupay.payment_service.provider.PaymentProvider;
import com.edupay.payment_service.repository.PaymentAttemptRepository;
import com.edupay.payment_service.repository.PaymentRepository;
import com.edupay.payment_service.webhook.PaymentWebhookRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentAttemptRepository attemptRepository;
    private final PaymentProvider paymentProvider;
    private final OutboxService outboxService;
    private final OrderClient orderClient;
    private final String webhookSecret;
    private final String webhookUrl;
    private final String checkoutBaseUrl;
    private final boolean mockCheckoutEnabled;

    public PaymentService(
            PaymentRepository paymentRepository,
            PaymentAttemptRepository attemptRepository,
            PaymentProvider paymentProvider,
            OutboxService outboxService,
            OrderClient orderClient,
            @Value("${edupay.payment.webhook.secret:}") String webhookSecret,
            @Value("${edupay.payment.webhook.url:http://localhost:8085/api/v1/payments/webhooks/mock}") String webhookUrl,
            @Value("${edupay.payment.checkout-base-url:http://localhost:8085}") String checkoutBaseUrl,
            @Value("${edupay.payment.mock-checkout.enabled:false}") boolean mockCheckoutEnabled
    ) {
        this.webhookSecret = webhookSecret;
        this.webhookUrl = webhookUrl;
        this.checkoutBaseUrl = checkoutBaseUrl.replaceAll("/+$", "");
        this.mockCheckoutEnabled = mockCheckoutEnabled;
        this.paymentRepository = paymentRepository;
        this.attemptRepository = attemptRepository;
        this.paymentProvider = paymentProvider;
        this.outboxService = outboxService;
        this.orderClient = orderClient;
    }

    @Transactional
    public PaymentResponse createPayment(
            Long userId,
            CreatePaymentRequest request,
            String idempotencyKey,
            String authorization
    ) {
        if (!mockCheckoutEnabled) {
            throw new IllegalStateException("Mock checkout is disabled");
        }
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Authenticated user is required");
        }
        if (request == null || request.orderId() == null || request.orderId() <= 0) {
            throw new IllegalArgumentException("A valid orderId is required");
        }
        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive");
        }
        if (request.currency() == null || !request.currency().matches("[A-Za-z]{3}")) {
            throw new IllegalArgumentException("Currency must be a 3-letter code");
        }
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key is required");
        }
        if (idempotencyKey.length() > 100) {
            throw new IllegalArgumentException("Idempotency-Key must be at most 100 characters");
        }
        if (authorization == null || authorization.isBlank()) {
            throw new IllegalArgumentException("Authorization header is required");
        }

        // Always validate against the authoritative order before returning an existing
        // payment. This prevents a reused idempotency key or order ID from bypassing
        // owner, amount, or currency checks.
        OrderClient.OrderData order = orderClient.getOrder(request.orderId(), authorization);
        validateOrderOwnershipAndAmount(order, userId, request);

        var existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            Payment payment = existing.get();
            if (!payment.getUserId().equals(userId)
                    || !payment.getOrderId().equals(request.orderId())) {
                throw new IllegalArgumentException(
                        "Idempotency-Key is already used by another user or order");
            }
            validateStoredPaymentMatchesRequest(payment, request);
            return toResponse(payment, checkoutUrlFor(payment));
        }

        var byOrder = paymentRepository.findByOrderId(request.orderId());
        if (byOrder.isPresent()) {
            Payment payment = byOrder.get();
            if (!payment.getUserId().equals(userId)) {
                throw new IllegalArgumentException("Order does not belong to current user");
            }
            validateStoredPaymentMatchesRequest(payment, request);
            if (payment.getStatus() == PaymentStatus.SUCCEEDED) {
                throw new IllegalStateException("Order is already paid");
            }
            if (payment.getStatus() == PaymentStatus.FAILED) {
                if (!"PENDING_PAYMENT".equals(order.status())) {
                    throw new IllegalStateException("Order is not awaiting payment");
                }
                return retryFailedPayment(payment, order, request);
            }
            if (payment.getStatus() == PaymentStatus.PENDING
                    || payment.getStatus() == PaymentStatus.PROCESSING) {
                return toResponse(payment, checkoutUrlFor(payment));
            }
            throw new IllegalStateException("Unsupported existing payment state");
        }

        if (!"PENDING_PAYMENT".equals(order.status())) {
            throw new IllegalStateException("Order is not awaiting payment");
        }

        Payment payment = new Payment(
                order.id(), userId, order.totalAmount(), order.currency().toUpperCase(java.util.Locale.ROOT),
                "MOCK", idempotencyKey);
        Payment saved = paymentRepository.save(payment);

        PaymentAttempt attempt = new PaymentAttempt(saved, 1);
        attempt.markProcessing();
        PaymentProvider.PaymentProviderResult result = paymentProvider.createPayment(saved, webhookUrl);
        saved.assignProviderPaymentId(result.providerPaymentId());
        saved.markProcessing();
        attempt.assignProviderPaymentId(result.providerPaymentId());
        attemptRepository.save(attempt);
        return toResponse(saved, result.checkoutUrl());
    }

    private void validateOrderOwnershipAndAmount(
            OrderClient.OrderData order,
            Long userId,
            CreatePaymentRequest request
    ) {
        if (order == null || order.id() == null || !order.id().equals(request.orderId())) {
            throw new IllegalArgumentException("Order not found: " + request.orderId());
        }
        if (order.userId() == null || !order.userId().equals(userId)) {
            throw new IllegalArgumentException("Order does not belong to current user");
        }
        if (order.totalAmount() == null || order.currency() == null) {
            throw new IllegalStateException("Order is missing its authoritative amount or currency");
        }
        if (order.totalAmount().compareTo(request.amount()) != 0) {
            throw new IllegalArgumentException("Payment amount does not match order amount");
        }
        if (!order.currency().equalsIgnoreCase(request.currency())) {
            throw new IllegalArgumentException("Payment currency does not match order currency");
        }
    }

    private void validateStoredPaymentMatchesRequest(Payment payment, CreatePaymentRequest request) {
        if (payment.getAmount().compareTo(request.amount()) != 0
                || !payment.getCurrency().equalsIgnoreCase(request.currency())) {
            throw new IllegalArgumentException(
                    "Request amount/currency does not match the existing payment");
        }
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentForUser(Long paymentId, Long userId) {
        if (paymentId == null || paymentId <= 0) {
            throw new IllegalArgumentException("A valid paymentId is required");
        }
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new IllegalArgumentException("Payment not found: " + paymentId));
        if (userId == null || !userId.equals(payment.getUserId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Payment does not belong to current user");
        }
        return toResponse(payment, checkoutUrlFor(payment));
    }

    @Transactional(readOnly = true)
    public PaymentResponse getMockCheckoutPayment(String providerPaymentId) {
        if (!mockCheckoutEnabled) {
            throw new IllegalStateException("Mock checkout is disabled");
        }
        if (providerPaymentId == null || !providerPaymentId.matches("mock_[0-9a-fA-F-]{36}")) {
            throw new IllegalArgumentException("Invalid mock provider payment ID");
        }
        Payment payment = paymentRepository.findByProviderPaymentId(providerPaymentId)
                .orElseThrow(() -> new IllegalArgumentException("Mock payment was not found"));
        if (!"MOCK".equals(payment.getProvider())) {
            throw new IllegalArgumentException("Payment is not using the mock provider");
        }
        return toResponse(payment, checkoutUrlFor(payment));
    }

    private String checkoutUrlFor(Payment payment) {
        if (payment.getProviderPaymentId() == null || payment.getProviderPaymentId().isBlank()) {
            return null;
        }
        return checkoutBaseUrl + "/api/v1/payments/mock/" + payment.getProviderPaymentId();
    }

    private PaymentResponse retryFailedPayment(
            Payment payment,
            OrderClient.OrderData order,
            CreatePaymentRequest request
    ) {
        if (!mockCheckoutEnabled) {
            throw new IllegalStateException("Mock checkout is disabled");
        }
        if (order == null || order.id() == null || !order.id().equals(payment.getOrderId())) {
            throw new IllegalArgumentException("Order does not match existing payment");
        }
        if (!"PENDING_PAYMENT".equals(order.status())) {
            throw new IllegalStateException("Order is not awaiting payment");
        }
        validateStoredPaymentMatchesRequest(payment, request);

        int next = attemptRepository
                .findTopByPaymentIdOrderByAttemptNumberDesc(payment.getId())
                .map(a -> a.getAttemptNumber() + 1)
                .orElse(1);

        payment.reopenForRetry();
        PaymentAttempt attempt = new PaymentAttempt(payment, next);
        attempt.markProcessing();
        PaymentProvider.PaymentProviderResult result = paymentProvider.createPayment(payment, webhookUrl);
        payment.assignProviderPaymentId(result.providerPaymentId());
        attempt.assignProviderPaymentId(result.providerPaymentId());
        payment.markProcessing();
        attemptRepository.save(attempt);
        return toResponse(payment, result.checkoutUrl());
    }

    private void verifySignature(PaymentWebhookRequest webhook) {
        if (!mockCheckoutEnabled) {
            throw new IllegalStateException("Mock checkout is disabled");
        }
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new IllegalStateException(
                    "Webhook secret is not configured; set EDUPAY_PAYMENT_WEBHOOK_SECRET");
        }
        if (webhook.signature() == null || webhook.signature().isBlank()) {
            throw new SecurityException("Missing webhook signature");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String data = webhook.providerPaymentId() + ":" + webhook.status().toUpperCase(java.util.Locale.ROOT);
            String expected = HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
            String supplied = webhook.signature().toLowerCase(java.util.Locale.ROOT);
            if (!MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8))) {
                throw new SecurityException("Invalid webhook signature");
            }
        } catch (java.security.GeneralSecurityException ex) {
            throw new IllegalStateException("Cannot verify webhook signature", ex);
        }
    }

    @Transactional
    public void handleWebhook(
            PaymentWebhookRequest webhook
    ) {

        if (webhook == null) {
            throw new IllegalArgumentException(
                    "Webhook request is required"
            );
        }

        if (webhook.providerPaymentId() == null
                || webhook.providerPaymentId().isBlank()) {

            throw new IllegalArgumentException(
                    "providerPaymentId is required"
            );
        }

        if (webhook.status() == null
                || !("SUCCEEDED".equalsIgnoreCase(webhook.status())
                || "FAILED".equalsIgnoreCase(webhook.status()))) {
            throw new IllegalArgumentException("Unsupported payment webhook status: " + webhook.status());
        }

        verifySignature(webhook);

        Payment payment =
                paymentRepository
                        .findByProviderPaymentId(
                                webhook.providerPaymentId()
                        )
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Payment not found for providerPaymentId: "
                                                + webhook.providerPaymentId()
                                )
                        );

        /*
         * Webhooks can be delivered more than once.
         *
         * If the payment has already reached a terminal
         * state, don't process it again.
         */
        if (payment.getStatus() == PaymentStatus.SUCCEEDED
                || payment.getStatus() == PaymentStatus.FAILED) {

            return;
        }

        PaymentAttempt attempt =
                attemptRepository
                        .findTopByPaymentIdOrderByAttemptNumberDesc(
                                payment.getId()
                        )
                        .orElseThrow(() ->
                                new IllegalStateException(
                                        "Payment attempt not found"
                                )
                        );

        if ("SUCCEEDED".equalsIgnoreCase(
                webhook.status()
        )) {

            payment.markSucceeded(
                    webhook.providerPaymentId()
            );

            attempt.markSucceeded(
                    webhook.providerPaymentId()
            );

            PaymentSucceededEvent event =
                    new PaymentSucceededEvent(
                            UUID.randomUUID().toString(),
                            payment.getId(),
                            payment.getOrderId(),
                            payment.getUserId(),
                            payment.getAmount(),
                            payment.getCurrency(),
                            payment.getProviderPaymentId(),
                            LocalDateTime.now()
                    );

            outboxService.saveEvent(
                    "PAYMENT",
                    String.valueOf(
                            payment.getId()
                    ),
                    "PAYMENT_SUCCEEDED",
                    event
            );

            return;
        }

        if ("FAILED".equalsIgnoreCase(
                webhook.status()
        )) {

            payment.markFailed();

            attempt.markFailed(
                    "PROVIDER_FAILED",
                    "Payment provider reported failure"
            );

            PaymentFailedEvent event =
                    new PaymentFailedEvent(
                            UUID.randomUUID().toString(),
                            payment.getId(),
                            payment.getOrderId(),
                            payment.getUserId(),
                            payment.getAmount(),
                            payment.getCurrency(),
                            LocalDateTime.now()
                    );

            outboxService.saveEvent(
                    "PAYMENT",
                    String.valueOf(
                            payment.getId()
                    ),
                    "PAYMENT_FAILED",
                    event
            );

            return;
        }

        throw new IllegalArgumentException(
                "Unsupported payment webhook status: "
                        + webhook.status()
        );
    }

    private PaymentResponse toResponse(
            Payment payment,
            String checkoutUrl
    ) {

        return new PaymentResponse(
                payment.getId(),
                payment.getOrderId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getProvider(),
                payment.getProviderPaymentId(),
                checkoutUrl
        );
    }
}
