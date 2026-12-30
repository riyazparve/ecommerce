package com.riyaz.ecom.ordermanagementservice.models;

public enum OrderStatus {
    AWAITING_PAYMENT,
    PAYMENT_FAILED,
    PROCESSING,
    SHIPPED,
    OUT_FOR_DELIVERY,
    DELIVERED,
    CANCELLED
}
