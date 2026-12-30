package com.riyaz.ecom.cartservice.controllers;

import com.riyaz.ecom.cartservice.dtos.CartItemRequest;
import com.riyaz.ecom.cartservice.dtos.CartResponse;
import com.riyaz.ecom.cartservice.dtos.SetQuantityRequest;
import com.riyaz.ecom.cartservice.services.CartService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/carts")
public class CartController {
    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping("/{userId}")
    public CartResponse getCart(@PathVariable Long userId) {
        return cartService.getCart(userId);
    }

    @PostMapping("/{userId}/refresh")
    public CartResponse refreshCart(@PathVariable Long userId) {
        return cartService.refreshCart(userId);
    }

    @PostMapping("/{userId}/items")
    public ResponseEntity<CartResponse> addItem(@PathVariable Long userId, @RequestBody CartItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cartService.addItem(userId, request.productId(), request.quantity()));
    }

    @PutMapping("/{userId}/items/{productId}")
    public CartResponse setQuantity(
            @PathVariable Long userId,
            @PathVariable Long productId,
            @RequestBody SetQuantityRequest request
    ) {
        return cartService.setQuantity(userId, productId, request.quantity());
    }

    @DeleteMapping("/{userId}/items/{productId}")
    public ResponseEntity<Void> removeItem(@PathVariable Long userId, @PathVariable Long productId) {
        cartService.removeItem(userId, productId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> clearCart(@PathVariable Long userId) {
        cartService.clearCart(userId);
        return ResponseEntity.noContent().build();
    }
}
