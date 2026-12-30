package com.riyaz.ecom.ordermanagementservice.repositories;

import com.riyaz.ecom.ordermanagementservice.models.OrderItem;
import com.riyaz.ecom.ordermanagementservice.models.OrderStatus;
import com.riyaz.ecom.ordermanagementservice.models.PaymentMethod;
import com.riyaz.ecom.ordermanagementservice.models.PurchaseOrder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
class OrderRepositoryTest {
    @Autowired
    private OrderRepository repository;

    @Test
    void persistsOrderSnapshotAndLoadsItemsForOrderHistory() {
        PurchaseOrder order = new PurchaseOrder(
                8L, new BigDecimal("49.80"), OrderStatus.PROCESSING, PaymentMethod.CASH_ON_DELIVERY,
                "1 Main St", null, "Springfield", "IL", "62701", "US"
        );
        order.addItem(new OrderItem(15L, "Desk lamp", new BigDecimal("24.90"), 2));
        PurchaseOrder saved = repository.saveAndFlush(order);

        PurchaseOrder loaded = repository.findByIdAndUserId(saved.getId(), 8L).orElseThrow();

        assertEquals(OrderStatus.PROCESSING, loaded.getStatus());
        assertEquals(new BigDecimal("49.80"), loaded.getTotal());
        assertEquals(1, loaded.getItems().size());
        assertEquals("Desk lamp", loaded.getItems().get(0).getProductName());
        assertEquals(1, repository.findAllByUserIdOrderByCreatedAtDesc(8L).size());
    }
}
