package com.edupay.payment_service.controller;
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

    public PaymentController(
            PaymentService paymentService
    ) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @RequestHeader("X-User-Id")
            Long userId,

            @RequestHeader("Idempotency-Key")
            String idempotencyKey,

            @Valid
            @RequestBody
            CreatePaymentRequest request
    ) {

        return ResponseEntity.ok(
                paymentService.createPayment(
                        userId,
                        request,
                        idempotencyKey
                )
        );
    }
}