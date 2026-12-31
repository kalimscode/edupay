package com.edupay.order_service.service;

import com.edupay.order_service.entity.Order;
import com.edupay.order_service.entity.OrderStatus;
import com.edupay.order_service.outbox.OutboxService;
import com.edupay.order_service.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class OrderExpiryServiceTest {

    @Test
    void unpaidOrderIsCancelledAndAnEventIsQueued() {
        OrderRepository repository = mock(OrderRepository.class);
        OutboxService outbox = mock(OutboxService.class);
        Order order = new Order(42L, BigDecimal.TEN, "USD");
        ReflectionTestUtils.setField(order, "id", 9L);
        when(repository.findTop100ByStatusAndCreatedAtBefore(eq(OrderStatus.PENDING_PAYMENT), any()))
                .thenReturn(List.of(order));

        new OrderExpiryService(repository, outbox, Duration.ofMinutes(30)).cancelExpiredOrders();

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        verify(outbox).saveEvent(eq("ORDER"), eq("9"), eq("ORDER_CANCELLED"), any());
    }

    @Test
    void paidOrderCannotBeCancelled() {
        Order order = new Order(42L, BigDecimal.TEN, "USD");
        order.markPaid();

        assertThrows(IllegalStateException.class, order::cancel);
    }
}
