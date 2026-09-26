package com.edupay.payment_service.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "payment_attempts",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_payment_attempt_number",
                        columnNames = {
                                "payment_id",
                                "attempt_number"
                        }
                )
        }
)
public class PaymentAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "payment_id",
            nullable = false
    )
    private Payment payment;

    @Column(
            name = "attempt_number",
            nullable = false
    )
    private Integer attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentAttemptStatus status;

    @Column(
            name = "provider_payment_id",
            length = 150
    )
    private String providerPaymentId;

    @Column(name = "failure_code", length = 100)
    private String failureCode;

    @Column(name = "failure_message", length = 500)
    private String failureMessage;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    protected PaymentAttempt() {
    }

    public PaymentAttempt(
            Payment payment,
            Integer attemptNumber
    ) {
        this.payment = payment;
        this.attemptNumber = attemptNumber;
        this.status = PaymentAttemptStatus.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    public void markProcessing() {
        this.status = PaymentAttemptStatus.PROCESSING;
    }

    public void assignProviderPaymentId(
            String providerPaymentId
    ) {
        this.providerPaymentId = providerPaymentId;
    }

    public void markSucceeded(String providerPaymentId) {
        this.status = PaymentAttemptStatus.SUCCEEDED;
        this.providerPaymentId = providerPaymentId;
        this.completedAt = LocalDateTime.now();
    }

    public void markFailed(
            String code,
            String message
    ) {
        this.status = PaymentAttemptStatus.FAILED;
        this.failureCode = code;
        this.failureMessage = message;
        this.completedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Integer getAttemptNumber() {
        return attemptNumber;
    }

    public PaymentAttemptStatus getStatus() {
        return status;
    }

    public String getProviderPaymentId() {
        return providerPaymentId;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public String getFailureMessage() {
        return failureMessage;
    }
}