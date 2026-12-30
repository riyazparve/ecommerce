package com.riyaz.ecom.ordermanagementservice.dtos;

public record PaymentConfirmationRequest(
        String provider,
        String paymentReference,
        String receiptUrl
) {
}
