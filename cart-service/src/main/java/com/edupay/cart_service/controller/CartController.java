package com.edupay.cart_service.controller;
import com.edupay.cart_service.client.UserClient;
import com.edupay.cart_service.dto.AddCartItemRequest;
import com.edupay.cart_service.dto.CartResponse;
import com.edupay.cart_service.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cart")
public class CartController {

    private final CartService cartService;
    private final UserClient userClient;

    public CartController(
            CartService cartService,
            UserClient userClient
    ) {
        this.cartService = cartService;
        this.userClient = userClient;
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart(
            @RequestHeader("Authorization")
            String authorization
    ) {

        UserClient.UserData user =
                userClient.getCurrentUser(authorization);

        return ResponseEntity.ok(
                cartService.getCart(user.id())
        );
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addItem(
            @RequestHeader("Authorization")
            String authorization,

            @Valid
            @RequestBody
            AddCartItemRequest request
    ) {

        UserClient.UserData user =
                userClient.getCurrentUser(authorization);

        return ResponseEntity.ok(
                cartService.addItem(
                        user.id(),
                        request,
                        authorization
                )
        );
    }
}