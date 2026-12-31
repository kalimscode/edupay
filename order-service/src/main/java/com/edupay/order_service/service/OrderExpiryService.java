package com.edupay.order_service.service;

import com.edupay.order_service.entity.Order;
import com.edupay.order_service.entity.OrderStatus;
import com.edupay.order_service.event.OrderCancelledEvent;
import com.edupay.order_service.outbox.OutboxService;
import com.edupay.order_service.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

/** Compensation for payments that fail or never arrive: the order is cancelled after a timeout. */
@Service
public class OrderExpiryService {

    private static final Logger log = LoggerFactory.getLogger(OrderExpiryService.class);

    private final OrderRepository orderRepository;
    private final OutboxService outboxService;
    private final Duration paymentTimeout;

    public OrderExpiryService(
            OrderRepository orderRepository,
            OutboxService outboxService,
            @Value("${edupay.order.payment-timeout:PT30M}") Duration paymentTimeout
    ) {
        this.orderRepository = orderRepository;
        this.outboxService = outboxService;
        this.paymentTimeout = paymentTimeout;
    }

    @Scheduled(fixedDelayString = "${edupay.order.expiry-check-ms:60000}")
    @Transactional
    public void cancelExpiredOrders() {
        LocalDateTime cutoff = LocalDateTime.now().minus(paymentTimeout);
        for (Order order : orderRepository.findTop100ByStatusAndCreatedAtBefore(OrderStatus.PENDING_PAYMENT, cutoff)) {
            order.cancel();
            outboxService.saveEvent("ORDER", order.getId().toString(), "ORDER_CANCELLED",
                    new OrderCancelledEvent(UUID.randomUUID().toString(), "ORDER_CANCELLED",
                            order.getId(), order.getUserId(), order.getTotalAmount(),
                            order.getCurrency(), LocalDateTime.now()));
            log.info("Cancelled unpaid order {}", order.getId());
        }
    }
}
