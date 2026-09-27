package com.edupay.enrollment_service.consumer;

import com.edupay.enrollment_service.event.PaymentSucceededEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentEventConsumer {

    @KafkaListener(
            topics = "payment.events",
            groupId = "enrollment-service",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void handlePaymentEvent(PaymentSucceededEvent event) {

        System.out.println(
                "Enrollment Service received payment event: " + event
        );

        /*
         * Next integration step:
         *
         * 1. Receive PAYMENT_SUCCEEDED.
         * 2. Use orderId to query Order Service.
         * 3. Get courseId from the order.
         * 4. Create the enrollment.
         *
         * We intentionally do not create an enrollment yet because
         * the current payment event does not contain courseId.
         */
    }
}