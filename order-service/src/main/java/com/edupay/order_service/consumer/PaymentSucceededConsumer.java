package com.edupay.order_service.consumer;

import com.edupay.order_service.event.PaymentSucceededEvent;
import com.edupay.order_service.service.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PaymentSucceededConsumer {

    private final ObjectMapper objectMapper;
    private final OrderService orderService;

    public PaymentSucceededConsumer(
            ObjectMapper objectMapper,
            OrderService orderService
    ) {
        this.objectMapper = objectMapper;
        this.orderService = orderService;
    }

    @KafkaListener(
            topics = "payment.events",
            groupId = "order-service",
            containerFactory = "paymentKafkaListenerContainerFactory"
    )
    @Transactional
    public void handlePaymentSucceeded(
            String message
    ) {

        try {

            PaymentSucceededEvent event =
                    objectMapper.readValue(
                            message,
                            PaymentSucceededEvent.class
                    );

            orderService.markOrderPaid(event);

            System.out.println(
                    "PAYMENT_SUCCEEDED processed successfully. "
                            + "orderId="
                            + event.orderId()
                            + ", paymentId="
                            + event.paymentId()
            );

        } catch (Exception e) {

            throw new RuntimeException(
                    "Failed to process PAYMENT_SUCCEEDED event",
                    e
            );
        }
    }
}