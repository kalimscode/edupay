package com.edupay.order_service.consumer;

import com.edupay.order_service.event.PaymentSucceededEvent;
import com.edupay.order_service.service.OrderService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class PaymentSucceededConsumer {

    private static final Logger log = LoggerFactory.getLogger(PaymentSucceededConsumer.class);

    private final ObjectMapper objectMapper;
    private final OrderService orderService;

    public PaymentSucceededConsumer(ObjectMapper objectMapper, OrderService orderService) {
        this.objectMapper = objectMapper;
        this.orderService = orderService;
    }

    /**
     * payment.events carries PAYMENT_SUCCEEDED *and* PAYMENT_FAILED. The old code
     * deserialized every message as PaymentSucceededEvent and marked the order PAID,
     * so a FAILED payment could mark an order as paid. Only PAYMENT_SUCCEEDED is handled now.
     * (OrderService.markOrderPaid is already @Transactional - no extra @Transactional here.)
     */
    @KafkaListener(
            topics = "payment.events",
            groupId = "order-service",
            containerFactory = "paymentKafkaListenerContainerFactory"
    )
    public void handlePaymentEvent(ConsumerRecord<String, String> record) {
        try {
            JsonNode json = objectMapper.readTree(record.value());

            if (!isPaymentSucceeded(record, json)) {
                log.info("Ignoring non-success payment event. key={}", record.key());
                return;
            }

            PaymentSucceededEvent event = objectMapper.treeToValue(json, PaymentSucceededEvent.class);
            orderService.markOrderPaid(event);
            log.info("PAYMENT_SUCCEEDED processed. orderId={}, paymentId={}",
                    event.orderId(), event.paymentId());
        } catch (Exception e) {
            throw new RuntimeException("Failed to process payment event", e);
        }
    }

    private boolean isPaymentSucceeded(ConsumerRecord<String, String> record, JsonNode json) {
        Header h = record.headers().lastHeader("event-type");
        if (h != null) {
            return "PAYMENT_SUCCEEDED".equals(new String(h.value(), StandardCharsets.UTF_8));
        }
        // Legacy messages without header: only PAYMENT_SUCCEEDED has providerPaymentId
        return json.hasNonNull("providerPaymentId");
    }
}
