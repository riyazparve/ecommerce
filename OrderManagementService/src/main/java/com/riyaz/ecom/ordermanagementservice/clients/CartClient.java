package com.riyaz.ecom.ordermanagementservice.clients;

import com.riyaz.ecom.ordermanagementservice.dtos.CartDto;

public interface CartClient {
    void refreshCart(Long userId);

    CartDto getCart(Long userId);

    void clearCart(Long userId);
}
