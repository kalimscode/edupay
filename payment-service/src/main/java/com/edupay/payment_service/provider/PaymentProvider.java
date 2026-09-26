package com.edupay.payment_service.provider;

import com.edupay.payment_service.entity.Payment;

public interface PaymentProvider {

    PaymentProviderResult createPayment(
            Payment payment,
            String returnUrl
    );

    record PaymentProviderResult(
            String providerPaymentId,
            String checkoutUrl
    ) {
    }
}