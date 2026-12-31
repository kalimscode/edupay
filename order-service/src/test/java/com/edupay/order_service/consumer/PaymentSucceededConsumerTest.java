package com.edupay.order_service.consumer;

import com.edupay.order_service.service.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.mockito.Mockito.*;

class PaymentSucceededConsumerTest {

    @Test
    void failedPaymentNeverMarksTheOrderPaid() {
        OrderService orderService = mock(OrderService.class);
        ConsumerRecord<String, String> record =
                new ConsumerRecord<>("payment.events", 0, 0L, "3", "{\"orderId\":7}");
        record.headers().add("event-type", "PAYMENT_FAILED".getBytes(StandardCharsets.UTF_8));

        new PaymentSucceededConsumer(new ObjectMapper(), orderService).handlePaymentEvent(record);

        verifyNoInteractions(orderService);
    }
}
