package com.riyaz.ecom.ordermanagementservice.dtos;

import java.math.BigDecimal;

public record CartItemDto(Long productId, String productName, BigDecimal unitPrice, int quantity) {
}
