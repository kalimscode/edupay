package com.edupay.payment_service.service;

import com.edupay.payment_service.client.OrderClient;
import com.edupay.payment_service.entity.Payment;
import com.edupay.payment_service.entity.PaymentAttempt;
import com.edupay.payment_service.entity.PaymentStatus;
import com.edupay.payment_service.outbox.OutboxService;
import com.edupay.payment_service.provider.PaymentProvider;
import com.edupay.payment_service.repository.PaymentAttemptRepository;
import com.edupay.payment_service.repository.PaymentRepository;
import com.edupay.payment_service.webhook.PaymentWebhookRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PaymentWebhookTest {

    private static final String SECRET = "unit-test-secret";
    private static final String PROVIDER_ID = "mock_abc";

    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final PaymentAttemptRepository attempts = mock(PaymentAttemptRepository.class);
    private final OutboxService outbox = mock(OutboxService.class);
    private final PaymentService service = new PaymentService(
            payments, attempts, mock(PaymentProvider.class), outbox, mock(OrderClient.class),
            SECRET, "http://localhost/webhook", "http://localhost", true);

    private Payment payment;

    @BeforeEach
    void storedPayment() {
        payment = new Payment(7L, 42L, BigDecimal.TEN, "USD", "MOCK", "key-1");
        payment.assignProviderPaymentId(PROVIDER_ID);
        payment.markProcessing();
        when(payments.findByProviderPaymentId(PROVIDER_ID)).thenReturn(Optional.of(payment));
        when(attempts.findTopByPaymentIdOrderByAttemptNumberDesc(any()))
                .thenReturn(Optional.of(new PaymentAttempt(payment, 1)));
    }

    private static String sign(String status) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal((PROVIDER_ID + ":" + status).getBytes(StandardCharsets.UTF_8)));
    }

    private static PaymentWebhookRequest webhook(String status, String signature) {
        return new PaymentWebhookRequest("evt-1", PROVIDER_ID, status, signature);
    }

    @Test
    void replayedSuccessPublishesOnce() throws Exception {
        service.handleWebhook(webhook("SUCCEEDED", sign("SUCCEEDED")));
        service.handleWebhook(webhook("SUCCEEDED", sign("SUCCEEDED")));

        assertEquals(PaymentStatus.SUCCEEDED, payment.getStatus());
        verify(outbox, times(1)).saveEvent(eq("PAYMENT"), any(), eq("PAYMENT_SUCCEEDED"), any());
    }

    @Test
    void failureIsRecordedAndPublished() throws Exception {
        service.handleWebhook(webhook("FAILED", sign("FAILED")));

        assertEquals(PaymentStatus.FAILED, payment.getStatus());
        verify(outbox).saveEvent(eq("PAYMENT"), any(), eq("PAYMENT_FAILED"), any());
    }

    @Test
    void signatureForFailureCannotBeReusedForSuccess() throws Exception {
        String failedSignature = sign("FAILED");

        assertThrows(SecurityException.class,
                () -> service.handleWebhook(webhook("SUCCEEDED", failedSignature)));

        assertEquals(PaymentStatus.PROCESSING, payment.getStatus());
        verifyNoInteractions(outbox);
    }

    @Test
    void missingSignatureIsRejected() {
        assertThrows(SecurityException.class, () -> service.handleWebhook(webhook("SUCCEEDED", null)));
        verifyNoInteractions(outbox);
    }
}
