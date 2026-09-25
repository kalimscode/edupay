package com.edupay.cart_service.service;

import com.edupay.cart_service.cart.Cart;
import com.edupay.cart_service.cart.CartItem;
import com.edupay.cart_service.course.CourseClient;
import com.edupay.cart_service.dto.AddCartItemRequest;
import com.edupay.cart_service.dto.CartItemResponse;
import com.edupay.cart_service.dto.CartResponse;
import com.edupay.cart_service.repository.CartRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final CourseClient courseClient;

    public CartService(
            CartRepository cartRepository,
            CourseClient courseClient
    ) {
        this.cartRepository = cartRepository;
        this.courseClient = courseClient;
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