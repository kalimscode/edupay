package com.edupay.order_service.service;

import com.edupay.order_service.entity.Order;
import com.edupay.order_service.entity.OrderItem;
import com.edupay.order_service.event.OrderCreatedEvent;
import com.edupay.order_service.entity.dto.CheckoutRequest;
import com.edupay.order_service.entity.dto.OrderItemResponse;
import com.edupay.order_service.entity.dto.OrderResponse;
import com.edupay.order_service.outbox.OutboxService;
import com.edupay.order_service.repository.OrderRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;

    private final OutboxService outboxService;

    public OrderService(
            OrderRepository orderRepository,
            OutboxService outboxService
    ) {
        this.orderRepository = orderRepository;
        this.outboxService = outboxService;
    }

    @Transactional
    public OrderResponse createOrder(
            Long userId,
            CheckoutRequest request
    ) {

        validateItems(request);

        BigDecimal total =
                calculateTotal(request);

        Order order =
                new Order(
                        userId,
                        total,
                        "USD"
                );

        for (
                CheckoutRequest.CheckoutItem item
                : request.items()
        ) {

            OrderItem orderItem =
                    new OrderItem(
                            item.courseId(),
                            item.courseTitle(),
                            item.unitPrice(),
                            item.quantity()
                    );

            order.addItem(orderItem);
        }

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

            if (item.unitPrice() == null) {

                throw new IllegalArgumentException(
                        "Course price cannot be null"
                );
            }

            if (item.unitPrice().signum() < 0) {

                throw new IllegalArgumentException(
                        "Course price cannot be negative"
                );
            }

            if (item.quantity() == null
                    || item.quantity() <= 0) {

                throw new IllegalArgumentException(
                        "Quantity must be greater than zero"
                );
            }
        }
    }
    @Transactional(readOnly = true)
    public OrderResponse getOrderByIdInternal(Long orderId) {

        Order order =
                orderRepository.findById(orderId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Order not found: " + orderId
                                )
                        );

        return toResponse(order);
    }

    private BigDecimal calculateTotal(
            CheckoutRequest request
    ) {

        return request.items()
                .stream()
                .map(item ->
                        item.unitPrice()
                                .multiply(
                                        BigDecimal.valueOf(
                                                item.quantity()
                                        )
                                )
                )
                .reduce(
                        BigDecimal.ZERO,
                        BigDecimal::add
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