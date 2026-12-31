package com.edupay.order_service.service;

import com.edupay.order_service.client.CourseClient;
import com.edupay.order_service.entity.Order;
import com.edupay.order_service.entity.OrderStatus;
import com.edupay.order_service.entity.dto.CheckoutRequest;
import com.edupay.order_service.event.PaymentSucceededEvent;
import com.edupay.order_service.outbox.OutboxService;
import com.edupay.order_service.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private OutboxService outboxService;
    @Mock private CourseClient courseClient;
    @InjectMocks private OrderService service;

    private Order storedOrder() {
        Order order = new Order(42L, new BigDecimal("50.00"), "USD");
        ReflectionTestUtils.setField(order, "id", 7L);
        when(orderRepository.findById(7L)).thenReturn(Optional.of(order));
        return order;
    }

    private PaymentSucceededEvent payment(String amount) {
        return new PaymentSucceededEvent("e1", 3L, 7L, 42L, new BigDecimal(amount), "USD", "mock_1", LocalDateTime.now());
    }

    @Test
    void successfulPaymentMarksOrderPaid() {
        Order order = storedOrder();

        service.markOrderPaid(payment("50.00"));

        assertEquals(OrderStatus.PAID, order.getStatus());
        verify(outboxService).saveEvent(eq("ORDER"), eq("7"), eq("ORDER_PAID"), any());
    }

    @Test
    void replayedPaymentDoesNotPublishTwice() {
        storedOrder();
        when(outboxService.eventExists("7", "ORDER_PAID")).thenReturn(true);

        service.markOrderPaid(payment("50.00"));
        service.markOrderPaid(payment("50.00"));

        verify(outboxService, times(1)).saveEvent(eq("ORDER"), eq("7"), eq("ORDER_PAID"), any());
    }

    @Test
    void latePaymentForCancelledOrderAsksForRefundAndNeverEnrolls() {
        Order order = storedOrder();
        order.cancel();

        service.markOrderPaid(payment("50.00"));

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        verify(outboxService).saveEvent(eq("ORDER"), eq("7"), eq("ORDER_REFUND_REQUIRED"), any());
        verify(outboxService, never()).saveEvent(any(), any(), eq("ORDER_PAID"), any());
    }

    @Test
    void wrongAmountIsRejected() {
        Order order = storedOrder();

        assertThrows(IllegalArgumentException.class, () -> service.markOrderPaid(payment("1.00")));

        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());
        verifyNoInteractions(outboxService);
    }

    @Test
    void priceComesFromCourseServiceNotFromTheClient() {
        when(courseClient.getCourse(5L))
                .thenReturn(new CourseClient.CourseData(5L, "Java", new BigDecimal("50.00"), "PUBLISHED"));
        when(orderRepository.save(any(Order.class))).thenAnswer(call -> call.getArgument(0));

        var response = service.createOrder(42L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(5L, "free!", BigDecimal.ZERO, 1))));

        assertEquals(0, response.totalAmount().compareTo(new BigDecimal("50.00")));
    }

    @Test
    void quantityAboveOneIsRejected() {
        var request = new CheckoutRequest(List.of(new CheckoutRequest.CheckoutItem(5L, null, null, 2)));

        assertThrows(IllegalArgumentException.class, () -> service.createOrder(42L, request));

        verifyNoInteractions(orderRepository, courseClient);
    }
}
