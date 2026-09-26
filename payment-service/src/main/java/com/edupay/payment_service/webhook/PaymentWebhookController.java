package com.edupay.payment_service.webhook;

import com.edupay.payment_service.service.PaymentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments/webhooks")
public class PaymentWebhookController {

    private final PaymentService paymentService;

    public PaymentWebhookController(
            PaymentService paymentService
    ) {
        this.paymentService = paymentService;
    }

    @PostMapping("/mock")
    public ResponseEntity<Void> handleMockWebhook(
            @RequestBody PaymentWebhookRequest request
    ) {
        paymentService.handleWebhook(request);

        return ResponseEntity.ok().build();
    }
}