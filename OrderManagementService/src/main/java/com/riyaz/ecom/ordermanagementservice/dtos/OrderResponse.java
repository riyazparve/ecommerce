package com.riyaz.ecom.ordermanagementservice.dtos;

import com.riyaz.ecom.ordermanagementservice.models.OrderStatus;
import com.riyaz.ecom.ordermanagementservice.models.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long orderId,
        Long userId,
        List<OrderItemResponse> items,
        BigDecimal total,
        DeliveryAddress deliveryAddress,
        PaymentMethod paymentMethod,
        OrderStatus status,
        String paymentLink,
        Instant createdAt
) {
}
