package com.edupay.cart_service.service;

import com.edupay.cart_service.cart.Cart;
import com.edupay.cart_service.cart.CartItem;
import com.edupay.cart_service.course.CourseClient;
import com.edupay.cart_service.client.OrderClient;
import com.edupay.cart_service.dto.CartCheckoutResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.edupay.cart_service.dto.AddCartItemRequest;
import com.edupay.cart_service.dto.CartItemResponse;
import com.edupay.cart_service.dto.CartResponse;
import com.edupay.cart_service.repository.CartRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final CourseClient courseClient;
    private final OrderClient orderClient;

    public CartService(
            CartRepository cartRepository,
            CourseClient courseClient,
            OrderClient orderClient
    ) {
        this.cartRepository = cartRepository;
        this.courseClient = courseClient;
        this.orderClient = orderClient;
    }

    @Transactional
    public CartResponse addItem(
            Long userId,
            AddCartItemRequest request,
            String authorization
    ) {

        CourseClient.CourseData course =
                courseClient.getCourse(
                        request.courseId(),
                        authorization
                );

        if (!"PUBLISHED".equals(course.status())) {
            throw new IllegalStateException(
                    "Only published courses can be added to cart"
            );
        }

        Cart cart = cartRepository
                .findByUserId(userId)
                .orElseGet(() -> new Cart(userId));

        boolean alreadyExists = cart.getItems()
                .stream()
                .anyMatch(
                        item -> item.getCourseId()
                                .equals(course.id())
                );

        if (!alreadyExists) {
            cart.addItem(
                    new CartItem(
                            course.id(),
                            course.title(),
                            course.price()
                    )
            );
        }

        return toResponse(cartRepository.save(cart));
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(Long userId) {

        Cart cart = cartRepository
                .findByUserId(userId)
                .orElseGet(() -> new Cart(userId));

        return toResponse(cart);
    }


    @Transactional
    public CartCheckoutResponse checkout(Long userId, String authorization) {
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Cart is empty"));

        if (cart.getItems().isEmpty()) {
            throw new IllegalStateException("Cart is empty");
        }

        List<OrderClient.CheckoutItem> checkoutItems = cart.getItems().stream()
                .map(item -> new OrderClient.CheckoutItem(item.getCourseId(), 1))
                .toList();

        JsonNode order = orderClient.createOrder(authorization, checkoutItems);
        if (order == null || !order.hasNonNull("id")) {
            throw new IllegalStateException("Order Service did not return an order ID");
        }

        CartCheckoutResponse response = new CartCheckoutResponse(
                order.get("id").asLong(),
                order.path("status").asText(),
                order.path("totalAmount").decimalValue(),
                order.path("currency").asText()
        );

        new ArrayList<>(cart.getItems()).forEach(cart::removeItem);
        cartRepository.save(cart);
        return response;
    }

    @Transactional
    public CartResponse removeItem(Long userId, Long courseId) {
        Cart cart = cartRepository.findByUserId(userId)
                .orElseGet(() -> new Cart(userId));

        cart.getItems().stream()
                .filter(item -> item.getCourseId().equals(courseId))
                .findFirst()
                .ifPresent(cart::removeItem);

        return toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartResponse clearCart(Long userId) {
        Cart cart = cartRepository.findByUserId(userId)
                .orElseGet(() -> new Cart(userId));

        new ArrayList<>(cart.getItems()).forEach(cart::removeItem);
        return toResponse(cartRepository.save(cart));
    }

    private CartResponse toResponse(Cart cart) {

        List<CartItemResponse> items =
                cart.getItems()
                        .stream()
                        .map(item ->
                                new CartItemResponse(
                                        item.getId(),
                                        item.getCourseId(),
                                        item.getCourseTitle(),
                                        item.getUnitPrice()
                                )
                        )
                        .toList();

        BigDecimal total = items
                .stream()
                .map(CartItemResponse::unitPrice)
                .reduce(
                        BigDecimal.ZERO,
                        BigDecimal::add
                );

        return new CartResponse(
                cart.getId(),
                items,
                total
        );
    }
}