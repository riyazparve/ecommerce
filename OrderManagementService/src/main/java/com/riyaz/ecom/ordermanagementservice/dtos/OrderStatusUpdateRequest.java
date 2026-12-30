package com.riyaz.ecom.ordermanagementservice.dtos;

import com.riyaz.ecom.ordermanagementservice.models.OrderStatus;

public record OrderStatusUpdateRequest(OrderStatus status) {
}
