package com.riyaz.ecom.ordermanagementservice.controllers;

import com.riyaz.ecom.ordermanagementservice.dtos.CheckoutRequest;
import com.riyaz.ecom.ordermanagementservice.dtos.OrderStatusUpdateRequest;
import com.riyaz.ecom.ordermanagementservice.dtos.OrderResponse;
import com.riyaz.ecom.ordermanagementservice.dtos.OrderTrackingResponse;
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

@RestController
@RequestMapping("/orders")
public class OrderController {
    private final OrderService orderService;
    private final String orderStatusApiKey;

    public OrderController(
            OrderService orderService,
            @Value("${order.status.api-key:}") String orderStatusApiKey
    ) {
        this.orderService = orderService;
        this.orderStatusApiKey = orderStatusApiKey;
    }

    @PostMapping("/{userId}")
    public ResponseEntity<OrderResponse> checkout(@PathVariable Long userId, @RequestBody CheckoutRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.checkout(userId, request));
    }

    @GetMapping("/{userId}")
    public List<OrderResponse> getOrderHistory(@PathVariable Long userId) {
        return orderService.getOrderHistory(userId);
    }

    @GetMapping("/{userId}/{orderId}")
    public OrderResponse getOrder(@PathVariable Long userId, @PathVariable Long orderId) {
        return orderService.getOrder(userId, orderId);
    }

    @GetMapping("/{userId}/{orderId}/tracking")
    public OrderTrackingResponse getTracking(@PathVariable Long userId, @PathVariable Long orderId) {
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
}
