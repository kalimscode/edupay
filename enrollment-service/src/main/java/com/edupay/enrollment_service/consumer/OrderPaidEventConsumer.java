package com.edupay.enrollment_service.consumer;

import com.edupay.enrollment_service.client.OrderClient;
import com.edupay.enrollment_service.client.OrderResponse;
import com.edupay.enrollment_service.service.EnrollmentService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class OrderPaidEventConsumer {

    private final ObjectMapper objectMapper;
    private final OrderClient orderClient;
    private final EnrollmentService enrollmentService;

    public OrderPaidEventConsumer(
            ObjectMapper objectMapper,
            OrderClient orderClient,
            EnrollmentService enrollmentService
    ) {
        this.objectMapper = objectMapper;
        this.orderClient = orderClient;
        this.enrollmentService = enrollmentService;
    }

    @KafkaListener(
            topics = "order.events",
            groupId = "enrollment-service",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(String message) {

        try {
            JsonNode payload = objectMapper.readTree(message);

            String eventType =
                    payload.path("eventType").asText();

            if (!"ORDER_PAID".equals(eventType)) {
                return;
            }

            Long orderId =
                    payload.path("orderId").asLong();

            Long userId =
                    payload.path("userId").asLong();

            Long paymentId =
                    payload.path("paymentId").asLong();

            BigDecimal amount =
                    payload.path("totalAmount").decimalValue();

            String currency =
                    payload.path("currency").asText();

            if (orderId == null || orderId <= 0) {
                throw new IllegalArgumentException(
                        "Invalid orderId in ORDER_PAID event"
                );
            }

            if (userId == null || userId <= 0) {
                throw new IllegalArgumentException(
                        "Invalid userId in ORDER_PAID event"
                );
            }

            if (paymentId == null || paymentId <= 0) {
                throw new IllegalArgumentException(
                        "Invalid paymentId in ORDER_PAID event"
                );
            }

            OrderResponse order =
                    orderClient.getOrderInternal(orderId);

            if (order == null) {
                throw new IllegalArgumentException(
                        "Order Service returned null order"
                );
            }

            if (!order.id().equals(orderId)) {
                throw new IllegalArgumentException(
                        "Order ID mismatch"
                );
            }

            if (!order.userId().equals(userId)) {
                throw new IllegalArgumentException(
                        "Order user does not match event user"
                );
            }

            if (!"PAID".equals(order.status())) {
                throw new IllegalArgumentException(
                        "Order is not PAID"
                );
            }

            if (order.totalAmount().compareTo(amount) != 0) {
                throw new IllegalArgumentException(
                        "Order amount does not match event"
                );
            }

            if (!order.currency().equalsIgnoreCase(currency)) {
                throw new IllegalArgumentException(
                        "Order currency does not match event"
                );
            }

            for (var item : order.items()) {

                enrollmentService.createEnrollment(
                        userId,
                        item.courseId(),
                        orderId,
                        paymentId
                );
            }

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Failed to process ORDER_PAID event",
                    e
            );
        }
    }
}