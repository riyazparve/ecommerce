package com.riyaz.ecom.cartservice.repositories;

import com.riyaz.ecom.cartservice.models.CartItem;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
class CartItemRepositoryTest {
    @Autowired
    private CartItemRepository repository;

    @Test
    void persistsAndLoadsCartItemsByUserAndProduct() {
        repository.save(new CartItem(8L, 15L, "Desk lamp", new BigDecimal("24.90"), null, 3));

        CartItem item = repository.findByUserIdAndProductId(8L, 15L).orElseThrow();

        assertEquals(3, item.getQuantity());
        assertEquals(new BigDecimal("24.90"), item.getUnitPrice());
        assertEquals(1, repository.findAllByUserIdOrderById(8L).size());
    }
}
