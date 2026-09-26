package com.edupay.payment_service.provider;

import com.edupay.payment_service.entity.Payment;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class MockPaymentProvider
        implements PaymentProvider {

    @Override
    public PaymentProviderResult createPayment(
            Payment payment,
            String returnUrl
    ) {

        String providerPaymentId =
                "mock_" + UUID.randomUUID();

        String checkoutUrl =
                "http://localhost:8085/api/v1/payments/mock/"
                        + providerPaymentId;

        return new PaymentProviderResult(
                providerPaymentId,
                checkoutUrl
        );
    }
}