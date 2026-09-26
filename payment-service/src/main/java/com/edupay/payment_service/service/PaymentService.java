package com.edupay.payment_service.service;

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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentAttemptRepository attemptRepository;
    private final PaymentProvider paymentProvider;
    private final OutboxService outboxService;

    public PaymentService(
            PaymentRepository paymentRepository,
            PaymentAttemptRepository attemptRepository,
            PaymentProvider paymentProvider,
            OutboxService outboxService
    ) {
        this.paymentRepository = paymentRepository;
        this.attemptRepository = attemptRepository;
        this.paymentProvider = paymentProvider;
        this.outboxService = outboxService;
    }

    @Transactional
    public PaymentResponse createPayment(
            Long userId,
            CreatePaymentRequest request,
            String idempotencyKey
    ) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Idempotency-Key is required"
            );
        }

        var existing =
                paymentRepository.findByIdempotencyKey(
                        idempotencyKey
                );

        if (existing.isPresent()) {
            return toResponse(
                    existing.get(),
                    null
            );
        }

        Payment payment =
                new Payment(
                        request.orderId(),
                        userId,
                        request.amount(),
                        request.currency(),
                        "MOCK",
                        idempotencyKey
                );

        Payment saved =
                paymentRepository.save(payment);

        PaymentAttempt attempt =
                new PaymentAttempt(
                        saved,
                        1
                );

        attempt.markProcessing();

        PaymentProvider.PaymentProviderResult result =
                paymentProvider.createPayment(
                        saved,
                        "http://localhost:8080/payment/result"
                );

        saved.assignProviderPaymentId(
                result.providerPaymentId()
        );

        attempt.assignProviderPaymentId(
                result.providerPaymentId()
        );

        saved.markProcessing();

        attemptRepository.save(attempt);

        return toResponse(
                saved,
                result.checkoutUrl()
        );
    }

    @Transactional
    public void handleWebhook(
            PaymentWebhookRequest webhook
    ) {

        Payment payment =
                paymentRepository
                        .findByProviderPaymentId(
                                webhook.providerPaymentId()
                        )
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Payment not found"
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
                    String.valueOf(payment.getId()),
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
                    String.valueOf(payment.getId()),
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