package com.riyaz.ecom.ordermanagementservice.controllers;

import com.riyaz.ecom.ordermanagementservice.dtos.CheckoutRequest;
import com.riyaz.ecom.ordermanagementservice.dtos.OrderStatusUpdateRequest;
import com.riyaz.ecom.ordermanagementservice.dtos.OrderResponse;
import com.riyaz.ecom.ordermanagementservice.dtos.OrderTrackingResponse;
import com.riyaz.ecom.ordermanagementservice.dtos.PaymentConfirmationRequest;
import com.riyaz.ecom.ordermanagementservice.dtos.ReceiptResponse;
import com.riyaz.ecom.ordermanagementservice.services.OrderService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestTemplate;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;

@RestController
@RequestMapping("/orders")
public class OrderController {
    private final OrderService orderService;
    private final String orderStatusApiKey;
    private final String authUrl;
    private final RestTemplate restTemplate = new RestTemplate();

    @Autowired
    public OrderController(
            OrderService orderService,
            @Value("${order.status.api-key:}") String orderStatusApiKey,
            @Value("${auth.service.url:http://localhost:9010}") String authUrl
    ) {
        this.orderService = orderService;
        this.orderStatusApiKey = orderStatusApiKey;
        this.authUrl = authUrl;
    }

    public OrderController(OrderService orderService, String orderStatusApiKey) {
        this(orderService, orderStatusApiKey, "http://localhost:9010");
    }

    @PostMapping("/{userId}")
    public ResponseEntity<OrderResponse> checkout(@PathVariable Long userId, @RequestBody CheckoutRequest request,
                                                  @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        authorize(userId, authorization);
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.checkout(userId, request));
    }

    @GetMapping("/{userId}")
    public List<OrderResponse> getOrderHistory(@PathVariable Long userId,
                                                @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        authorize(userId, authorization);
        return orderService.getOrderHistory(userId);
    }

    @GetMapping("/{userId}/{orderId}")
    public OrderResponse getOrder(@PathVariable Long userId, @PathVariable Long orderId,
                                  @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        authorize(userId, authorization);
        return orderService.getOrder(userId, orderId);
    }

    @GetMapping("/{userId}/{orderId}/tracking")
    public OrderTrackingResponse getTracking(@PathVariable Long userId, @PathVariable Long orderId,
                                             @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        authorize(userId, authorization);
        return orderService.getTracking(userId, orderId);
    }

    @PatchMapping("/{orderId}/status")
    public OrderTrackingResponse updateDeliveryStatus(
            @PathVariable Long orderId,
            @RequestBody OrderStatusUpdateRequest request,
            @RequestHeader("X-Order-Status-Key") String providedKey
    ) {
        if (orderStatusApiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Order status updates are not configured");
        }
        if (!MessageDigest.isEqual(
                orderStatusApiKey.getBytes(StandardCharsets.UTF_8),
                providedKey.getBytes(StandardCharsets.UTF_8)
        )) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid status update key");
        }
        return orderService.updateDeliveryStatus(orderId, request.status());
    }

    @PostMapping("/{orderId}/payment-confirmed")
    public OrderResponse confirmPayment(
            @PathVariable Long orderId,
            @RequestBody PaymentConfirmationRequest request,
            @RequestHeader("X-Order-Status-Key") String providedKey
    ) {
        validateInternalKey(providedKey);
        return orderService.confirmPayment(orderId, request);
    }

    @GetMapping("/{userId}/{orderId}/receipt")
    public ReceiptResponse getReceipt(@PathVariable Long userId, @PathVariable Long orderId,
                                      @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        authorize(userId, authorization);
        return orderService.getReceipt(userId, orderId);
    }

    private void validateInternalKey(String providedKey) {
        if (orderStatusApiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Order status updates are not configured");
        }
        if (!MessageDigest.isEqual(
                orderStatusApiKey.getBytes(StandardCharsets.UTF_8),
                providedKey.getBytes(StandardCharsets.UTF_8)
        )) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid status update key");
        }
    }

    private void authorize(Long userId, String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.AUTHORIZATION, authorization);
            HttpEntity<Void> entity = new HttpEntity<>(headers);
            ResponseEntity<Map> response = restTemplate.exchange(
                    authUrl + "/auth/me", HttpMethod.GET, entity, Map.class);
            Object id = response.getBody() == null ? null : response.getBody().get("id");
            if (!Long.valueOf(String.valueOf(id)).equals(userId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot access another user's orders");
            }
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
    }
}
