package com.edupay.order_service.consumer;

import com.edupay.order_service.entity.Order;
import com.edupay.order_service.entity.OrderStatus;
import com.edupay.order_service.event.PaymentSucceededEvent;
import com.edupay.order_service.repository.OrderRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PaymentSucceededConsumer {

    private final OrderRepository orderRepository;
    private final ObjectMapper objectMapper;

    public PaymentSucceededConsumer(
            OrderRepository orderRepository,
            ObjectMapper objectMapper
    ) {
        this.orderRepository = orderRepository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics = "payment.events",
            groupId = "order-service",
            containerFactory = "paymentKafkaListenerContainerFactory"
    )
    @Transactional
    public void handlePaymentSucceeded(String message) {

        try {
            PaymentSucceededEvent event =
                    objectMapper.readValue(
                            message,
                            PaymentSucceededEvent.class
                    );

            Order order = orderRepository.findById(event.orderId())
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Order not found: " + event.orderId()
                            )
                    );

            // Idempotency:
            // if Kafka delivers the same event again,
            // do not repeatedly change the order.
            if (order.getStatus() == OrderStatus.PAID) {
                System.out.println(
                        "Order already PAID. Ignoring duplicate payment event. orderId="
                                + event.orderId()
                );
                return;
            }

            // Basic integrity checks.
            if (!order.getUserId().equals(event.userId())) {
                throw new IllegalStateException(
                        "Payment user does not match order user"
                );
            }

            if (order.getTotalAmount().compareTo(event.amount()) != 0) {
                throw new IllegalStateException(
                        "Payment amount does not match order amount"
                );
            }

            if (!order.getCurrency().equalsIgnoreCase(event.currency())) {
                throw new IllegalStateException(
                        "Payment currency does not match order currency"
                );
            }

            order.markPaid();

            orderRepository.save(order);

            System.out.println(
                    "Order marked PAID. orderId="
                            + order.getId()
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