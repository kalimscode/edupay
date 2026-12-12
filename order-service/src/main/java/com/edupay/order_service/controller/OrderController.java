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
    private final String internalToken;

    public OrderController(
            OrderService orderService,
            UserClient userClient,
            @org.springframework.beans.factory.annotation.Value("${edupay.internal.token}") String internalToken
    ) {
        this.orderService = orderService;
        this.userClient = userClient;
        this.internalToken = internalToken;
    }

    /**
     * Service-to-service lookup used by enrollment-service (it has no user JWT when
     * handling a Kafka event; its previous unauthenticated call got HTTP 401).
     * Guarded by a shared secret and blocked at the API gateway.
     */
    @GetMapping("/internal/{orderId}")
    public ResponseEntity<OrderResponse> getOrderInternal(
            @RequestHeader(value = "X-Internal-Token", required = false) String token,
            @PathVariable Long orderId
    ) {
        if (token == null || internalToken.isBlank()
                || !java.security.MessageDigest.isEqual(
                token.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                internalToken.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(orderService.getOrderByIdInternal(orderId));
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @RequestHeader("Authorization") String authorization,
            @Valid @RequestBody CheckoutRequest request
    ) {
        UserClient.UserData user =
                userClient.getCurrentUser(authorization);

        OrderResponse response =
                orderService.createOrder(user.id(), request);

        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<OrderResponse>> getMyOrders(
            @RequestHeader("Authorization") String authorization
    ) {
        UserClient.UserData user =
                userClient.getCurrentUser(authorization);

        return ResponseEntity.ok(
                orderService.getMyOrders(user.id())
        );
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrder(
            @RequestHeader("Authorization") String authorization,
            @PathVariable Long orderId
    ) {
        UserClient.UserData user =
                userClient.getCurrentUser(authorization);

        return ResponseEntity.ok(
                orderService.getOrder(user.id(), orderId)
        );
    }
}