package com.riyaz.ecom.ordermanagementservice.dtos;

import com.riyaz.ecom.ordermanagementservice.models.PaymentMethod;

public record CheckoutRequest(
        DeliveryAddress deliveryAddress,
        PaymentMethod paymentMethod,
        String customerName,
        String customerPhone,
        String customerEmail
) {
}
