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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.http.HttpMethod;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/carts")
public class CartController {
    private final CartService cartService;
    private final String authUrl;
    private final String internalServiceKey;
    private final RestTemplate restTemplate = new RestTemplate();

    public CartController(CartService cartService,
                          @Value("${auth.service.url:http://localhost:9010}") String authUrl,
                          @Value("${internal.service.key:}") String internalServiceKey) {
        this.cartService = cartService;
        this.authUrl = authUrl;
        this.internalServiceKey = internalServiceKey;
    }

    @GetMapping("/{userId}")
    public CartResponse getCart(@PathVariable Long userId,
                                @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                @RequestHeader(value = "X-Internal-Service-Key", required = false) String internalKey) {
        authorize(userId, authorization, internalKey);
        return cartService.getCart(userId);
    }

    @PostMapping("/{userId}/refresh")
    public CartResponse refreshCart(@PathVariable Long userId,
                                     @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                     @RequestHeader(value = "X-Internal-Service-Key", required = false) String internalKey) {
        authorize(userId, authorization, internalKey);
        return cartService.refreshCart(userId);
    }

    @PostMapping("/{userId}/items")
    public ResponseEntity<CartResponse> addItem(@PathVariable Long userId, @RequestBody CartItemRequest request,
                                                @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                                @RequestHeader(value = "X-Internal-Service-Key", required = false) String internalKey) {
        authorize(userId, authorization, internalKey);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cartService.addItem(userId, request.productId(), request.quantity()));
    }

    @PutMapping("/{userId}/items/{productId}")
    public CartResponse setQuantity(
            @PathVariable Long userId,
            @PathVariable Long productId,
            @RequestBody SetQuantityRequest request,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(value = "X-Internal-Service-Key", required = false) String internalKey
    ) {
        authorize(userId, authorization, internalKey);
        return cartService.setQuantity(userId, productId, request.quantity());
    }

    @DeleteMapping("/{userId}/items/{productId}")
    public ResponseEntity<Void> removeItem(@PathVariable Long userId, @PathVariable Long productId,
                                           @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                           @RequestHeader(value = "X-Internal-Service-Key", required = false) String internalKey) {
        authorize(userId, authorization, internalKey);
        cartService.removeItem(userId, productId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> clearCart(@PathVariable Long userId,
                                          @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                          @RequestHeader(value = "X-Internal-Service-Key", required = false) String internalKey) {
        authorize(userId, authorization, internalKey);
        cartService.clearCart(userId);
        return ResponseEntity.noContent().build();
    }
    
    private void authorize(Long userId, String authorization, String internalKey) {
        if (!internalServiceKey.isBlank()
                && internalKey != null
                && java.security.MessageDigest.isEqual(
                        internalServiceKey.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        internalKey.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            return;
        }
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.AUTHORIZATION, authorization);
            org.springframework.http.HttpEntity<Void> entity = new org.springframework.http.HttpEntity<>(headers);
            ResponseEntity<Map> response = restTemplate.exchange(authUrl + "/auth/me", HttpMethod.GET, entity, Map.class);
            Object id = response.getBody() == null ? null : response.getBody().get("id");
            if (!Long.valueOf(String.valueOf(id)).equals(userId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot access another user's cart");
            }
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
    }
}
