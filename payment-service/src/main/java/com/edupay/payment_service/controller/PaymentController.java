package com.edupay.payment_service.controller;

import com.edupay.payment_service.client.UserClient;
import com.edupay.payment_service.dto.CreatePaymentRequest;
import com.edupay.payment_service.dto.PaymentResponse;
import com.edupay.payment_service.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final UserClient userClient;

    public PaymentController(
            PaymentService paymentService,
            UserClient userClient
    ) {
        this.paymentService = paymentService;
        this.userClient = userClient;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @RequestHeader("Authorization") String authorization,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreatePaymentRequest request
    ) {

        Long userId =
                userClient.getCurrentUserId(
                        authorization
                );

        return ResponseEntity.ok(
                paymentService.createPayment(
                        userId,
                        request,
                        idempotencyKey,
                        authorization
                )
        );
    }

    @GetMapping("/{paymentId}")
    public ResponseEntity<PaymentResponse> getPayment(
            @RequestHeader("Authorization") String authorization,
            @PathVariable Long paymentId
    ) {
        Long userId = userClient.getCurrentUserId(authorization);
        return ResponseEntity.ok(paymentService.getPaymentForUser(paymentId, userId));
    }
}
