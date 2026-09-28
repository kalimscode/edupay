package com.edupay.order_service.controller;

import com.edupay.order_service.client.UserClient;
import com.edupay.order_service.entity.dto.CheckoutRequest;
import com.edupay.order_service.entity.dto.OrderResponse;
import com.edupay.order_service.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orderService;

    private final UserClient userClient;

    public OrderController(
            OrderService orderService,
            UserClient userClient
    ) {
        this.orderService = orderService;
        this.userClient = userClient;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @RequestHeader("Authorization")
            String authorization,

            @Valid
            @RequestBody
            CheckoutRequest request
    ) {

        UserClient.UserData user =
                userClient.getCurrentUser(
                        authorization
                );

        OrderResponse response =
                orderService.createOrder(
                        user.id(),
                        request
                );

        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<OrderResponse>> getMyOrders(
            @RequestHeader("Authorization")
            String authorization
    ) {

        UserClient.UserData user =
                userClient.getCurrentUser(
                        authorization
                );

        return ResponseEntity.ok(
                orderService.getMyOrders(
                        user.id()
                )
        );
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrder(
            @RequestHeader("Authorization")
            String authorization,

            @PathVariable
            Long orderId
    ) {

        UserClient.UserData user =
                userClient.getCurrentUser(
                        authorization
                );

        return ResponseEntity.ok(
                orderService.getOrder(
                        user.id(),
                        orderId
                )
        );
    }
    @GetMapping("/internal/{orderId}")
    public ResponseEntity<OrderResponse> getOrderInternal(
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(
                orderService.getOrderByIdInternal(orderId)
        );
    }
}