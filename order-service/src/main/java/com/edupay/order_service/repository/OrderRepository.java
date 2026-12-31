package com.edupay.order_service.repository;

import com.edupay.order_service.entity.Order;
import com.edupay.order_service.entity.OrderStatus;

import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderRepository
        extends JpaRepository<Order, Long> {

    List<Order> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Order> findTop100ByStatusAndCreatedAtBefore(OrderStatus status, LocalDateTime cutoff);
}