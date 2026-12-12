package com.edupay.payment_service.provider;

import com.edupay.payment_service.entity.Payment;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class MockPaymentProvider implements PaymentProvider {

    private final String checkoutBaseUrl;

    public MockPaymentProvider(
            @Value("${edupay.payment.checkout-base-url:http://localhost:8085}") String checkoutBaseUrl
    ) {
        this.checkoutBaseUrl = checkoutBaseUrl.replaceAll("/+$", "");
    }

    @Override
    public PaymentProviderResult createPayment(Payment payment, String returnUrl) {
        String providerPaymentId = "mock_" + UUID.randomUUID();
        String checkoutUrl = checkoutBaseUrl + "/api/v1/payments/mock/" + providerPaymentId;
        return new PaymentProviderResult(providerPaymentId, checkoutUrl);
    }
}
