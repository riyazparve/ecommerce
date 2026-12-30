package com.riyaz.ecom.ordermanagementservice.dtos;

public record PaymentRequest(
        String orderId,
        Long amount,
        String customerPhone,
        String customerName,
        String customerEmail
) {
}
