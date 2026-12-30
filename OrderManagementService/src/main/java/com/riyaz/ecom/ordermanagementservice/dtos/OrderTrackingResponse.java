package com.riyaz.ecom.ordermanagementservice.dtos;

import com.riyaz.ecom.ordermanagementservice.models.OrderStatus;

import java.time.Instant;

public record OrderTrackingResponse(Long orderId, OrderStatus status, Instant lastUpdatedAt) {
}
