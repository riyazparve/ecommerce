package com.riyaz.ecom.ordermanagementservice.dtos;

import java.math.BigDecimal;
import java.time.Instant;

public record ReceiptResponse(
        Long orderId,
        Long userId,
        BigDecimal amount,
        String provider,
        String paymentReference,
        Instant paidAt,
        String receiptUrl
) {
}
