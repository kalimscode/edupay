package com.edupay.order_service.service;

import com.edupay.order_service.client.CourseClient;
import com.edupay.order_service.entity.Order;
import com.edupay.order_service.entity.OrderItem;
import com.edupay.order_service.entity.OrderStatus;
import com.edupay.order_service.entity.dto.CheckoutRequest;
import com.edupay.order_service.entity.dto.OrderItemResponse;
import com.edupay.order_service.entity.dto.OrderResponse;
import com.edupay.order_service.event.OrderCreatedEvent;
import com.edupay.order_service.event.OrderPaidEvent;
import com.edupay.order_service.event.PaymentSucceededEvent;
import com.edupay.order_service.event.RefundRequiredEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.edupay.order_service.outbox.OutboxService;
import com.edupay.order_service.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final OutboxService outboxService;
    private final CourseClient courseClient;

    public OrderService(
            OrderRepository orderRepository,
            OutboxService outboxService,
            CourseClient courseClient
    ) {
        this.orderRepository = orderRepository;
        this.outboxService = outboxService;
        this.courseClient = courseClient;
    }

    @Transactional
    public OrderResponse createOrder(
            Long userId,
            CheckoutRequest request
    ) {

        validateItems(request);

        // Never trust client-supplied price/title: load them from course-service.
        java.util.Set<Long> seen = new java.util.HashSet<>();
        java.util.List<OrderItem> orderItems = new java.util.ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (CheckoutRequest.CheckoutItem item : request.items()) {

            if (!seen.add(item.courseId())) {
                throw new IllegalArgumentException(
                        "Duplicate course in order: " + item.courseId());
            }

            CourseClient.CourseData course = courseClient.getCourse(item.courseId());

            if (!"PUBLISHED".equals(course.status())) {
                throw new IllegalArgumentException(
                        "Course is not available for purchase: " + item.courseId());
            }

            orderItems.add(new OrderItem(
                    course.id(), course.title(), course.price(), item.quantity()));

            total = total.add(course.price()
                    .multiply(BigDecimal.valueOf(item.quantity())));
        }

        Order order = new Order(userId, total, "USD");
        orderItems.forEach(order::addItem);

        Order saved =
                orderRepository.save(order);

        OrderCreatedEvent event =
                buildOrderCreatedEvent(saved);

        outboxService.saveEvent(
                "ORDER",
                String.valueOf(saved.getId()),
                "ORDER_CREATED",
                event
        );

        return toResponse(saved);
    }

    @Transactional
    public OrderResponse getOrder(
            Long userId,
            Long orderId
    ) {

        Order order =
                orderRepository.findById(orderId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Order not found: "
                                                + orderId
                                )
                        );

        if (!order.getUserId().equals(userId)) {

            throw new IllegalArgumentException(
                    "You do not have access to this order"
            );
        }

        return toResponse(order);
    }

    @Transactional
    public List<OrderResponse> getMyOrders(
            Long userId
    ) {

        return orderRepository
                .findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private void validateItems(
            CheckoutRequest request
    ) {

        for (
                CheckoutRequest.CheckoutItem item
                : request.items()
        ) {

            if (item.courseId() == null) {

                throw new IllegalArgumentException(
                        "Course ID cannot be null"
                );
            }

            if (item.quantity() == null
                    || item.quantity() != 1) {

                throw new IllegalArgumentException(
                        "Quantity must be 1: a course is bought once"
                );
            }
        }
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderByIdInternal(
            Long orderId
    ) {

        Order order =
                orderRepository.findById(orderId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Order not found: "
                                                + orderId
                                )
                        );

        return toResponse(order);
    }

    @Transactional
    public void markOrderPaid(PaymentSucceededEvent payment) {
        Order order = orderRepository.findById(payment.orderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + payment.orderId()));

        if (!order.getUserId().equals(payment.userId())) {
            throw new IllegalArgumentException("Payment user does not match order user");
        }
        if (order.getTotalAmount().compareTo(payment.amount()) != 0) {
            throw new IllegalArgumentException("Payment amount does not match order amount");
        }
        if (!order.getCurrency().equalsIgnoreCase(payment.currency())) {
            throw new IllegalArgumentException("Payment currency does not match order currency");
        }

        String orderId = order.getId().toString();
        switch (order.getStatus()) {
            case PENDING_PAYMENT -> {
                order.markPaid();
                outboxService.saveEvent("ORDER", orderId, "ORDER_PAID", buildOrderPaidEvent(order, payment));
            }
            case PAID -> {
                // Redelivery. Recreate the event only if it is missing.
                if (!outboxService.eventExists(orderId, "ORDER_PAID")) {
                    outboxService.saveEvent("ORDER", orderId, "ORDER_PAID", buildOrderPaidEvent(order, payment));
                }
            }
            case CANCELLED -> {
                // Money arrived after the order expired: do not enroll, ask for a refund.
                if (!outboxService.eventExists(orderId, "ORDER_REFUND_REQUIRED")) {
                    log.warn("Payment {} succeeded for cancelled order {}", payment.paymentId(), orderId);
                    outboxService.saveEvent("ORDER", orderId, "ORDER_REFUND_REQUIRED",
                            new RefundRequiredEvent(UUID.randomUUID().toString(), "ORDER_REFUND_REQUIRED",
                                    order.getId(), order.getUserId(), payment.paymentId(),
                                    order.getTotalAmount(), order.getCurrency(), LocalDateTime.now()));
                }
            }
            case REFUNDED -> log.info("Ignoring payment event for refunded order {}", orderId);
        }
    }

    private OrderPaidEvent buildOrderPaidEvent(
            Order order,
            PaymentSucceededEvent paymentEvent
    ) {

        return new OrderPaidEvent(
                UUID.randomUUID().toString(),
                "ORDER_PAID",
                order.getId(),
                order.getUserId(),
                paymentEvent.paymentId(),
                order.getTotalAmount(),
                order.getCurrency(),
                LocalDateTime.now()
        );
    }

    private OrderCreatedEvent buildOrderCreatedEvent(
            Order order
    ) {

        List<OrderCreatedEvent.OrderItemEvent> items =
                order.getItems()
                        .stream()
                        .map(item ->
                                new OrderCreatedEvent.OrderItemEvent(
                                        item.getCourseId(),
                                        item.getCourseTitle(),
                                        item.getUnitPrice(),
                                        item.getQuantity()
                                )
                        )
                        .toList();

        return new OrderCreatedEvent(
                UUID.randomUUID().toString(),
                order.getId(),
                order.getUserId(),
                order.getTotalAmount(),
                order.getCurrency(),
                items,
                order.getCreatedAt()
        );
    }

    private OrderResponse toResponse(
            Order order
    ) {

        List<OrderItemResponse> items =
                order.getItems()
                        .stream()
                        .map(item -> {

                            BigDecimal subtotal =
                                    item.getUnitPrice()
                                            .multiply(
                                                    BigDecimal.valueOf(
                                                            item.getQuantity()
                                                    )
                                            );

                            return new OrderItemResponse(
                                    item.getId(),
                                    item.getCourseId(),
                                    item.getCourseTitle(),
                                    item.getUnitPrice(),
                                    item.getQuantity(),
                                    subtotal
                            );
                        })
                        .toList();

        return new OrderResponse(
                order.getId(),
                order.getUserId(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                items
        );
    }
}