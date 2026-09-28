package com.edupay.enrollment_service.consumer;

import com.edupay.enrollment_service.client.OrderClient;
import com.edupay.enrollment_service.client.OrderResponse;
import com.edupay.enrollment_service.event.PaymentSucceededEvent;
import com.edupay.enrollment_service.service.EnrollmentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentEventConsumer {

    private final ObjectMapper objectMapper;
    private final OrderClient orderClient;
    private final EnrollmentService enrollmentService;

    public PaymentEventConsumer(
            ObjectMapper objectMapper,
            OrderClient orderClient,
            EnrollmentService enrollmentService
    ) {
        this.objectMapper = objectMapper;
        this.orderClient = orderClient;
        this.enrollmentService = enrollmentService;
    }

    @KafkaListener(
            topics = "payment.events",
            groupId = "enrollment-service",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void handlePaymentEvent(String message) {

        try {

            PaymentSucceededEvent event =
                    objectMapper.readValue(
                            message,
                            PaymentSucceededEvent.class
                    );

            System.out.println(
                    "Enrollment Service received PAYMENT_SUCCEEDED: "
                            + event
            );

            OrderResponse order =
                    orderClient.getOrder(event.orderId());

            if (order == null) {
                throw new IllegalStateException(
                        "Order Service returned no order for orderId="
                                + event.orderId()
                );
            }

            if (!order.id().equals(event.orderId())) {
                throw new IllegalStateException(
                        "Returned order ID does not match payment event"
                );
            }

            if (!order.userId().equals(event.userId())) {
                throw new IllegalStateException(
                        "Order user does not match payment user"
                );
            }

            if (!"PAID".equals(order.status())) {
                throw new IllegalStateException(
                        "Order is not PAID. orderId="
                                + order.id()
                                + ", status="
                                + order.status()
                );
            }

            if (order.totalAmount().compareTo(event.amount()) != 0) {
                throw new IllegalStateException(
                        "Order amount does not match payment amount"
                );
            }

            if (!order.currency().equalsIgnoreCase(event.currency())) {
                throw new IllegalStateException(
                        "Order currency does not match payment currency"
                );
            }

            for (var item : order.items()) {

                enrollmentService.createEnrollment(
                        event.userId(),
                        item.courseId(),
                        order.id(),
                        event.paymentId()
                );

                System.out.println(
                        "Enrollment created/verified: "
                                + "userId=" + event.userId()
                                + ", courseId=" + item.courseId()
                                + ", orderId=" + order.id()
                                + ", paymentId=" + event.paymentId()
                );
            }

        } catch (Exception e) {

            System.err.println(
                    "Failed to process PAYMENT_SUCCEEDED: "
                            + e.getMessage()
            );

            throw new RuntimeException(
                    "Enrollment payment event processing failed",
                    e
            );
        }
    }
}