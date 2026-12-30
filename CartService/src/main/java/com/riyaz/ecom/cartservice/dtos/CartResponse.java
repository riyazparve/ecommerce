package com.riyaz.ecom.cartservice.dtos;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(Long userId, List<CartItemResponse> items, BigDecimal total) {
}
